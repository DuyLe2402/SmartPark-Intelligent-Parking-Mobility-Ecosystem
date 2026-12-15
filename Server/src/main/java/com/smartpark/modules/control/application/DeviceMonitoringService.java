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
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Domain service for Gate Device Monitoring & Incident Tracking (SRS S12, S42-S44, NFR <= 3s).
 *
 * Truthfulness guarantees:
 * 1. NEVER fabricates latency numbers when no real hardware telemetry exists (returns null latencyMs + explicit telemetryMode).
 * 2. PING and RESTART record pending commands only — they NEVER mark a device ACTIVE or close open incidents without heartbeat confirmation.
 * 3. Device recovery & incident closure require explicit heartbeat verification (healthy=true && latencyMs <= 3000).
 * 4. Duplicate OPEN incidents for the same device are prevented both in service logic and via DB unique partial index.
 */
@Service
public class DeviceMonitoringService {

    private static final int LATENCY_SLA_THRESHOLD_MS = 3000;
    private static final Set<String> VALID_ACTIONS = Set.of("PING", "RESTART", "SET_DEGRADED", "SET_MAINTENANCE", "SET_OFFLINE");
    private static final Set<String> VALID_TELEMETRY_MODES = Set.of("LIVE_HEARTBEAT", "SANDBOX_SIMULATED");

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final AuditService auditService;
    private final Clock clock;

    public DeviceMonitoringService(JdbcTemplate jdbcTemplate,
                                   TenantAuthorizationService tenantAuthorizationService,
                                   AuditService auditService,
                                   Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.auditService = auditService;
        this.clock = clock;
    }

    public record MonitoringDeviceDto(
            UUID id,
            String name,
            UUID lotId,
            String lotName,
            String gateCode,
            String connectionType,
            String status,
            Integer latencyMs,
            String telemetryMode,
            String pendingCommand,
            Instant lastHeartbeatAt,
            Instant lastSeenAt
    ) {}

    public record MonitoringOverviewDto(
            int totalDevices,
            int onlineDevices,
            int warningDevices,
            Double avgLatencySec,
            long openIncidents,
            boolean hasLiveHardwareTelemetry,
            List<MonitoringDeviceDto> devices
    ) {}

    public record DeviceActionRequest(String action, String reason) {}

    public record DeviceHeartbeatRequest(int latencyMs, boolean healthy, String telemetryMode, String note) {}

    @Transactional(readOnly = true)
    public MonitoringOverviewDto getMonitoringOverview() {
        tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_ACCOUNTANT, RoleName.SYS_SUPPORT);
        List<MonitoringDeviceDto> devices = jdbcTemplate.query(
                """
                SELECT d.id, d.name, d.lot_id, l.name AS lot_name,
                       COALESCE(g.code, 'Cổng chính') AS gate_code,
                       d.connection_type, d.status, d.last_latency_ms, d.telemetry_mode,
                       d.pending_command, d.last_heartbeat_at, d.last_seen_at
                FROM devices d
                JOIN lots l ON l.id = d.lot_id
                LEFT JOIN gates g ON g.id = d.gate_id
                ORDER BY CASE d.status WHEN 'DEGRADED' THEN 1 WHEN 'OFFLINE' THEN 2 WHEN 'MAINTENANCE' THEN 3 ELSE 4 END, d.name ASC
                """,
                (rs, rowNum) -> {
                    Integer latency = rs.getObject("last_latency_ms") != null ? rs.getInt("last_latency_ms") : null;
                    Timestamp hbTs = rs.getTimestamp("last_heartbeat_at");
                    Timestamp seenTs = rs.getTimestamp("last_seen_at");
                    return new MonitoringDeviceDto(
                            (UUID) rs.getObject("id"),
                            rs.getString("name"),
                            (UUID) rs.getObject("lot_id"),
                            rs.getString("lot_name"),
                            rs.getString("gate_code"),
                            rs.getString("connection_type"),
                            rs.getString("status"),
                            latency,
                            rs.getString("telemetry_mode"),
                            rs.getString("pending_command"),
                            hbTs != null ? hbTs.toInstant() : null,
                            seenTs != null ? seenTs.toInstant() : null
                    );
                }
        );

        int total = devices.size();
        int online = (int) devices.stream().filter(d -> "ACTIVE".equals(d.status())).count();
        int warnings = total - online;
        List<Integer> measuredLatencies = devices.stream()
                .map(MonitoringDeviceDto::latencyMs)
                .filter(l -> l != null && l > 0)
                .toList();
        Double avgLatencySec = measuredLatencies.isEmpty()
                ? null
                : Math.round((measuredLatencies.stream().mapToInt(Integer::intValue).average().orElse(0.0) / 1000.0) * 100.0) / 100.0;
        boolean hasLiveHardware = devices.stream().anyMatch(d -> "LIVE_HEARTBEAT".equals(d.telemetryMode()));
        Long openIncidents = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM operation_incidents WHERE status = 'OPEN'", Long.class);

