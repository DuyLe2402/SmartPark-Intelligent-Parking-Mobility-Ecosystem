package com.smartpark.modules.partner.application;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import com.smartpark.modules.parking.application.ParkingOccupancyQueryPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Live PostgreSQL query and governance service for Public discovery and Control Portal (S02, S14, S15, S21-S24, S49).
 */
@Service
public class ControlOperationsService {

    private static final Set<String> ALLOWED_CREDIT_STATUSES = Set.of("INACTIVE", "ACTIVE", "OVERDUE", "SUSPENDED");

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final ParkingOccupancyQueryPort occupancyQueryPort;
    private final AuditService auditService;
    private final Clock clock;

    public ControlOperationsService(JdbcTemplate jdbcTemplate,
                                    TenantAuthorizationService tenantAuthorizationService,
                                    ParkingOccupancyQueryPort occupancyQueryPort,
                                    AuditService auditService,
                                    Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.occupancyQueryPort = occupancyQueryPort;
        this.auditService = auditService;
        this.clock = clock;
    }

    public record LotLiveSummaryDto(
            UUID id,
            String name,
            String address,
            String partnerName,
            String lotType,
            String environment,
            String operatingMode,
            String uiPreset,
            String status,
            long configVersion,
            int capacity,
            int present,
            int held,
            int available,
            Map<String, Boolean> capabilities
    ) {
    }

    public record SystemSessionDto(
            UUID id,
            UUID lotId,
            String lotName,
            String plate,
            String vehicleType,
            String customerName,
            String smartId,
            Instant entryAt,
            Instant paidAt,
            Instant exitAt,
            long totalFee,
            String status,
            String parkingNote
    ) {
    }

    public record PostpaidAccountDto(
            UUID userId,
            UUID walletId,
            String smartId,
            String customerName,
            String email,
            long mainBalance,
            boolean creditEnabled,
            long creditLimit,
            long creditUsed,
            long overdueDays,
            String creditStatus
    ) {
    }

    public record UpdatePostpaidRequest(
            Long creditLimit,
            String creditStatus,
            String reason
    ) {
    }

    public record AuditLogItemDto(
            UUID id,
            Instant createdAt,
            String actorName,
            String actorRole,
            String action,
            String entityType,
            UUID entityId,
            String reason
    ) {
    }

    public record CustomerSummaryDto(
            UUID userId,
            String smartId,
            String fullName,
            String email,
            String phone,
            String status,
            int vehicleCount,
            long mainBalance,
            long creditUsed,
            String creditStatus
    ) {
    }

    public record PartnerSummaryDto(
            UUID lotId,
            String name,
            String ownerName,
            String lotType,
            String operatingMode,
            String status,
            int lotsCount,
            long monthlyRevenue
    ) {
    }

    public record UpdatePartnerStatusRequest(String status, String reason) {
    }

    public record KycVehicleItemDto(
            UUID vehicleId,
            String smartId,
            String ownerName,
            String plate,
            String vehicleType,
            boolean verified,
            String status
    ) {
    }

    public record ReviewKycRequest(String decision, String reason) {
    }

    public record MaintenanceStateDto(
            boolean enabled,
            int version,
            String reason,
            Instant effectiveAt
    ) {
    }

    public record ToggleMaintenanceRequest(boolean enabled, String reason) {
    }

    @Transactional(readOnly = true)
    public List<LotLiveSummaryDto> listPublicLots() {
        return loadLotsWithLiveOccupancy(true);
    }

