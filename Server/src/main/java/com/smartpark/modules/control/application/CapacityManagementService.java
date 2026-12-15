package com.smartpark.modules.control.application;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Domain service for Capacity Management per vehicle type (SRS BR-V3-01, BE-05).
 * Locks lot_capacities rows FOR UPDATE so concurrent adjustments can never reduce capacity below present + held.
 */
@Service
public class CapacityManagementService {

    private static final Set<String> VALID_VEHICLE_TYPES = Set.of("MOTORBIKE", "CAR", "BICYCLE", "EBIKE", "TRUCK");

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final AuditService auditService;

    public CapacityManagementService(JdbcTemplate jdbcTemplate,
                                     TenantAuthorizationService tenantAuthorizationService,
                                     AuditService auditService) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.auditService = auditService;
    }

    public record VehicleCapacityItem(
            String vehicleType,
            int capacity,
            int reservationQuota,
            int present,
            int held,
            int available,
            long version
    ) {}

    public record VehicleCapacityAdjustment(
            String vehicleType,
            int newCapacity,
            Integer newReservationQuota
    ) {}

    public record AdjustCapacityRequest(
            String vehicleType,
            Integer newCapacity,
            Integer newReservationQuota,
            List<VehicleCapacityAdjustment> adjustments,
            Integer newTotalCapacity,
            String reason
    ) {}

    public record AdjustCapacityResponse(
            UUID lotId,
            int oldTotalCapacity,
            int newTotalCapacity,
            List<VehicleCapacityItem> capacities
    ) {}

    @Transactional(readOnly = true)
    public List<VehicleCapacityItem> getLotCapacities(UUID lotId) {
        tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_SUPPORT, RoleName.SYS_ACCOUNTANT);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT vehicle_type, capacity, reservation_quota, version FROM lot_capacities WHERE lot_id = ? ORDER BY vehicle_type ASC",
                lotId
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy cấu hình sức chứa của bãi xe");
        }
        return buildItems(lotId, rows);
    }

    @Transactional
    public AdjustCapacityResponse adjustLotCapacity(UUID lotId, AdjustCapacityRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN);
        if (request == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Thiếu thông tin điều chỉnh sức chứa");
        }
        String reason = request.reason() == null ? "" : request.reason().trim();
        if (reason.length() < 5) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng nhập lý do điều chỉnh sức chứa (tối thiểu 5 ký tự)");
        }

        // Lock all lot_capacities rows for this lot in deterministic order to prevent concurrent over-reduction
        List<Map<String, Object>> lockedRows = jdbcTemplate.queryForList(
                "SELECT id, vehicle_type, capacity, reservation_quota, version FROM lot_capacities WHERE lot_id = ? ORDER BY vehicle_type ASC FOR UPDATE",
                lotId
        );
        if (lockedRows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy cấu hình sức chứa của bãi xe");
        }

        Map<String, Map<String, Object>> byType = new LinkedHashMap<>();
        int oldTotal = 0;
        for (Map<String, Object> row : lockedRows) {
            String vt = (String) row.get("vehicle_type");
            byType.put(vt, row);
            oldTotal += ((Number) row.get("capacity")).intValue();
        }

        List<VehicleCapacityAdjustment> planned = resolveAdjustments(request, byType, oldTotal);
        if (planned.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng chỉ định ít nhất một loại phương tiện cần điều chỉnh sức chứa");
        }

        Map<String, Object> beforeAudit = new LinkedHashMap<>();
        Map<String, Object> afterAudit = new LinkedHashMap<>();

        for (VehicleCapacityAdjustment adj : planned) {
            String vt = ControlCredentialSupport.requireValidEnum(adj.vehicleType(), VALID_VEHICLE_TYPES, "Loại phương tiện");
            if (adj.newCapacity() < 0) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Sức chứa mới của " + vt + " không được âm");
            }
            Map<String, Object> existing = byType.get(vt);
            if (existing == null) {
                throw new ApiException(ErrorCode.NOT_FOUND, "Bãi xe chưa có cấu hình sức chứa cho loại phương tiện " + vt);
            }
            int occupied = countPresentForType(lotId, vt) + countActiveHoldsForType(lotId, vt);
            if (adj.newCapacity() < occupied) {
                throw new ApiException(
                        ErrorCode.CAPACITY_FULL,
                        "Sức chứa mới cho " + vt + " (" + adj.newCapacity() + ") không được nhỏ hơn số xe đang gửi & giữ chỗ (" + occupied + ")"
                );
            }
            int oldCap = ((Number) existing.get("capacity")).intValue();
            int oldQuota = ((Number) existing.get("reservation_quota")).intValue();
            int nextQuota = adj.newReservationQuota() != null ? adj.newReservationQuota() : Math.min(oldQuota, adj.newCapacity());
            if (nextQuota < 0 || nextQuota > adj.newCapacity()) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Hạn mức đặt chỗ của " + vt + " phải nằm trong khoảng 0.." + adj.newCapacity());
            }

            UUID capId = (UUID) existing.get("id");
            jdbcTemplate.update(
                    "UPDATE lot_capacities SET capacity = ?, reservation_quota = ?, version = version + 1 WHERE id = ?",
                    adj.newCapacity(),
                    nextQuota,
                    capId
            );
            jdbcTemplate.update(
                    "INSERT INTO capacity_adjustments (lot_id, vehicle_type, old_capacity, new_capacity, reason, actor_id) VALUES (?, ?, ?, ?, ?, ?)",
                    lotId, vt, oldCap, adj.newCapacity(), reason, principal.userId()
            );
            beforeAudit.put(vt, Map.of("capacity", oldCap, "reservationQuota", oldQuota));
            afterAudit.put(vt, Map.of("capacity", adj.newCapacity(), "reservationQuota", nextQuota));
        }

        List<Map<String, Object>> refreshed = jdbcTemplate.queryForList(
                "SELECT vehicle_type, capacity, reservation_quota, version FROM lot_capacities WHERE lot_id = ? ORDER BY vehicle_type ASC",
                lotId
        );
        List<VehicleCapacityItem> items = buildItems(lotId, refreshed);
        int newTotal = items.stream().mapToInt(VehicleCapacityItem::capacity).sum();

        auditService.record(
                principal.userId(),
                lotId,
                "LOT_CAPACITY_ADJUSTED",
                "LOT_CAPACITY",
                lotId,
                beforeAudit,
                afterAudit,
                reason
        );
        return new AdjustCapacityResponse(lotId, oldTotal, newTotal, items);
    }

    private List<VehicleCapacityAdjustment> resolveAdjustments(AdjustCapacityRequest request,
                                                               Map<String, Map<String, Object>> byType,
                                                               int oldTotal) {
        if (request.adjustments() != null && !request.adjustments().isEmpty()) {
            return request.adjustments();
        }
        if (request.vehicleType() != null && !request.vehicleType().isBlank() && request.newCapacity() != null) {
            return List.of(new VehicleCapacityAdjustment(
                    request.vehicleType().trim().toUpperCase(Locale.ROOT),
                    request.newCapacity(),
                    request.newReservationQuota()
            ));
        }
        // Backward compatibility ONLY when lot has a single vehicle type; never silently distort multi-type lots
        if (request.newTotalCapacity() != null) {
            if (byType.size() == 1) {
                String onlyType = byType.keySet().iterator().next();
                return List.of(new VehicleCapacityAdjustment(onlyType, request.newTotalCapacity(), null));
            }
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR,
                    "Bãi xe có nhiều loại phương tiện (" + String.join(", ", byType.keySet())
                            + "). Vui lòng chỉ định rõ vehicleType hoặc danh sách adjustments theo từng loại xe thay vì chỉ gửi tổng sức chứa."
            );
        }
        return List.of();
    }

    private List<VehicleCapacityItem> buildItems(UUID lotId, List<Map<String, Object>> rows) {
        List<VehicleCapacityItem> items = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            String vt = (String) r.get("vehicle_type");
            int cap = ((Number) r.get("capacity")).intValue();
            int quota = ((Number) r.get("reservation_quota")).intValue();
            long version = ((Number) r.get("version")).longValue();
            int present = countPresentForType(lotId, vt);
            int held = countActiveHoldsForType(lotId, vt);
            items.add(new VehicleCapacityItem(vt, cap, quota, present, held, Math.max(0, cap - present - held), version));
        }
        return items;
    }

    private int countPresentForType(UUID lotId, String vehicleType) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM parking_sessions WHERE lot_id = ? AND vehicle_type = ? AND status IN ('ACTIVE', 'AWAITING_PAYMENT', 'PAID', 'EXCEPTION')",
                Integer.class,
                lotId,
                vehicleType
        );
        return count == null ? 0 : count;
    }

    private int countActiveHoldsForType(UUID lotId, String vehicleType) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM capacity_holds WHERE lot_id = ? AND vehicle_type = ? AND status = 'HELD' AND expires_at > now()",
                Integer.class,
                lotId,
                vehicleType
        );
        return count == null ? 0 : count;
    }
}
