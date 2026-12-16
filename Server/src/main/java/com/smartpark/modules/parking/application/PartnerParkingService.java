package com.smartpark.modules.parking.application;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.domain.VehicleType;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.common.security.TokenHasher;
import com.smartpark.modules.audit.application.AuditService;
import com.smartpark.modules.parking.api.dto.request.GateExitRequest;
import com.smartpark.modules.parking.api.dto.request.GatePayRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Live Partner lot operations & strict 2-step gate exit service (SRS BR-V3-01, BR-V3-04, PAID !== EXITED).
 */
@Service
public class PartnerParkingService {

    private static final SecureRandom TICKET_RANDOM = new SecureRandom();

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final ParkingOccupancyQueryPort occupancyQueryPort;
    private final AuditService auditService;
    private final Clock clock;

    public PartnerParkingService(JdbcTemplate jdbcTemplate,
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

    public record PartnerLotItemDto(
            UUID id,
            String name,
            String address,
            String lotType,
            String operatingMode,
            String uiPreset,
            long configVersion,
            int capacity,
            int present,
            int held,
            int available
    ) {
    }

    public record PartnerSessionDto(
            UUID id,
            UUID lotId,
            String plate,
            String vehicleType,
            String customerName,
            String smartId,
            Instant entryAt,
            Instant paidAt,
            Instant exitAt,
            long totalFee,
            String status,
            String parkingNote,
            String ticketQrCode,
            boolean theftLocked,
            boolean requiresSmartPassQr,
            boolean exitQrVerified
    ) {
    }

    public record RecordEntryRequest(
            String plate,
            String vehicleType,
            String parkingNote
    ) {
    }

    @Transactional(readOnly = true)
    public List<PartnerLotItemDto> listAccessibleLots() {
        SmartParkPrincipal principal = tenantAuthorizationService.requirePrincipal();
        List<UUID> lotIds = principal.grants().stream()
                .map(SmartParkPrincipal.RoleGrant::lotId)
                .filter(id -> id != null)
                .distinct()
                .toList();
        if (lotIds.isEmpty()) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Tài khoản chưa được phân quyền quản lý bãi xe nào");
        }
        tenantAuthorizationService.requirePartnerLotAccess(lotIds.getFirst());

        List<PartnerLotItemDto> results = new ArrayList<>();
        for (UUID lotId : lotIds) {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                    SELECT l.id, l.name, l.address, l.lot_type, l.operating_mode, l.ui_preset, l.config_version,
                           COALESCE((SELECT SUM(lc.capacity) FROM lot_capacities lc WHERE lc.lot_id = l.id), 0) AS total_capacity
                    FROM lots l WHERE l.id = ?
                    """, lotId);
            if (rows.isEmpty()) {
                continue;
            }
            Map<String, Object> row = rows.getFirst();
            int cap = ((Number) row.get("total_capacity")).intValue();
            Map<VehicleType, ParkingOccupancyQueryPort.OccupancyCounts> occ = occupancyQueryPort.findOccupancyByLot(lotId);
            int present = occ.values().stream().mapToInt(ParkingOccupancyQueryPort.OccupancyCounts::present).sum();
            int held = occ.values().stream().mapToInt(ParkingOccupancyQueryPort.OccupancyCounts::held).sum();
            results.add(new PartnerLotItemDto(
                    lotId,
                    (String) row.get("name"),
                    (String) row.get("address"),
                    (String) row.get("lot_type"),
                    (String) row.get("operating_mode"),
                    (String) row.get("ui_preset"),
                    ((Number) row.get("config_version")).longValue(),
                    cap,
                    present,
                    held,
                    Math.max(0, cap - present - held)
            ));
        }
        return results;
    }

    @Transactional(readOnly = true)
    public List<PartnerSessionDto> listLotSessions(UUID lotId) {
        tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER, RoleName.MANAGER, RoleName.GUARD);
        return jdbcTemplate.query("""
                SELECT ps.id, ps.lot_id, ps.user_id, ps.plate_normalized, ps.vehicle_type,
                       COALESCE(u.full_name, 'Khách vãng lai') AS customer_name,
                       COALESCE(u.smart_id, 'Vãng lai') AS smart_id,
                       ps.entry_at, ps.paid_at, ps.exit_at, ps.total_fee, ps.status, ps.parking_note,
                       ps.ticket_qr_code, ps.exit_qr_verified_at,
                       COALESCE(v.theft_locked, FALSE) AS theft_locked
                FROM parking_sessions ps
                LEFT JOIN users u ON u.id = ps.user_id
                LEFT JOIN vehicles v ON v.id = ps.vehicle_id
                WHERE ps.lot_id = ?
                ORDER BY ps.entry_at DESC
                LIMIT 80
                """, (rs, rowNum) -> {
            UUID id = UUID.fromString(rs.getString("id"));
            String storedTicket = rs.getString("ticket_qr_code");
            String effectiveTicket = storedTicket != null
                    ? storedTicket
                    : "SP-TKT-" + id.toString().substring(0, 6).toUpperCase(Locale.ROOT);
            boolean hasGoAccount = rs.getObject("user_id") != null;
            return new PartnerSessionDto(
                    id,
                    UUID.fromString(rs.getString("lot_id")),
                    rs.getString("plate_normalized"),
                    rs.getString("vehicle_type"),
                    rs.getString("customer_name"),
                    rs.getString("smart_id"),
                    toInstant(rs.getTimestamp("entry_at")),
                    toInstant(rs.getTimestamp("paid_at")),
                    toInstant(rs.getTimestamp("exit_at")),
                    rs.getLong("total_fee"),
                    rs.getString("status"),
                    rs.getString("parking_note"),
                    effectiveTicket,
                    rs.getBoolean("theft_locked"),
                    hasGoAccount,
                    rs.getTimestamp("exit_qr_verified_at") != null
            );
        }, lotId);
    }

    @Transactional
    public PartnerSessionDto recordEntry(UUID lotId, RecordEntryRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requirePartnerLotAccess(
                lotId, RoleName.OWNER, RoleName.MANAGER, RoleName.GUARD
        );
        if (request == null || request.plate() == null || request.plate().isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng nhập biển số xe hợp lệ");
        }
        String plate = request.plate().replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
        if (plate.length() < 5 || plate.length() > 20) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Biển số xe sau chuẩn hóa phải từ 5 đến 20 ký tự");
        }

        VehicleType vehicleType = parseVehicleType(request.vehicleType());

        List<String> lotStatuses = jdbcTemplate.queryForList(
                "SELECT status FROM lots WHERE id = ?",
                String.class, lotId
        );
        if (lotStatuses.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy bãi xe");
        }
        if (!"ACTIVE".equals(lotStatuses.getFirst())) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Bãi xe đang tạm ngưng hoặc chưa được duyệt hoạt động, không thể cho xe vào");
        }

        // Lock per-vehicle-type capacity row to prevent concurrent over-capacity race conditions
        List<Integer> lockedCapacities = jdbcTemplate.queryForList(
                "SELECT capacity FROM lot_capacities WHERE lot_id = ? AND vehicle_type = ? FOR UPDATE",
                Integer.class, lotId, vehicleType.name()
        );
        if (lockedCapacities.isEmpty() || lockedCapacities.getFirst() <= 0) {
            throw new ApiException(ErrorCode.CAPACITY_FULL, "Bãi xe không có sức chứa cấu hình cho loại phương tiện " + vehicleType.name());
        }
        int cap = lockedCapacities.getFirst();

        Integer activePlateCount = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM parking_sessions
                WHERE plate_normalized = ? AND status IN ('ACTIVE', 'AWAITING_PAYMENT', 'PAID', 'EXCEPTION')
                """, Integer.class, plate);
        if (activePlateCount != null && activePlateCount > 0) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Xe " + plate + " đang có phiên gửi chưa kết thúc. Không thể tạo trùng phiên");
        }