    @Transactional(readOnly = true)
    public List<LotLiveSummaryDto> listControlLots() {
        tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_SUPPORT, RoleName.SYS_ACCOUNTANT);
        return loadLotsWithLiveOccupancy(false);
    }

    @Transactional(readOnly = true)
    public List<SystemSessionDto> listControlSessions(String status, String query) {
        tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_SUPPORT, RoleName.SYS_ACCOUNTANT);
        StringBuilder sql = new StringBuilder("""
                SELECT ps.id, ps.lot_id, l.name AS lot_name, ps.plate_normalized, ps.vehicle_type,
                       COALESCE(u.full_name, 'Khách vãng lai') AS customer_name,
                       COALESCE(u.smart_id, 'Vãng lai') AS smart_id,
                       ps.entry_at, ps.paid_at, ps.exit_at, ps.total_fee, ps.status, ps.parking_note
                FROM parking_sessions ps
                JOIN lots l ON l.id = ps.lot_id
                LEFT JOIN users u ON u.id = ps.user_id
                WHERE 1=1
                """);
        List<Object> params = new ArrayList<>();
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            String normalizedStatus = "PAID_PENDING_EXIT".equalsIgnoreCase(status)
                    ? "PAID"
                    : "EXITED".equalsIgnoreCase(status) ? "COMPLETED" : status.trim().toUpperCase(Locale.ROOT);
            sql.append(" AND ps.status = ?");
            params.add(normalizedStatus);
        }
        if (query != null && !query.isBlank()) {
            String like = "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
            sql.append(" AND (LOWER(ps.plate_normalized) LIKE ? OR LOWER(COALESCE(u.smart_id, '')) LIKE ? OR LOWER(COALESCE(u.full_name, '')) LIKE ?)");
            params.add(like);
            params.add(like);
            params.add(like);
        }
        sql.append(" ORDER BY ps.entry_at DESC LIMIT 100");

        return jdbcTemplate.query(sql.toString(), (rs, rowNum) -> new SystemSessionDto(
                UUID.fromString(rs.getString("id")),
                UUID.fromString(rs.getString("lot_id")),
                rs.getString("lot_name"),
                rs.getString("plate_normalized"),
                rs.getString("vehicle_type"),
                rs.getString("customer_name"),
                rs.getString("smart_id"),
                toInstant(rs.getTimestamp("entry_at")),
                toInstant(rs.getTimestamp("paid_at")),
                toInstant(rs.getTimestamp("exit_at")),
                rs.getLong("total_fee"),
                rs.getString("status"),
                rs.getString("parking_note")
        ), params.toArray());
    }

    @Transactional(readOnly = true)
    public List<PostpaidAccountDto> listPostpaidAccounts() {
        tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_ACCOUNTANT, RoleName.SYS_SUPPORT);
        Instant now = clock.instant();
        return jdbcTemplate.query("""
                SELECT w.id AS wallet_id, u.id AS user_id, u.smart_id, u.full_name, u.email,
                       w.main_balance, w.credit_enabled, w.credit_limit, w.credit_used, w.credit_status, w.credit_due_at
                FROM wallets w
                JOIN users u ON u.id = w.user_id
                ORDER BY w.credit_used DESC, u.smart_id ASC
                """, (rs, rowNum) -> {
            Instant dueAt = toInstant(rs.getTimestamp("credit_due_at"));
            long creditUsed = rs.getLong("credit_used");
            long overdueDays = 0L;
            if (creditUsed > 0 && dueAt != null && dueAt.isBefore(now)) {
                overdueDays = Math.max(1L, ChronoUnit.DAYS.between(dueAt, now));
            }
            return new PostpaidAccountDto(
                    UUID.fromString(rs.getString("user_id")),
                    UUID.fromString(rs.getString("wallet_id")),
                    rs.getString("smart_id"),
                    rs.getString("full_name"),
                    rs.getString("email"),
                    rs.getLong("main_balance"),
                    rs.getBoolean("credit_enabled"),
                    rs.getLong("credit_limit"),
                    creditUsed,
                    overdueDays,
                    rs.getString("credit_status")
            );
        });
    }

    @Transactional
    public PostpaidAccountDto updatePostpaidAccount(UUID userId, UpdatePostpaidRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN);
        if (request == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Dữ liệu cập nhật ví trả sau không được để trống");
        }
        String reason = request.reason() == null ? "" : request.reason().trim();
        if (reason.length() < 5 || reason.length() > 300) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Lý do điều chỉnh ví trả sau phải từ 5 đến 300 ký tự");
        }
        if (request.creditLimit() != null && request.creditLimit() < 0) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Hạn mức ví trả sau không được nhỏ hơn 0");
        }
        String nextStatus = null;
        if (request.creditStatus() != null && !request.creditStatus().isBlank()) {
            nextStatus = request.creditStatus().trim().toUpperCase(Locale.ROOT);
            if (!ALLOWED_CREDIT_STATUSES.contains(nextStatus)) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Trạng thái ví trả sau không hợp lệ");
            }
        }

        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT w.id, w.credit_limit, w.credit_used, w.credit_status, w.credit_enabled
                FROM wallets w WHERE w.user_id = ?
                """, userId);
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy ví trả sau của người dùng");
        }
        Map<String, Object> before = rows.getFirst();
        UUID walletId = (UUID) before.get("id");
        long currentLimit = ((Number) before.get("credit_limit")).longValue();
        long currentUsed = ((Number) before.get("credit_used")).longValue();
        String currentStatus = (String) before.get("credit_status");

        long finalLimit = request.creditLimit() != null ? request.creditLimit() : currentLimit;
        String finalStatus = nextStatus != null ? nextStatus : currentStatus;
        boolean finalEnabled = !"INACTIVE".equals(finalStatus);

        // SRS BE-10: Updating credit_limit NEVER erases existing credit_used debt.
        jdbcTemplate.update("""
                UPDATE wallets
                SET credit_limit = ?, credit_status = ?, credit_enabled = ?
                WHERE id = ?
                """, finalLimit, finalStatus, finalEnabled, walletId);

        Map<String, Object> beforeData = Map.of(
                "creditLimit", currentLimit,
                "creditUsed", currentUsed,
                "creditStatus", currentStatus
        );
        Map<String, Object> afterData = Map.of(
                "creditLimit", finalLimit,
                "creditUsed", currentUsed,
                "creditStatus", finalStatus
        );
        auditService.record(
                principal.userId(),
                null,
                "POSTPAID_POLICY_UPDATED",
                "WALLET",
                walletId,
                beforeData,
                afterData,
                reason
        );

        return listPostpaidAccounts().stream()
                .filter(a -> a.userId().equals(userId))
                .findFirst()
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy ví trả sau sau cập nhật"));
    }

    @Transactional(readOnly = true)
    public List<AuditLogItemDto> listAuditLogs() {
        tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_SUPPORT, RoleName.SYS_ACCOUNTANT);
        return jdbcTemplate.query("""
                SELECT a.id, a.created_at,
                       COALESCE(u.full_name, 'Hệ thống') AS actor_name,
                       COALESCE((SELECT ur.role FROM user_roles ur WHERE ur.user_id = a.actor_id AND ur.status = 'ACTIVE' LIMIT 1), 'SYSTEM') AS actor_role,
                       a.action, a.entity_type, a.entity_id, a.reason
                FROM audit_logs a
                LEFT JOIN users u ON u.id = a.actor_id
                ORDER BY a.created_at DESC
                LIMIT 60
                """, (rs, rowNum) -> {
            String entityIdStr = rs.getString("entity_id");
            return new AuditLogItemDto(
                    UUID.fromString(rs.getString("id")),
                    toInstant(rs.getTimestamp("created_at")),
                    rs.getString("actor_name"),
                    rs.getString("actor_role"),
                    rs.getString("action"),
                    rs.getString("entity_type"),
                    entityIdStr == null ? null : UUID.fromString(entityIdStr),
                    rs.getString("reason")
            );
        });
    }

    @Transactional(readOnly = true)
    public List<CustomerSummaryDto> listCustomers() {
        tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_SUPPORT, RoleName.SYS_ACCOUNTANT);
        return jdbcTemplate.query("""
                SELECT u.id, u.smart_id, u.full_name, u.email, u.phone, u.status,
                       (SELECT COUNT(*) FROM vehicles v WHERE v.owner_user_id = u.id AND v.deleted_at IS NULL) AS vehicle_count,
                       COALESCE(w.main_balance, 0) AS main_balance,
                       COALESCE(w.credit_used, 0) AS credit_used,
                       COALESCE(w.credit_status, 'INACTIVE') AS credit_status
                FROM users u
                JOIN user_roles ur ON ur.user_id = u.id AND ur.role IN ('DRIVER', 'GUEST') AND ur.status = 'ACTIVE'
                LEFT JOIN wallets w ON w.user_id = u.id
                ORDER BY u.smart_id ASC
                """, (rs, rowNum) -> new CustomerSummaryDto(
                UUID.fromString(rs.getString("id")),
                rs.getString("smart_id"),
                rs.getString("full_name"),
                rs.getString("email"),
                rs.getString("phone"),
                rs.getString("status"),
                rs.getInt("vehicle_count"),
                rs.getLong("main_balance"),
                rs.getLong("credit_used"),
                rs.getString("credit_status")
        ));
    }

    @Transactional(readOnly = true)
    public List<PartnerSummaryDto> listPartners() {
        tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_SUPPORT, RoleName.SYS_ACCOUNTANT);
        return jdbcTemplate.query("""
                SELECT l.id, l.name, l.lot_type, l.operating_mode, l.status,
                       COALESCE((SELECT u.full_name FROM user_roles ur JOIN users u ON u.id = ur.user_id
                                 WHERE ur.lot_id = l.id AND ur.role = 'OWNER' AND ur.status = 'ACTIVE' LIMIT 1), 'Đối tác SmartPark') AS owner_name,
                       COALESCE((SELECT SUM(ps.total_fee) FROM parking_sessions ps WHERE ps.lot_id = l.id AND ps.status IN ('PAID', 'COMPLETED')), 0) AS revenue
                FROM lots l
                ORDER BY CASE WHEN l.status = 'PENDING' THEN 0 ELSE 1 END, l.created_at ASC
                """, (rs, rowNum) -> {
            String rawStatus = rs.getString("status");
            String mappedStatus = "PENDING".equals(rawStatus) ? "PENDING_APPROVAL" : rawStatus;
            return new PartnerSummaryDto(
                    UUID.fromString(rs.getString("id")),
                    rs.getString("name"),
                    rs.getString("owner_name"),
                    rs.getString("lot_type"),
                    rs.getString("operating_mode"),
                    mappedStatus,
                    1,
                    rs.getLong("revenue")
            );
        });
    }

    @Transactional
    public PartnerSummaryDto updatePartnerStatus(UUID lotId, UpdatePartnerStatusRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN);
        if (request == null || request.status() == null || request.status().isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Trạng thái đối tác không được để trống");
        }
        String targetStatus = request.status().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("ACTIVE", "SUSPENDED").contains(targetStatus)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Trạng thái đối tác chỉ chấp nhận ACTIVE hoặc SUSPENDED");
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("SELECT name, status FROM lots WHERE id = ?", lotId);
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy bãi xe đối tác");
        }
        String prevStatus = (String) rows.getFirst().get("status");
        String lotName = (String) rows.getFirst().get("name");
        String reason = (request.reason() == null || request.reason().isBlank())
                ? ("ACTIVE".equals(targetStatus) ? "Phê duyệt kích hoạt đối tác " + lotName : "Tạm ngưng đối tác " + lotName)
                : request.reason().trim();

        jdbcTemplate.update("UPDATE lots SET status = ? WHERE id = ?", targetStatus, lotId);
        auditService.record(
                principal.userId(),
                lotId,
                "ACTIVE".equals(targetStatus) ? "PARTNER_APPROVED" : "PARTNER_SUSPENDED",
                "LOT",
                lotId,
                Map.of("status", prevStatus),
                Map.of("status", targetStatus),
                reason
        );
        return listPartners().stream().filter(p -> p.lotId().equals(lotId)).findFirst().orElseThrow();
    }

    @Transactional(readOnly = true)
    public List<KycVehicleItemDto> listKycVehicles() {
        tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_SUPPORT, RoleName.SYS_ACCOUNTANT);
        return jdbcTemplate.query("""
                SELECT v.id, u.smart_id, u.full_name, v.plate_normalized, v.vehicle_type, v.is_verified
                FROM vehicles v
                JOIN users u ON u.id = v.owner_user_id
                WHERE v.deleted_at IS NULL
                ORDER BY v.is_verified ASC, v.created_at DESC
                """, (rs, rowNum) -> {
            boolean verified = rs.getBoolean("is_verified");
            return new KycVehicleItemDto(
                    UUID.fromString(rs.getString("id")),
                    rs.getString("smart_id"),
                    rs.getString("full_name"),
                    rs.getString("plate_normalized"),
                    rs.getString("vehicle_type"),
                    verified,
                    verified ? "APPROVED" : "PENDING"
            );
        });
    }

    @Transactional
    public KycVehicleItemDto reviewKycVehicle(UUID vehicleId, ReviewKycRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_SUPPORT);
        if (request == null || request.decision() == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng chọn quyết định duyệt hồ sơ phương tiện");
        }
        String decision = request.decision().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("APPROVED", "REJECTED").contains(decision)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Quyết định KYC chỉ chấp nhận APPROVED hoặc REJECTED");
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT plate_normalized, is_verified FROM vehicles WHERE id = ? AND deleted_at IS NULL",
                vehicleId
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy hồ sơ phương tiện");
        }
        boolean nextVerified = "APPROVED".equals(decision);
        String plate = (String) rows.getFirst().get("plate_normalized");
        jdbcTemplate.update("UPDATE vehicles SET is_verified = ? WHERE id = ?", nextVerified, vehicleId);

        String reason = (request.reason() == null || request.reason().isBlank())
                ? (nextVerified ? "Phê duyệt giấy đăng ký xe " + plate : "Từ chối hồ sơ xe " + plate)
                : request.reason().trim();
        auditService.record(
                principal.userId(),
                null,
                nextVerified ? "VEHICLE_KYC_APPROVED" : "VEHICLE_KYC_REJECTED",
                "VEHICLE",
                vehicleId,
                Map.of("isVerified", rows.getFirst().get("is_verified")),
                Map.of("isVerified", nextVerified),
                reason
        );
        return listKycVehicles().stream().filter(v -> v.vehicleId().equals(vehicleId)).findFirst().orElseThrow();
    }

    @Transactional(readOnly = true)
    public MaintenanceStateDto getMaintenanceState() {
        tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_SUPPORT, RoleName.SYS_ACCOUNTANT);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT version, (value->>'enabled')::boolean AS enabled, COALESCE(value->>'reason', '') AS reason, effective_at
                FROM system_settings
                WHERE key = 'PLATFORM_MAINTENANCE'
                ORDER BY version DESC
                LIMIT 1
                """);
        if (rows.isEmpty()) {
            return new MaintenanceStateDto(false, 0, "Hoạt động bình thường", clock.instant());
        }
        Map<String, Object> row = rows.getFirst();
        return new MaintenanceStateDto(
                Boolean.TRUE.equals(row.get("enabled")),
                ((Number) row.get("version")).intValue(),
                (String) row.get("reason"),
                toInstant((Timestamp) row.get("effective_at"))
        );
    }

    @Transactional
    public MaintenanceStateDto toggleMaintenance(ToggleMaintenanceRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN);
        if (request == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Thiếu trạng thái chế độ bảo trì");
        }
        MaintenanceStateDto current = getMaintenanceState();
        int nextVersion = current.version() + 1;
        String reason = (request.reason() == null || request.reason().isBlank())
                ? (request.enabled() ? "Bật chế độ bảo trì toàn hệ thống" : "Tắt chế độ bảo trì toàn hệ thống")
                : request.reason().trim();
        String jsonValue = "{\"enabled\":" + request.enabled() + ",\"reason\":\"" + reason.replace("\"", "'") + "\"}";

        jdbcTemplate.update("""
                INSERT INTO system_settings (key, version, value, effective_at, changed_by)
                VALUES ('PLATFORM_MAINTENANCE', ?, ?::jsonb, ?, ?)
                """, nextVersion, jsonValue, Timestamp.from(clock.instant()), principal.userId());

        auditService.record(
                principal.userId(),
                null,
                "MAINTENANCE_MODE_UPDATED",
                "SYSTEM_SETTINGS",
                null,
                Map.of("enabled", current.enabled(), "version", current.version()),
                Map.of("enabled", request.enabled(), "version", nextVersion),
                reason
        );
        return getMaintenanceState();
    }

    private List<LotLiveSummaryDto> loadLotsWithLiveOccupancy(boolean activeOnly) {
        String sql = """
                SELECT l.id, l.name, l.address, l.lot_type, l.environment, l.operating_mode, l.ui_preset, l.status, l.config_version,
                       COALESCE((SELECT u.full_name FROM user_roles ur JOIN users u ON u.id = ur.user_id
                                 WHERE ur.lot_id = l.id AND ur.role = 'OWNER' AND ur.status = 'ACTIVE' LIMIT 1), 'Đối tác SmartPark') AS partner_name,
                       COALESCE((SELECT SUM(lc.capacity) FROM lot_capacities lc WHERE lc.lot_id = l.id), 0) AS total_capacity
                FROM lots l
                """ + (activeOnly ? " WHERE l.status = 'ACTIVE'" : "") + " ORDER BY l.created_at ASC, l.name ASC";

        List<Map<String, Object>> lotRows = jdbcTemplate.queryForList(sql);
        Map<UUID, Map<String, Boolean>> capsByLot = new LinkedHashMap<>();
        jdbcTemplate.query("SELECT lot_id, capability, enabled FROM lot_capabilities ORDER BY capability ASC", rs -> {
            UUID lotId = UUID.fromString(rs.getString("lot_id"));
            capsByLot.computeIfAbsent(lotId, k -> new LinkedHashMap<>())
                    .put(rs.getString("capability"), rs.getBoolean("enabled"));
        });

        List<LotLiveSummaryDto> results = new ArrayList<>(lotRows.size());
        for (Map<String, Object> row : lotRows) {
            UUID lotId = (UUID) row.get("id");
            int capacity = ((Number) row.get("total_capacity")).intValue();
            Map<?, ParkingOccupancyQueryPort.OccupancyCounts> occ = occupancyQueryPort.findOccupancyByLot(lotId);
            int present = occ.values().stream().mapToInt(ParkingOccupancyQueryPort.OccupancyCounts::present).sum();
            int held = occ.values().stream().mapToInt(ParkingOccupancyQueryPort.OccupancyCounts::held).sum();
            int available = Math.max(0, capacity - present - held);

            Map<String, Boolean> capMap = new LinkedHashMap<>();
            Map<String, Boolean> stored = capsByLot.getOrDefault(lotId, Map.of());
            for (String cap : LotCapabilityGovernanceService.CANONICAL_CAPABILITIES) {
                capMap.put(cap, stored.getOrDefault(cap, false));
            }

            results.add(new LotLiveSummaryDto(
                    lotId,
                    (String) row.get("name"),
                    (String) row.get("address"),
                    (String) row.get("partner_name"),
                    (String) row.get("lot_type"),
                    (String) row.get("environment"),
                    (String) row.get("operating_mode"),
                    (String) row.get("ui_preset"),
                    (String) row.get("status"),
                    ((Number) row.get("config_version")).longValue(),
                    capacity,
                    present,
                    held,
                    available,
                    capMap
            ));
        }
        return results;
    }

    private Instant toInstant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }
}
