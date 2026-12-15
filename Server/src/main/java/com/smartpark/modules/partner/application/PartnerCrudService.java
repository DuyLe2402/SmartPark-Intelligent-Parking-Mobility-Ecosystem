package com.smartpark.modules.partner.application;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Live Partner CRUD service for Residents (A44-A49), Services/Pass Plans (A09/A28-A32), and Staff (A03/A33-A35).
 */
@Service
public class PartnerCrudService {

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final AuditService auditService;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public PartnerCrudService(JdbcTemplate jdbcTemplate,
                              TenantAuthorizationService tenantAuthorizationService,
                              AuditService auditService,
                              PasswordEncoder passwordEncoder,
                              Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.auditService = auditService;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    public record ResidentRoomDto(
            UUID billingItemId,
            UUID unitId,
            String roomCode,
            String residentName,
            String plate,
            String vehicleType,
            long monthlyFee,
            boolean paid,
            String status
    ) {
    }

    public record CreateResidentRequest(
            String roomCode,
            String residentName,
            String plate,
            String vehicleType,
            long monthlyFee
    ) {
    }

    public record ServicePlanDto(
            UUID id,
            String name,
            String vehicleType,
            long price,
            int validDays,
            boolean active
    ) {
    }

    public record CreateServicePlanRequest(
            String name,
            String vehicleType,
            long price,
            Integer validDays
    ) {
    }

    public record UpdateServicePlanRequest(
            Long price,
            Boolean active
    ) {
    }

    public record StaffMemberDto(
            UUID roleGrantId,
            UUID userId,
            String smartId,
            String fullName,
            String email,
            String phone,
            String role,
            String status
    ) {
    }

    public record CreateStaffRequest(
            String fullName,
            String email,
            String phone,
            String role
    ) {
    }

    public record UpdateStaffStatusRequest(String status) {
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
                ORDER BY ru.code ASC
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
        String vehicleType = normalizeVehicleType(request.vehicleType());
        long fee = request.monthlyFee() > 0 ? request.monthlyFee() : ("CAR".equals(vehicleType) ? 1200000L : 120000L);

        List<UUID> existingUnits = jdbcTemplate.queryForList(
                "SELECT id FROM residential_units WHERE lot_id = ? AND code = ?",
                UUID.class, lotId, roomCode
        );
        UUID unitId;
        if (existingUnits.isEmpty()) {
            unitId = UUID.randomUUID();
            jdbcTemplate.update(
                    "INSERT INTO residential_units (id, lot_id, code, vehicle_quota, status) VALUES (?, ?, ?, 2, 'ACTIVE')",
                    unitId, lotId, roomCode
            );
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

        UUID billingId = UUID.randomUUID();
        LocalDate start = LocalDate.of(2026, 12, 1);
        LocalDate end = LocalDate.of(2026, 12, 31);
        jdbcTemplate.update("""
                INSERT INTO resident_billing_items (id, lot_id, monthly_pass_id, period_start, period_end, amount_vnd, status)
                VALUES (?, ?, ?, ?, ?, ?, 'OPEN')
                """, billingId, lotId, passId, Date.valueOf(start), Date.valueOf(end), fee);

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

    @Transactional(readOnly = true)
    public List<ServicePlanDto> listServices(UUID lotId) {
        tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER, RoleName.MANAGER, RoleName.GUARD);
        return jdbcTemplate.query("""
                SELECT id, name, vehicle_type, price, valid_days, active
                FROM pass_plans
                WHERE lot_id = ?
                ORDER BY created_at DESC
                """, (rs, rowNum) -> new ServicePlanDto(
                UUID.fromString(rs.getString("id")),
                rs.getString("name"),
                rs.getString("vehicle_type"),
                rs.getLong("price"),
                rs.getInt("valid_days"),
                rs.getBoolean("active")
        ), lotId);
    }

    @Transactional
    public ServicePlanDto createService(UUID lotId, CreateServicePlanRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER, RoleName.MANAGER);
        if (request == null || request.name() == null || request.name().isBlank() || request.price() < 0) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng nhập tên gói dịch vụ và đơn giá hợp lệ");
        }
        UUID id = UUID.randomUUID();
        String vt = normalizeVehicleType(request.vehicleType());
        int days = request.validDays() != null && request.validDays() > 0 ? request.validDays() : 30;
        jdbcTemplate.update(
                "INSERT INTO pass_plans (id, lot_id, name, vehicle_type, price, valid_days, active) VALUES (?, ?, ?, ?, ?, ?, TRUE)",
                id, lotId, request.name().trim(), vt, request.price(), days
        );
        auditService.record(
                principal.userId(),
                lotId,
                "SERVICE_PLAN_CREATED",
                "PASS_PLAN",
                id,
                null,
                Map.of("name", request.name().trim(), "price", request.price(), "vehicleType", vt),
                "Thêm gói dịch vụ / biểu phí mới: " + request.name().trim()
        );
        return listServices(lotId).stream().filter(s -> s.id().equals(id)).findFirst().orElseThrow();
    }

