package com.smartpark.modules.control.application;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Domain service for Marketing Campaigns & Loyalty Overview (SRS S39-S41).
 * Validates percentage bounds (1..100), fixed amounts, usage limits, validity windows,
 * and separates campaign title from sponsor partnerName.
 */
@Service
public class MarketingLoyaltyService {

    private static final long MAX_FIXED_DISCOUNT_VND = 10_000_000L;
    private static final int MAX_VALID_DAYS = 365;

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final AuditService auditService;
    private final Clock clock;

    public MarketingLoyaltyService(JdbcTemplate jdbcTemplate,
                                   TenantAuthorizationService tenantAuthorizationService,
                                   AuditService auditService,
                                   Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.auditService = auditService;
        this.clock = clock;
    }

    public record CampaignDto(
            UUID id,
            String code,
            String title,
            String partnerName,
            String scope,
            String discountType,
            long discountValue,
            Long maxDiscount,
            Integer usageLimit,
            long redeemedCount,
            Instant validFrom,
            Instant validUntil,
            boolean active
    ) {}

    public record LoyaltyMemberDto(
            UUID accountId,
            String smartId,
            String fullName,
            String tier,
            int pointsBalance,
            int lifetimePoints
    ) {}

    public record MarketingOverviewDto(
            long activeCampaigns,
            long goldPlusMembers,
            long totalLoyaltyPoints,
            long vouchersIssued,
            List<CampaignDto> campaigns,
            List<LoyaltyMemberDto> loyaltyMembers
    ) {}

    public record CreateCampaignRequest(
            String code,
            String title,
            String partnerName,
            String discountType,
            long discountValue,
            Long maxDiscount,
            Integer usageLimit,
            Instant validFrom,
            Instant validUntil,
            Integer validDays
    ) {}

    public record UpdateCampaignRequest(Boolean active, Long discountValue, Long maxDiscount, Integer usageLimit) {}

    @Transactional(readOnly = true)
    public MarketingOverviewDto getMarketingOverview() {
        tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_ACCOUNTANT, RoleName.SYS_SUPPORT);
        List<CampaignDto> campaigns = jdbcTemplate.query(
                """
                SELECT p.id, p.code, COALESCE(p.title, p.partner_name, p.code) AS campaign_title,
                       COALESCE(p.partner_name, 'SmartPark') AS partner_name,
                       p.scope, p.discount_type, p.discount_value, p.max_discount, p.usage_limit,
                       p.valid_from, p.valid_until, p.active,
                       (SELECT COUNT(*) FROM user_vouchers uv WHERE uv.promotion_id = p.id AND uv.status = 'REDEEMED') AS redeemed_cnt
                FROM promotions p
                ORDER BY p.active DESC, p.created_at DESC
                """,
                (rs, rowNum) -> new CampaignDto(
                        (UUID) rs.getObject("id"),
                        rs.getString("code"),
                        rs.getString("campaign_title"),
                        rs.getString("partner_name"),
                        rs.getString("scope"),
                        rs.getString("discount_type"),
                        rs.getLong("discount_value"),
                        rs.getObject("max_discount") != null ? rs.getLong("max_discount") : null,
                        rs.getObject("usage_limit") != null ? rs.getInt("usage_limit") : null,
                        rs.getLong("redeemed_cnt"),
                        rs.getTimestamp("valid_from").toInstant(),
                        rs.getTimestamp("valid_until").toInstant(),
                        rs.getBoolean("active")
                )
        );
        List<LoyaltyMemberDto> members = jdbcTemplate.query(
                """
                SELECT la.id, u.smart_id, u.full_name, la.tier, la.points_balance, la.lifetime_points
                FROM loyalty_accounts la
                JOIN users u ON u.id = la.user_id
                ORDER BY la.lifetime_points DESC
                """,
                (rs, rowNum) -> new LoyaltyMemberDto(
                        (UUID) rs.getObject("id"),
                        rs.getString("smart_id"),
                        rs.getString("full_name"),
                        rs.getString("tier"),
                        rs.getInt("points_balance"),
                        rs.getInt("lifetime_points")
                )
        );
        long activeCount = campaigns.stream().filter(CampaignDto::active).count();
        long goldPlus = members.stream().filter(m -> Set.of("GOLD", "PLATINUM", "DIAMOND").contains(m.tier())).count();
        long totalPoints = members.stream().mapToLong(LoyaltyMemberDto::pointsBalance).sum();
        Long vouchers = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM user_vouchers", Long.class);

