package com.smartpark.modules.parking.application;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.domain.VehicleType;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
            String parkingNote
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
                SELECT ps.id, ps.lot_id, ps.plate_normalized, ps.vehicle_type,
                       COALESCE(u.full_name, 'Khách vãng lai') AS customer_name,
                       COALESCE(u.smart_id, 'Vãng lai') AS smart_id,
                       ps.entry_at, ps.paid_at, ps.exit_at, ps.total_fee, ps.status, ps.parking_note
                FROM parking_sessions ps
                LEFT JOIN users u ON u.id = ps.user_id
                WHERE ps.lot_id = ?
                ORDER BY ps.entry_at DESC
                LIMIT 80
                """, (rs, rowNum) -> new PartnerSessionDto(
                UUID.fromString(rs.getString("id")),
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
                rs.getString("parking_note")
        ), lotId);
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

        Integer activePlateCount = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM parking_sessions
                WHERE plate_normalized = ? AND status IN ('ACTIVE', 'AWAITING_PAYMENT', 'PAID', 'EXCEPTION')
                """, Integer.class, plate);
        if (activePlateCount != null && activePlateCount > 0) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Xe " + plate + " đang có phiên gửi chưa kết thúc. Không thể tạo trùng phiên");
        }

        Integer typeCapacity = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(capacity), 0) FROM lot_capacities WHERE lot_id = ?",
                Integer.class, lotId
        );
        int cap = typeCapacity == null ? 0 : typeCapacity;
        Map<VehicleType, ParkingOccupancyQueryPort.OccupancyCounts> occ = occupancyQueryPort.findOccupancyByLot(lotId);
        int present = occ.values().stream().mapToInt(ParkingOccupancyQueryPort.OccupancyCounts::present).sum();
        int held = occ.values().stream().mapToInt(ParkingOccupancyQueryPort.OccupancyCounts::held).sum();
        if (cap - present - held <= 0) {
            throw new ApiException(ErrorCode.CAPACITY_FULL, "Bãi xe đã hết chỗ trống khả dụng, không thể tiếp nhận thêm xe");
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
        String note = (request.parkingNote() == null || request.parkingNote().isBlank())
                ? "Ghi nhận vào cổng tại bãi"
                : request.parkingNote().trim();

        jdbcTemplate.update("""
                INSERT INTO parking_sessions
                  (id, lot_id, user_id, vehicle_id, plate_normalized, entry_gate_id, tariff_id, status, entry_at, base_fee, total_fee, vehicle_type, parking_note)
                VALUES (?, ?, ?, ?, ?, ?, ?, 'ACTIVE', ?, ?, ?, ?, ?)
                """,
                sessionId, lotId, userId, vehicleId, plate, entryGates.getFirst(), tariffs.getFirst(),
                Timestamp.from(now), fee, fee, vehicleType.name(), note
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
    public PartnerSessionDto markSessionPaid(UUID lotId, UUID sessionId) {
        SmartParkPrincipal principal = tenantAuthorizationService.requirePartnerLotAccess(
                lotId, RoleName.OWNER, RoleName.MANAGER, RoleName.GUARD
        );
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT status, plate_normalized, total_fee FROM parking_sessions WHERE id = ? AND lot_id = ?",
                sessionId, lotId
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy phiên gửi xe tại bãi này");
        }
        String currentStatus = (String) rows.getFirst().get("status");
        String plate = (String) rows.getFirst().get("plate_normalized");
        if ("COMPLETED".equals(currentStatus) || "CANCELLED".equals(currentStatus)) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Phiên gửi xe đã kết thúc, không thể thu phí lại");
        }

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
                "Bước 1 thu phí tại cổng cho xe " + plate + " (chưa giải phóng chỗ cho tới khi qua barrier)"
        );

        return listLotSessions(lotId).stream()
                .filter(s -> s.id().equals(sessionId))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public PartnerSessionDto confirmSessionExit(UUID lotId, UUID sessionId) {
        SmartParkPrincipal principal = tenantAuthorizationService.requirePartnerLotAccess(
                lotId, RoleName.OWNER, RoleName.MANAGER, RoleName.GUARD
        );
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT status, plate_normalized, total_fee FROM parking_sessions WHERE id = ? AND lot_id = ?",
                sessionId, lotId
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy phiên gửi xe tại bãi này");
        }
        String currentStatus = (String) rows.getFirst().get("status");
        String plate = (String) rows.getFirst().get("plate_normalized");
        long totalFee = ((Number) rows.getFirst().get("total_fee")).longValue();

        if ("COMPLETED".equals(currentStatus)) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Xe " + plate + " đã xác nhận xuất bãi trước đó");
        }
        if (!"PAID".equals(currentStatus) && totalFee > 0) {
            throw new ApiException(ErrorCode.PAYMENT_REQUIRED, "Phiên gửi xe chưa hoàn tất bước 1 thanh toán, không thể xác nhận xe ra");
        }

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
                "Bước 2 xác nhận xe " + plate + " đã rời khỏi bãi và giải phóng sức chứa"
        );

        return listLotSessions(lotId).stream()
                .filter(s -> s.id().equals(sessionId))
                .findFirst()
                .orElseThrow();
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
