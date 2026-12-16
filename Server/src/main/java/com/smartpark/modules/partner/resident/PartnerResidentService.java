package com.smartpark.modules.partner.resident;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import com.smartpark.modules.partner.resident.dto.request.CreateResidentRequest;
import com.smartpark.modules.partner.resident.dto.response.ResidentRoomDto;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Partner Resident & Monthly Billing Service (SRS A44-A49).
 */
@Service
public class PartnerResidentService {

    private static final long MAX_MONTHLY_FEE_VND = 50_000_000L;

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final AuditService auditService;
    private final Clock clock;

    public PartnerResidentService(JdbcTemplate jdbcTemplate,
                                  TenantAuthorizationService tenantAuthorizationService,
                                  AuditService auditService,
                                  Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ResidentRoomDto> listResidents(UUID lotId) {
        tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER, RoleName.MANAGER, RoleName.GUARD);
        return jdbcTemplate.query("""
                SELECT rbi.id AS billing_id, ru.id AS unit_id, ru.code AS room_code,
                       rp.display_name, rvl.plate_normalized, rvl.vehicle_type,
                       rbi.amount_vnd, rbi.status
                FROM resident_billing_items rbi
                JOIN monthly_passes mp ON mp.id = rbi.monthly_pass_id
                JOIN resident_vehicle_links rvl ON rvl.id = mp.resident_vehicle_link_id
                JOIN residential_units ru ON ru.id = rvl.unit_id
                JOIN resident_profiles rp ON rp.id = rvl.resident_id
                WHERE rbi.lot_id = ?
                ORDER BY ru.code ASC, rbi.created_at DESC
                """, (rs, rowNum) -> {
            String status = rs.getString("status");
            return new ResidentRoomDto(
                    UUID.fromString(rs.getString("billing_id")),
                    UUID.fromString(rs.getString("unit_id")),
                    rs.getString("room_code"),
                    rs.getString("display_name"),
                    rs.getString("plate_normalized"),
                    rs.getString("vehicle_type"),
                    rs.getLong("amount_vnd"),
                    "PAID".equals(status),
                    status
            );
        }, lotId);
    }