        return new MarketingOverviewDto(activeCount, goldPlus, totalPoints, vouchers == null ? 0 : vouchers, campaigns, members);
    }

    @Transactional
    public CampaignDto createCampaign(CreateCampaignRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN);
        if (request == null || request.code() == null || request.code().isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng nhập mã khuyến mãi hợp lệ");
        }
        String code = request.code().trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", "");
        if (code.length() < 3 || code.length() > 60) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Mã khuyến mãi phải từ 3 đến 60 ký tự");
        }
        String discountType = ControlCredentialSupport.requireValidEnum(
                request.discountType(),
                Set.of("FIXED_VND", "PERCENT"),
                "Hình thức giảm giá"
        );
        validateDiscountValues(discountType, request.discountValue(), request.maxDiscount());

        int usageLimit = request.usageLimit() != null ? request.usageLimit() : 500;
        if (usageLimit < 1 || usageLimit > 1_000_000) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Giới hạn lượt dùng phải từ 1 đến 1.000.000");
        }

        Instant now = clock.instant();
        Instant validFrom = request.validFrom() != null ? request.validFrom() : now;
        Instant validUntil;
        if (request.validUntil() != null) {
            validUntil = request.validUntil();
        } else {
            int days = request.validDays() != null ? request.validDays() : 30;
            if (days < 1 || days > MAX_VALID_DAYS) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Thời hạn chiến dịch phải từ 1 đến 365 ngày");
            }
            validUntil = validFrom.plus(days, ChronoUnit.DAYS);
        }
        if (!validUntil.isAfter(validFrom)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Thời điểm kết thúc chiến dịch phải sau thời điểm bắt đầu");
        }

        String title = (request.title() == null || request.title().isBlank()) ? "Chiến dịch " + code : request.title().trim();
        String sponsorPartner = (request.partnerName() == null || request.partnerName().isBlank())
                ? "SmartPark"
                : request.partnerName().trim();
        long maxDiscount = request.maxDiscount() != null
                ? request.maxDiscount()
                : ("FIXED_VND".equals(discountType) ? request.discountValue() : 100_000L);

        UUID id = UUID.randomUUID();
        try {
            jdbcTemplate.update(
                    """
                    INSERT INTO promotions
                      (id, scope, title, partner_name, code, discount_type, discount_value, max_discount, usage_limit, valid_from, valid_until, active)
                    VALUES (?, 'PLATFORM', ?, ?, ?, ?, ?, ?, ?, ?, ?, TRUE)
                    """,
                    id, title, sponsorPartner, code, discountType, request.discountValue(),
                    maxDiscount, usageLimit, Timestamp.from(validFrom), Timestamp.from(validUntil)
            );
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Mã khuyến mãi " + code + " đã tồn tại");
        }

        auditService.record(
                principal.userId(),
                null,
                "MARKETING_CAMPAIGN_CREATED",
                "PROMOTION",
                id,
                null,
                Map.of("code", code, "title", title, "partnerName", sponsorPartner, "discountType", discountType, "discountValue", request.discountValue()),
                "Tạo chiến dịch khuyến mãi " + code
        );
        return getMarketingOverview().campaigns().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
    }

    @Transactional
    public CampaignDto updateCampaign(UUID promoId, UpdateCampaignRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, code, discount_type, active, discount_value, max_discount, usage_limit FROM promotions WHERE id = ? FOR UPDATE",
                promoId
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy chiến dịch khuyến mãi");
        }
        Map<String, Object> existing = rows.getFirst();
        String discountType = (String) existing.get("discount_type");
        boolean nextActive = request != null && request.active() != null ? request.active() : (Boolean) existing.get("active");
        long nextVal = request != null && request.discountValue() != null
                ? request.discountValue()
                : ((Number) existing.get("discount_value")).longValue();
        Long nextMax = request != null && request.maxDiscount() != null
                ? request.maxDiscount()
                : (existing.get("max_discount") != null ? ((Number) existing.get("max_discount")).longValue() : null);
        Integer nextLimit = request != null && request.usageLimit() != null
                ? request.usageLimit()
                : (existing.get("usage_limit") != null ? ((Number) existing.get("usage_limit")).intValue() : null);

        validateDiscountValues(discountType, nextVal, nextMax);
        if (nextLimit != null && (nextLimit < 1 || nextLimit > 1_000_000)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Giới hạn lượt dùng phải từ 1 đến 1.000.000");
        }

        String code = (String) existing.get("code");
        jdbcTemplate.update(
                "UPDATE promotions SET active = ?, discount_value = ?, max_discount = ?, usage_limit = ? WHERE id = ?",
                nextActive, nextVal, nextMax, nextLimit, promoId
        );
        auditService.record(
                principal.userId(),
                null,
                "MARKETING_CAMPAIGN_UPDATED",
                "PROMOTION",
                promoId,
                Map.of("active", existing.get("active"), "discountValue", existing.get("discount_value")),
                Map.of("active", nextActive, "discountValue", nextVal),
                "Cập nhật chiến dịch khuyến mãi " + code
        );
        return getMarketingOverview().campaigns().stream().filter(c -> c.id().equals(promoId)).findFirst().orElseThrow();
    }

    private void validateDiscountValues(String discountType, long discountValue, Long maxDiscount) {
        if ("PERCENT".equals(discountType)) {
            if (discountValue < 1 || discountValue > 100) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Phần trăm giảm giá phải nằm trong khoảng 1% đến 100%");
            }
            if (maxDiscount != null && (maxDiscount < 1_000L || maxDiscount > MAX_FIXED_DISCOUNT_VND)) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Mức giảm tối đa phải từ 1.000 ₫ đến 10.000.000 ₫");
            }
        } else {
            if (discountValue < 1_000L || discountValue > MAX_FIXED_DISCOUNT_VND) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Số tiền giảm cố định phải từ 1.000 ₫ đến 10.000.000 ₫");
            }
            if (maxDiscount != null && maxDiscount < 0) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Mức giảm tối đa không được âm");
            }
        }
    }
}