        Map<VehicleType, ParkingOccupancyQueryPort.OccupancyCounts> occ = occupancyQueryPort.findOccupancyByLot(lotId);
        ParkingOccupancyQueryPort.OccupancyCounts typeOcc = occ.getOrDefault(
                vehicleType, new ParkingOccupancyQueryPort.OccupancyCounts(0, 0)
        );
        if (cap - typeOcc.present() - typeOcc.held() <= 0) {
            throw new ApiException(ErrorCode.CAPACITY_FULL, "Bãi xe đã hết chỗ trống khả dụng cho loại xe " + vehicleType.name());
        }

        List<UUID> entryGates = jdbcTemplate.queryForList(
                "SELECT id FROM gates WHERE lot_id = ? AND direction IN ('ENTRY', 'BOTH') AND status = 'ACTIVE' LIMIT 1",
                UUID.class, lotId
        );
        if (entryGates.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Bãi xe chưa có cổng vào đang hoạt động");
        }

        List<UUID> tariffs = jdbcTemplate.queryForList(
                "SELECT id FROM tariffs WHERE lot_id = ? AND status = 'PUBLISHED' ORDER BY CASE WHEN vehicle_type = ? THEN 0 ELSE 1 END LIMIT 1",
                UUID.class, lotId, vehicleType.name()
        );
        if (tariffs.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Bãi xe chưa phát hành biểu phí cho loại xe này");
        }