    @Transactional
    public ResidentRoomDto createResident(UUID lotId, CreateResidentRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER, RoleName.MANAGER);
        if (request == null || request.roomCode() == null || request.roomCode().isBlank()
                || request.residentName() == null || request.residentName().isBlank()
                || request.plate() == null || request.plate().isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng nhập đủ mã phòng, tên cư dân và biển số xe");
        }
        String roomCode = request.roomCode().trim().toUpperCase(Locale.ROOT);
        String residentName = request.residentName().trim();
        String plate = request.plate().replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
        if (plate.length() < 5 || plate.length() > 20) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Biển số xe sau chuẩn hóa phải từ 5 đến 20 ký tự");
        }
        String vehicleType = normalizeVehicleType(request.vehicleType());
        if (request.monthlyFee() < 0 || request.monthlyFee() > MAX_MONTHLY_FEE_VND) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Phí gửi xe tháng phải từ 0 đến 50.000.000 ₫");
        }
        long fee = request.monthlyFee() > 0 ? request.monthlyFee() : ("CAR".equals(vehicleType) ? 1_200_000L : 120_000L);

        // Serialize concurrent resident registration per lot + plate
        jdbcTemplate.queryForObject("SELECT pg_advisory_xact_lock(hashtext(?))", Object.class, "RESIDENT:" + lotId + ":" + plate);

        List<UUID> existingUnits = jdbcTemplate.queryForList(
                "SELECT id FROM residential_units WHERE lot_id = ? AND code = ?",
                UUID.class, lotId, roomCode
        );
        UUID unitId;
        if (existingUnits.isEmpty()) {
            unitId = UUID.randomUUID();
            try {
                jdbcTemplate.update(
                        "INSERT INTO residential_units (id, lot_id, code, vehicle_quota, status) VALUES (?, ?, ?, 2, 'ACTIVE')",
                        unitId, lotId, roomCode
                );
            } catch (DataIntegrityViolationException ex) {
                unitId = jdbcTemplate.queryForObject(
                        "SELECT id FROM residential_units WHERE lot_id = ? AND code = ?",
                        UUID.class, lotId, roomCode
                );
            }
        } else {
            unitId = existingUnits.getFirst();
        }

        Integer activePlate = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM resident_vehicle_links WHERE lot_id = ? AND plate_normalized = ? AND status = 'ACTIVE'",
                Integer.class, lotId, plate
        );
        if (activePlate != null && activePlate > 0) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Biển số " + plate + " đã được đăng ký cư dân tại bãi này");
        }

        UUID residentId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO resident_profiles (id, lot_id, display_name, status) VALUES (?, ?, ?, 'ACTIVE')",
                residentId, lotId, residentName
        );
        jdbcTemplate.update(
                "INSERT INTO resident_unit_memberships (lot_id, resident_id, unit_id, status) VALUES (?, ?, ?, 'ACTIVE')",
                lotId, residentId, unitId
        );

        UUID rvlId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO resident_vehicle_links (id, lot_id, resident_id, unit_id, plate_normalized, vehicle_type, status)
                VALUES (?, ?, ?, ?, ?, ?, 'ACTIVE')
                """, rvlId, lotId, residentId, unitId, plate, vehicleType);

        List<UUID> plans = jdbcTemplate.queryForList(
                "SELECT id FROM pass_plans WHERE lot_id = ? AND active = TRUE ORDER BY CASE WHEN vehicle_type = ? THEN 0 ELSE 1 END LIMIT 1",
                UUID.class, lotId, vehicleType
        );
        UUID planId;
        if (plans.isEmpty()) {
            planId = UUID.randomUUID();
            jdbcTemplate.update(
                    "INSERT INTO pass_plans (id, lot_id, name, vehicle_type, price, valid_days, active) VALUES (?, ?, ?, ?, ?, 30, TRUE)",
                    planId, lotId, "Vé tháng cư dân " + vehicleType, vehicleType, fee
            );
        } else {
            planId = plans.getFirst();
        }

        Instant now = clock.instant();
        UUID passId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO monthly_passes (id, plan_id, lot_id, valid_from, valid_until, status, resident_vehicle_link_id)
                VALUES (?, ?, ?, ?, ?, 'ACTIVE', ?)
                """, passId, planId, lotId, Timestamp.from(now), Timestamp.from(now.plus(30, ChronoUnit.DAYS)), rvlId);

        YearMonth currentMonth = YearMonth.from(now.atZone(ZoneOffset.UTC));
        UUID billingId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO resident_billing_items (id, lot_id, monthly_pass_id, period_start, period_end, amount_vnd, status)
                VALUES (?, ?, ?, ?, ?, ?, 'OPEN')
                """, billingId, lotId, passId, Date.valueOf(currentMonth.atDay(1)), Date.valueOf(currentMonth.atEndOfMonth()), fee);

        auditService.record(
                principal.userId(),
                lotId,
                "RESIDENT_ADDED",
                "RESIDENTIAL_UNIT",
                unitId,
                null,
                Map.of("roomCode", roomCode, "residentName", residentName, "plate", plate, "fee", fee),
                "Thêm cư dân phòng " + roomCode + " (" + residentName + " — " + plate + ")"
        );
        return listResidents(lotId).stream().filter(r -> r.billingItemId().equals(billingId)).findFirst().orElseThrow();
    }

    @Transactional
    public ResidentRoomDto collectResidentFee(UUID lotId, UUID billingItemId) {
        SmartParkPrincipal principal = tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER, RoleName.MANAGER, RoleName.GUARD);
        int updated = jdbcTemplate.update(
                "UPDATE resident_billing_items SET status = 'PAID' WHERE id = ? AND lot_id = ? AND status = 'OPEN'",
                billingItemId, lotId
        );
        if (updated == 0) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy khoản phí cư dân chưa đóng để thu");
        }
        auditService.record(
                principal.userId(),
                lotId,
                "RESIDENT_FEE_COLLECTED",
                "RESIDENT_BILLING_ITEM",
                billingItemId,
                Map.of("status", "OPEN"),
                Map.of("status", "PAID"),
                "Thu phí gửi xe tháng cho hộ cư dân"
        );
        return listResidents(lotId).stream().filter(r -> r.billingItemId().equals(billingItemId)).findFirst().orElseThrow();
    }

    private String normalizeVehicleType(String raw) {
        if (raw == null || raw.isBlank()) return "MOTORBIKE";
        String up = raw.trim().toUpperCase(Locale.ROOT);
        if (up.contains("CAR") || up.contains("Ô TÔ")) return "CAR";
        if (up.contains("EBIKE") || up.contains("ĐIỆN")) return "EBIKE";
        return "MOTORBIKE";
    }
}