        return new MonitoringOverviewDto(total, online, warnings, avgLatencySec, openIncidents == null ? 0L : openIncidents, hasLiveHardware, devices);
    }

    @Transactional
    public MonitoringDeviceDto performDeviceAction(UUID deviceId, DeviceActionRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_SUPPORT);
        if (request == null || request.action() == null || request.action().isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng chọn lệnh điều khiển thiết bị hợp lệ");
        }
        String action = ControlCredentialSupport.requireValidEnum(request.action(), VALID_ACTIONS, "Lệnh điều khiển thiết bị");

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, lot_id, name, status FROM devices WHERE id = ? FOR UPDATE",
                deviceId
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy thiết bị cổng");
        }
        UUID lotId = (UUID) rows.getFirst().get("lot_id");
        String deviceName = (String) rows.getFirst().get("name");
        String prevStatus = (String) rows.getFirst().get("status");
        Instant now = clock.instant();

        String reason = (request.reason() != null && !request.reason().isBlank())
                ? request.reason().trim()
                : "Gửi yêu cầu " + action + " cho thiết bị " + deviceName;

        if ("PING".equals(action) || "RESTART".equals(action)) {
            // Only queue pending command — NEVER fabricate ACTIVE or close open incidents without heartbeat proof
            jdbcTemplate.update(
                    "UPDATE devices SET pending_command = ?, pending_command_at = ? WHERE id = ?",
                    action + "_REQUESTED", Timestamp.from(now), deviceId
            );
            auditService.record(
                    principal.userId(),
                    lotId,
                    "DEVICE_" + action + "_REQUESTED",
                    "DEVICE",
                    deviceId,
                    Map.of("status", prevStatus),
                    Map.of("status", prevStatus, "pendingCommand", action + "_REQUESTED"),
                    reason
            );
            return findDeviceById(deviceId);
        }

        String nextStatus = switch (action) {
            case "SET_DEGRADED" -> "DEGRADED";
            case "SET_MAINTENANCE" -> "MAINTENANCE";
            case "SET_OFFLINE" -> "OFFLINE";
            default -> throw new ApiException(ErrorCode.VALIDATION_ERROR, "Trạng thái thiết bị không hợp lệ");
        };

        jdbcTemplate.update("UPDATE devices SET status = ? WHERE id = ?", nextStatus, deviceId);
        ensureSingleOpenIncident(lotId, deviceId, "OFFLINE".equals(nextStatus) ? "CRITICAL" : "HIGH", principal.userId());

        auditService.record(
                principal.userId(),
                lotId,
                "DEVICE_" + action,
                "DEVICE",
                deviceId,
                Map.of("status", prevStatus),
                Map.of("status", nextStatus),
                reason
        );
        return findDeviceById(deviceId);
    }

    @Transactional
    public MonitoringDeviceDto recordDeviceHeartbeat(UUID deviceId, DeviceHeartbeatRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_SUPPORT);
        if (request == null || request.latencyMs() < 0 || request.latencyMs() > 60_000) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Độ trễ heartbeat phải nằm trong khoảng 0 đến 60.000 ms");
        }
        String telemetryMode = ControlCredentialSupport.normalizeOptionalEnum(
                request.telemetryMode(),
                VALID_TELEMETRY_MODES,
                "LIVE_HEARTBEAT",
                "Chế độ telemetry"
        );

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, lot_id, name, status FROM devices WHERE id = ? FOR UPDATE",
                deviceId
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy thiết bị cổng");
        }
        UUID lotId = (UUID) rows.getFirst().get("lot_id");
        String prevStatus = (String) rows.getFirst().get("status");
        Instant now = clock.instant();

        boolean recovered = request.healthy() && request.latencyMs() <= LATENCY_SLA_THRESHOLD_MS;
        String nextStatus = recovered ? "ACTIVE" : "DEGRADED";

        jdbcTemplate.update(
                """
                UPDATE devices
                SET status = ?, last_latency_ms = ?, last_heartbeat_at = ?, last_seen_at = ?,
                    telemetry_mode = ?, pending_command = NULL, pending_command_at = NULL
                WHERE id = ?
                """,
                nextStatus, request.latencyMs(), Timestamp.from(now), Timestamp.from(now), telemetryMode, deviceId
        );

        if (recovered) {
            jdbcTemplate.update(
                    "UPDATE operation_incidents SET status = 'CLOSED', closed_at = ? WHERE device_id = ? AND status = 'OPEN'",
                    Timestamp.from(now), deviceId
            );
        } else {
            ensureSingleOpenIncident(lotId, deviceId, "HIGH", principal.userId());
        }

        auditService.record(
                principal.userId(),
                lotId,
                "DEVICE_HEARTBEAT_RECORDED",
                "DEVICE",
                deviceId,
                Map.of("status", prevStatus),
                Map.of("status", nextStatus, "latencyMs", request.latencyMs(), "healthy", request.healthy(), "telemetryMode", telemetryMode),
                request.note() != null && !request.note().isBlank() ? request.note().trim() : "Cập nhật kết quả heartbeat thiết bị"
        );
        return findDeviceById(deviceId);
    }

    private void ensureSingleOpenIncident(UUID lotId, UUID deviceId, String severity, UUID ownerId) {
        Integer openCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM operation_incidents WHERE device_id = ? AND status = 'OPEN'",
                Integer.class,
                deviceId
        );
        if (openCount != null && openCount > 0) {
            return;
        }
        try {
            jdbcTemplate.update(
                    "INSERT INTO operation_incidents (lot_id, device_id, severity, status, owner_id) VALUES (?, ?, ?, 'OPEN', ?)",
                    lotId, deviceId, severity, ownerId
            );
        } catch (DataIntegrityViolationException ignored) {
            // Protected by uq_operation_incidents_open_device under concurrency
        }
    }

    private MonitoringDeviceDto findDeviceById(UUID deviceId) {
        return getMonitoringOverview().devices().stream()
                .filter(d -> d.id().equals(deviceId))
                .findFirst()
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy thiết bị cổng"));
    }
}
