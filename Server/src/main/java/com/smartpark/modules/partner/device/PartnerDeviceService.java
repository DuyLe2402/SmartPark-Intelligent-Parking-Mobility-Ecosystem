package com.smartpark.modules.partner.device;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import com.smartpark.modules.control.shared.ControlCredentialSupport;
import com.smartpark.modules.partner.device.dto.request.PartnerDeviceActionRequest;
import com.smartpark.modules.partner.device.dto.response.PartnerDeviceDto;
import com.smartpark.modules.partner.device.dto.response.PartnerDevicesOverviewDto;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Live Partner Lot Device Monitoring Service (SRS A36-A40).
 * Strictly tenant-scoped to lotId, never fabricates hardware latency,
 * and queues PING/RESTART without falsely marking devices ACTIVE.
 */
@Service
public class PartnerDeviceService {

    private static final Set<String> ALLOWED_ACTIONS = Set.of("PING", "RESTART", "SET_DEGRADED", "SET_MAINTENANCE");

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final AuditService auditService;
    private final Clock clock;

    public PartnerDeviceService(JdbcTemplate jdbcTemplate,
                                TenantAuthorizationService tenantAuthorizationService,
                                AuditService auditService,
                                Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PartnerDevicesOverviewDto listLotDevices(UUID lotId) {
        tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER, RoleName.MANAGER, RoleName.GUARD);
        List<PartnerDeviceDto> devices = jdbcTemplate.query("""
                SELECT d.id, d.name, COALESCE(g.code, 'Cổng chính') AS gate_code,
                       d.connection_type, d.status, d.last_latency_ms, d.telemetry_mode,
                       d.pending_command, d.last_heartbeat_at, d.last_seen_at
                FROM devices d
                LEFT JOIN gates g ON g.id = d.gate_id
                WHERE d.lot_id = ?
                ORDER BY CASE d.status WHEN 'DEGRADED' THEN 1 WHEN 'OFFLINE' THEN 2 WHEN 'MAINTENANCE' THEN 3 ELSE 4 END, d.name ASC
                """, (rs, rowNum) -> {
            Integer latency = rs.getObject("last_latency_ms") != null ? rs.getInt("last_latency_ms") : null;
            Timestamp hbTs = rs.getTimestamp("last_heartbeat_at");
            Timestamp seenTs = rs.getTimestamp("last_seen_at");
            return new PartnerDeviceDto(
                    (UUID) rs.getObject("id"),
                    rs.getString("name"),
                    rs.getString("gate_code"),
                    rs.getString("connection_type"),
                    rs.getString("status"),
                    latency,
                    rs.getString("telemetry_mode"),
                    rs.getString("pending_command"),
                    hbTs != null ? hbTs.toInstant() : null,
                    seenTs != null ? seenTs.toInstant() : null
            );
        }, lotId);

        int total = devices.size();
        int online = (int) devices.stream().filter(d -> "ACTIVE".equals(d.status())).count();
        int warnings = total - online;
        boolean hasLiveHardware = devices.stream().anyMatch(d -> "LIVE_HEARTBEAT".equals(d.telemetryMode()));
        Long openIncidents = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM operation_incidents WHERE lot_id = ? AND status = 'OPEN'",
                Long.class, lotId
        );

        return new PartnerDevicesOverviewDto(
                lotId, total, online, warnings, openIncidents == null ? 0L : openIncidents, hasLiveHardware, devices
        );
    }

    @Transactional
    public PartnerDeviceDto performDeviceAction(UUID lotId, UUID deviceId, PartnerDeviceActionRequest request) {
        if (request == null || request.action() == null || request.action().isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng chọn lệnh thiết bị hợp lệ");
        }
        String action = ControlCredentialSupport.requireValidEnum(request.action(), ALLOWED_ACTIONS, "Lệnh thiết bị cổng");

        SmartParkPrincipal principal = "PING".equals(action)
                ? tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER, RoleName.MANAGER, RoleName.GUARD)
                : tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER, RoleName.MANAGER);

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, name, status FROM devices WHERE id = ? AND lot_id = ? FOR UPDATE",
                deviceId, lotId
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy thiết bị cổng thuộc bãi xe này");
        }
        String name = (String) rows.getFirst().get("name");
        String prevStatus = (String) rows.getFirst().get("status");
        Instant now = clock.instant();
        String reason = (request.reason() != null && !request.reason().isBlank())
                ? request.reason().trim()
                : "Đối tác gửi yêu cầu " + action + " cho thiết bị " + name;

        if ("PING".equals(action) || "RESTART".equals(action)) {
            jdbcTemplate.update(
                    "UPDATE devices SET pending_command = ?, pending_command_at = ? WHERE id = ? AND lot_id = ?",
                    action + "_REQUESTED", Timestamp.from(now), deviceId, lotId
            );
            auditService.record(
                    principal.userId(),
                    lotId,
                    "PARTNER_DEVICE_" + action + "_REQUESTED",
                    "DEVICE",
                    deviceId,
                    Map.of("status", prevStatus),
                    Map.of("status", prevStatus, "pendingCommand", action + "_REQUESTED"),
                    reason
            );
        } else {
            String nextStatus = "SET_DEGRADED".equals(action) ? "DEGRADED" : "MAINTENANCE";
            jdbcTemplate.update("UPDATE devices SET status = ? WHERE id = ? AND lot_id = ?", nextStatus, deviceId, lotId);
            ensureSingleOpenIncident(lotId, deviceId, principal.userId());
            auditService.record(
                    principal.userId(),
                    lotId,
                    "PARTNER_DEVICE_" + action,
                    "DEVICE",
                    deviceId,
                    Map.of("status", prevStatus),
                    Map.of("status", nextStatus),
                    reason
            );
        }

        return listLotDevices(lotId).devices().stream()
                .filter(d -> d.id().equals(deviceId))
                .findFirst()
                .orElseThrow();
    }

    private void ensureSingleOpenIncident(UUID lotId, UUID deviceId, UUID ownerId) {
        Integer openCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM operation_incidents WHERE device_id = ? AND status = 'OPEN'",
                Integer.class, deviceId
        );
        if (openCount != null && openCount > 0) return;
        try {
            jdbcTemplate.update(
                    "INSERT INTO operation_incidents (lot_id, device_id, severity, status, owner_id) VALUES (?, ?, 'HIGH', 'OPEN', ?)",
                    lotId, deviceId, ownerId
            );
        } catch (DataIntegrityViolationException ignored) {
            // Protected by uq_operation_incidents_open_device
        }
    }
}