    @Transactional
    public ServicePlanDto updateService(UUID lotId, UUID planId, UpdateServicePlanRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER, RoleName.MANAGER);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT name, price, active FROM pass_plans WHERE id = ? AND lot_id = ?",
                planId, lotId
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy gói dịch vụ tại bãi này");
        }
        Map<String, Object> cur = rows.getFirst();
        long nextPrice = request != null && request.price() != null ? request.price() : ((Number) cur.get("price")).longValue();
        if (nextPrice < 0) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Đơn giá dịch vụ không được âm");
        }
        boolean nextActive = request != null && request.active() != null ? request.active() : Boolean.TRUE.equals(cur.get("active"));
        jdbcTemplate.update(
                "UPDATE pass_plans SET price = ?, active = ? WHERE id = ? AND lot_id = ?",
                nextPrice, nextActive, planId, lotId
        );
        auditService.record(
                principal.userId(),
                lotId,
                "SERVICE_PLAN_UPDATED",
                "PASS_PLAN",
                planId,
                Map.of("price", cur.get("price"), "active", cur.get("active")),
                Map.of("price", nextPrice, "active", nextActive),
                "Cập nhật biểu phí / trạng thái gói: " + cur.get("name")
        );
        return listServices(lotId).stream().filter(s -> s.id().equals(planId)).findFirst().orElseThrow();
    }

    @Transactional(readOnly = true)
    public List<StaffMemberDto> listStaff(UUID lotId) {
        tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER, RoleName.MANAGER, RoleName.GUARD);
        return jdbcTemplate.query("""
                SELECT ur.id AS grant_id, u.id AS user_id, u.smart_id, u.full_name, u.email, u.phone, ur.role, ur.status
                FROM user_roles ur
                JOIN users u ON u.id = ur.user_id
                WHERE ur.lot_id = ?
                ORDER BY CASE ur.role WHEN 'OWNER' THEN 0 WHEN 'MANAGER' THEN 1 ELSE 2 END, u.full_name ASC
                """, (rs, rowNum) -> new StaffMemberDto(
                UUID.fromString(rs.getString("grant_id")),
                UUID.fromString(rs.getString("user_id")),
                rs.getString("smart_id"),
                rs.getString("full_name"),
                rs.getString("email"),
                rs.getString("phone"),
                rs.getString("role"),
                rs.getString("status")
        ), lotId);
    }

    @Transactional
    public StaffMemberDto createStaff(UUID lotId, CreateStaffRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER);
        if (request == null || request.fullName() == null || request.fullName().isBlank()
                || request.email() == null || !request.email().contains("@")
                || request.phone() == null || request.phone().isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng nhập đủ họ tên, email và số điện thoại nhân sự");
        }
        String role = request.role() == null ? "GUARD" : request.role().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("MANAGER", "GUARD").contains(role)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vai trò nhân sự thêm mới chỉ chấp nhận MANAGER hoặc GUARD");
        }
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String phone = request.phone().trim();
        Integer dup = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE LOWER(email) = ? OR phone = ?",
                Integer.class, email, phone
        );
        if (dup != null && dup > 0) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Email hoặc số điện thoại này đã tồn tại trong hệ thống");
        }

        UUID userId = UUID.randomUUID();
        UUID grantId = UUID.randomUUID();
        String smartId = "SP-STF-" + String.valueOf(Math.abs(userId.hashCode())).substring(0, 4);
        String hash = passwordEncoder.encode("SmartPark@2026");

        jdbcTemplate.update("""
                INSERT INTO users (id, email, phone, smart_id, full_name, password_hash, status, phone_verified)
                VALUES (?, ?, ?, ?, ?, ?, 'ACTIVE', TRUE)
                """, userId, email, phone, smartId, request.fullName().trim(), hash);
        jdbcTemplate.update(
                "INSERT INTO user_roles (id, user_id, lot_id, role, status) VALUES (?, ?, ?, ?, 'ACTIVE')",
                grantId, userId, lotId, role
        );
        auditService.record(
                principal.userId(),
                lotId,
                "PARTNER_STAFF_ADDED",
                "USER_ROLE",
                grantId,
                null,
                Map.of("fullName", request.fullName().trim(), "role", role, "email", email),
                "Thêm nhân sự bãi xe: " + request.fullName().trim() + " (" + role + ")"
        );
        return listStaff(lotId).stream().filter(s -> s.roleGrantId().equals(grantId)).findFirst().orElseThrow();
    }

    @Transactional
    public StaffMemberDto updateStaffStatus(UUID lotId, UUID roleGrantId, UpdateStaffStatusRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER);
        String nextStatus = request == null || request.status() == null ? "" : request.status().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("ACTIVE", "SUSPENDED").contains(nextStatus)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Trạng thái nhân sự chỉ chấp nhận ACTIVE hoặc SUSPENDED");
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT role, status FROM user_roles WHERE id = ? AND lot_id = ?",
                roleGrantId, lotId
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy phân quyền nhân sự tại bãi này");
        }
        if ("OWNER".equals(rows.getFirst().get("role")) && "SUSPENDED".equals(nextStatus)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Không thể tự tạm ngưng tài khoản Chủ bãi chính");
        }
        jdbcTemplate.update("UPDATE user_roles SET status = ? WHERE id = ? AND lot_id = ?", nextStatus, roleGrantId, lotId);
        auditService.record(
                principal.userId(),
                lotId,
                "PARTNER_STAFF_STATUS_UPDATED",
                "USER_ROLE",
                roleGrantId,
                Map.of("status", rows.getFirst().get("status")),
                Map.of("status", nextStatus),
                "Cập nhật trạng thái làm việc nhân sự thành " + nextStatus
        );
        return listStaff(lotId).stream().filter(s -> s.roleGrantId().equals(roleGrantId)).findFirst().orElseThrow();
    }

    private String normalizeVehicleType(String raw) {
        if (raw == null || raw.isBlank()) return "MOTORBIKE";
        String up = raw.trim().toUpperCase(Locale.ROOT);
        if (up.contains("CAR") || up.contains("Ô TÔ")) return "CAR";
        if (up.contains("EBIKE") || up.contains("ĐIỆN")) return "EBIKE";
        return "MOTORBIKE";
    }
}