        List<Map<String, Object>> matchedVehicles = jdbcTemplate.queryForList(
                "SELECT id, owner_user_id FROM vehicles WHERE plate_normalized = ? AND deleted_at IS NULL LIMIT 1",
                plate
        );
        UUID vehicleId = matchedVehicles.isEmpty() ? null : (UUID) matchedVehicles.getFirst().get("id");
        UUID userId = matchedVehicles.isEmpty() ? null : (UUID) matchedVehicles.getFirst().get("owner_user_id");

        UUID sessionId = UUID.randomUUID();
        Instant now = clock.instant();
        long fee = vehicleType == VehicleType.CAR ? 30000L : 10000L;
        String ticketQrCode = "SP-TKT-" + (100000 + TICKET_RANDOM.nextInt(900000));
        String note = (request.parkingNote() == null || request.parkingNote().isBlank())
                ? "Ghi nhận vào cổng tại bãi"
                : request.parkingNote().trim();

        jdbcTemplate.update("""
                INSERT INTO parking_sessions
                  (id, lot_id, user_id, vehicle_id, plate_normalized, entry_gate_id, tariff_id, status, entry_at, base_fee, total_fee, vehicle_type, parking_note, ticket_qr_code)
                VALUES (?, ?, ?, ?, ?, ?, ?, 'ACTIVE', ?, ?, ?, ?, ?, ?)
                """,
                sessionId, lotId, userId, vehicleId, plate, entryGates.getFirst(), tariffs.getFirst(),
                Timestamp.from(now), fee, fee, vehicleType.name(), note, ticketQrCode
        );

        auditService.record(
                principal.userId(),
                lotId,
                "GATE_ENTRY_RECORDED",
                "PARKING_SESSION",
                sessionId,
                null,
                Map.of("plate", plate, "vehicleType", vehicleType.name(), "status", "ACTIVE"),
                "Ghi nhận xe vào cổng: " + plate
        );

        return listLotSessions(lotId).stream()
                .filter(s -> s.id().equals(sessionId))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public PartnerSessionDto markSessionPaid(UUID lotId, UUID sessionId, GatePayRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requirePartnerLotAccess(
                lotId, RoleName.OWNER, RoleName.MANAGER, RoleName.GUARD
        );
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT ps.status, ps.plate_normalized, ps.total_fee, ps.user_id, ps.vehicle_id,
                       ps.ticket_qr_code, ps.exit_qr_verified_at,
                       COALESCE(v.theft_locked, FALSE) AS theft_locked
                FROM parking_sessions ps
                LEFT JOIN vehicles v ON v.id = ps.vehicle_id
                WHERE ps.id = ? AND ps.lot_id = ?
                FOR UPDATE OF ps
                """, sessionId, lotId);
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy phiên gửi xe tại bãi này");
        }
        Map<String, Object> row = rows.getFirst();
        String currentStatus = (String) row.get("status");
        String plate = (String) row.get("plate_normalized");
        if ("COMPLETED".equals(currentStatus) || "CANCELLED".equals(currentStatus)) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Phiên gửi xe đã kết thúc, không thể thu phí lại");
        }

        verifyGateExitSecurity(
                principal,
                lotId,
                sessionId,
                row,
                request != null ? request.exitPlate() : null,
                request != null ? request.qrToken() : null,
                request != null ? request.manualOverrideReason() : null
        );

        // Step 1 of 2-step exit: mark PAID only — NEVER release capacity until Step 2 confirmExit (PAID !== EXITED)
        jdbcTemplate.update(
                "UPDATE parking_sessions SET status = 'PAID', paid_at = COALESCE(paid_at, ?) WHERE id = ? AND lot_id = ?",
                Timestamp.from(clock.instant()), sessionId, lotId
        );

        auditService.record(
                principal.userId(),
                lotId,
                "SESSION_PAYMENT_RECORDED",
                "PARKING_SESSION",
                sessionId,
                Map.of("status", currentStatus),
                Map.of("status", "PAID", "plate", plate),
                "Bước 1 thu phí tại cổng (đã đối chiếu Biển số + QR) cho xe " + plate
        );

        return listLotSessions(lotId).stream()
                .filter(s -> s.id().equals(sessionId))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public PartnerSessionDto confirmSessionExit(UUID lotId, UUID sessionId, GateExitRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requirePartnerLotAccess(
                lotId, RoleName.OWNER, RoleName.MANAGER, RoleName.GUARD
        );
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT ps.status, ps.plate_normalized, ps.total_fee, ps.user_id, ps.vehicle_id,
                       ps.ticket_qr_code, ps.exit_qr_verified_at,
                       COALESCE(v.theft_locked, FALSE) AS theft_locked
                FROM parking_sessions ps
                LEFT JOIN vehicles v ON v.id = ps.vehicle_id
                WHERE ps.id = ? AND ps.lot_id = ?
                FOR UPDATE OF ps
                """, sessionId, lotId);
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy phiên gửi xe tại bãi này");
        }
        Map<String, Object> row = rows.getFirst();
        String currentStatus = (String) row.get("status");
        String plate = (String) row.get("plate_normalized");
        long totalFee = ((Number) row.get("total_fee")).longValue();

        if ("COMPLETED".equals(currentStatus)) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Xe " + plate + " đã xác nhận xuất bãi trước đó");
        }
        if (!"PAID".equals(currentStatus) && totalFee > 0) {
            throw new ApiException(ErrorCode.PAYMENT_REQUIRED, "Phiên gửi xe chưa hoàn tất bước 1 thanh toán, không thể xác nhận xe ra");
        }

        verifyGateExitSecurity(
                principal,
                lotId,
                sessionId,
                row,
                request != null ? request.exitPlate() : null,
                request != null ? request.qrToken() : null,
                request != null ? request.manualOverrideReason() : null
        );

        List<UUID> exitGates = jdbcTemplate.queryForList(
                "SELECT id FROM gates WHERE lot_id = ? AND direction IN ('EXIT', 'BOTH') AND status = 'ACTIVE' LIMIT 1",
                UUID.class, lotId
        );
        UUID exitGateId = exitGates.isEmpty() ? null : exitGates.getFirst();

        jdbcTemplate.update(
                "UPDATE parking_sessions SET status = 'COMPLETED', exit_at = ?, exit_gate_id = ? WHERE id = ? AND lot_id = ?",
                Timestamp.from(clock.instant()), exitGateId, sessionId, lotId
        );

        auditService.record(
                principal.userId(),
                lotId,
                "GATE_EXIT_CONFIRMED",
                "PARKING_SESSION",
                sessionId,
                Map.of("status", currentStatus),
                Map.of("status", "COMPLETED", "plate", plate),
                "Bước 2 xác nhận xe " + plate + " đã qua cổng (đã đối chiếu Biển số + QR) và giải phóng sức chứa"
        );

        return listLotSessions(lotId).stream()
                .filter(s -> s.id().equals(sessionId))
                .findFirst()
                .orElseThrow();
    }

    /**
     * Enforces SRS FR-M3-04 & FR-M3-05 two-factor gate exit security:
     * 1. Rejects vehicles with theft_locked = TRUE immediately.
     * 2. Verifies exitPlate matches entry plate_normalized.
     * 3. Verifies single-use 60s SmartPass QR (for Go users) or gate ticket QR (for guests),
     *    unless already verified during Step 1 payment or authorized manual override with reason >= 10 chars.
     */
    private void verifyGateExitSecurity(SmartParkPrincipal principal,
                                        UUID lotId,
                                        UUID sessionId,
                                        Map<String, Object> row,
                                        String rawExitPlate,
                                        String rawQrToken,
                                        String rawManualOverrideReason) {
        String entryPlate = (String) row.get("plate_normalized");
        boolean theftLocked = Boolean.TRUE.equals(row.get("theft_locked"));
        if (theftLocked) {
            auditService.record(
                    principal.userId(),
                    lotId,
                    "GATE_THEFT_LOCK_BLOCKED",
                    "PARKING_SESSION",
                    sessionId,
                    Map.of("plate", entryPlate),
                    Map.of("blocked", true, "reason", "THEFT_LOCKED"),
                    "Cảnh báo an ninh: Xe " + entryPlate + " đang bật Khóa chống trộm, chặn ra cổng"
            );
            throw new ApiException(
                    ErrorCode.FORBIDDEN,
                    "Cảnh báo an ninh: Xe " + entryPlate + " đang bật Khóa chống trộm trên SmartPark Go. Từ chối thanh toán và mở cổng!"
            );
        }

        String normalizedExitPlate = rawExitPlate == null
                ? ""
                : rawExitPlate.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
        if (normalizedExitPlate.isBlank()) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR,
                    "Vui lòng quét hoặc nhập lại biển số xe tại cổng ra để đối chiếu với biển số lúc vào"
            );
        }
        if (!normalizedExitPlate.equals(entryPlate)) {
            auditService.record(
                    principal.userId(),
                    lotId,
                    "GATE_PLATE_MISMATCH",
                    "PARKING_SESSION",
                    sessionId,
                    Map.of("entryPlate", entryPlate),
                    Map.of("exitPlate", normalizedExitPlate),
                    "Cảnh báo lệch biển số vào/ra: vào " + entryPlate + " ≠ ra " + normalizedExitPlate
            );
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR,
                    "Biển số quét tại cổng ra (" + normalizedExitPlate + ") KHÔNG khớp với biển số lúc xe vào (" + entryPlate + ")!"
            );
        }

        // If QR was already verified during Step 1 payment, Step 2 exit only needs matching exitPlate + theftLock check
        if (row.get("exit_qr_verified_at") != null) {
            return;
        }

        String overrideReason = rawManualOverrideReason == null ? "" : rawManualOverrideReason.trim();
        if (!overrideReason.isEmpty()) {
            if (overrideReason.length() < 10) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Lý do xử lý ngoại lệ không có QR phải có ít nhất 10 ký tự");
            }
            jdbcTemplate.update(
                    "UPDATE parking_sessions SET exit_qr_verified_at = ? WHERE id = ?",
                    Timestamp.from(clock.instant()), sessionId
            );
            auditService.record(
                    principal.userId(),
                    lotId,
                    "GATE_MANUAL_OVERRIDE",
                    "PARKING_SESSION",
                    sessionId,
                    Map.of("plate", entryPlate),
                    Map.of("override", true),
                    "Ngoại lệ xác nhận ra cổng không có QR: " + overrideReason
            );
            return;
        }

        String qrToken = rawQrToken == null ? "" : rawQrToken.trim();
        if (qrToken.isEmpty()) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR,
                    "Thiếu mã QR xác thực! Vui lòng quét SmartPass QR của tài xế (hoặc QR vé lượt) trước khi thu phí và cho xe ra"
            );
        }

        UUID sessionUserId = (UUID) row.get("user_id");
        Instant now = clock.instant();

        if (sessionUserId != null) {
            String tokenHash = TokenHasher.sha256Hex(qrToken);
            List<Map<String, Object>> tokens = jdbcTemplate.queryForList("""
                    SELECT id, user_id, expires_at, used_at
                    FROM smartpass_qr_tokens
                    WHERE token_hash = ?
                    FOR UPDATE
                    """, tokenHash);
            if (tokens.isEmpty()) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Mã SmartPass QR không hợp lệ hoặc không tồn tại trên hệ thống");
            }
            Map<String, Object> tokenRow = tokens.getFirst();
            UUID tokenOwnerId = (UUID) tokenRow.get("user_id");
            if (!sessionUserId.equals(tokenOwnerId)) {
                throw new ApiException(ErrorCode.FORBIDDEN, "Mã SmartPass QR không thuộc tài khoản chủ xe của phiên gửi này");
            }
            if (tokenRow.get("used_at") != null) {
                throw new ApiException(ErrorCode.VERSION_CONFLICT, "Mã SmartPass QR này đã được sử dụng trước đó. Vui lòng tạo mã QR mới trên SmartPark Go");
            }
            Instant expiresAt = ((Timestamp) tokenRow.get("expires_at")).toInstant();
            if (expiresAt.isBefore(now)) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Mã SmartPass QR đã hết hạn 60 giây. Vui lòng làm mới mã QR trên SmartPark Go");
            }
            jdbcTemplate.update(
                    "UPDATE smartpass_qr_tokens SET used_at = ?, used_session_id = ? WHERE id = ?",
                    Timestamp.from(now), sessionId, tokenRow.get("id")
            );
        } else {
            String storedTicket = (String) row.get("ticket_qr_code");
            String expectedTicket = storedTicket != null
                    ? storedTicket
                    : "SP-TKT-" + sessionId.toString().substring(0, 6).toUpperCase(Locale.ROOT);
            if (!qrToken.equalsIgnoreCase(expectedTicket)) {
                throw new ApiException(
                        ErrorCode.VALIDATION_ERROR,
                        "Mã QR vé lượt không khớp với phiên gửi của xe " + entryPlate
                );
            }
        }

        jdbcTemplate.update(
                "UPDATE parking_sessions SET exit_qr_verified_at = ? WHERE id = ?",
                Timestamp.from(now), sessionId
        );
    }

    private VehicleType parseVehicleType(String raw) {
        if (raw == null || raw.isBlank()) {
            return VehicleType.MOTORBIKE;
        }
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        if (upper.contains("Ô TÔ") || upper.contains("CAR")) {
            return VehicleType.CAR;
        }
        if (upper.contains("ĐIỆN") || upper.contains("EBIKE")) {
            return VehicleType.EBIKE;
        }
        return VehicleType.MOTORBIKE;
    }

    private Instant toInstant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }
}
