package com.smartpark.modules.control.application;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Domain service for Partner Onboarding & Lot Provisioning (SRS S03, S18-S20, BE-03, BE-05).
 * Enforces strong random initial credentials, strict owner account validation, and duplicate guards.
 */
@Service
public class PartnerManagementService {

    private static final List<String> ALL_CAPABILITIES = List.of(
            "MANUAL_ENTRY", "QR_SCAN", "PHOTO_CAPTURE", "RESIDENT_MANAGEMENT",
            "MONTHLY_PASS", "GUEST_PARKING", "CASH_PAYMENT", "WALLET_PAYMENT",
            "RESERVATION", "SHIFT_MANAGEMENT", "MULTI_GATE", "ALPR", "AUTO_BARRIER"
    );

    private static final Set<String> PLATFORM_ROLES = Set.of("SYS_ADMIN", "SYS_ACCOUNTANT", "SYS_SUPPORT");

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final AuditService auditService;
    private final PasswordEncoder passwordEncoder;

    public PartnerManagementService(JdbcTemplate jdbcTemplate,
                                    TenantAuthorizationService tenantAuthorizationService,
                                    AuditService auditService,
                                    PasswordEncoder passwordEncoder) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.auditService = auditService;
        this.passwordEncoder = passwordEncoder;
    }

    public record CreatePartnerLotRequest(
            String lotName,
            String address,
            String ownerFullName,
            String ownerEmail,
            String ownerPhone,
            String lotType,
            String operatingMode,
            String environment,
            int motorbikeCapacity,
            int carCapacity
    ) {}

    public record CreatePartnerLotResponse(
            UUID lotId,
            String lotName,
            UUID ownerUserId,
            String ownerName,
            String status,
            boolean newOwnerAccountCreated,
            boolean mustChangePassword
    ) {}

    @Transactional
    public CreatePartnerLotResponse createPartnerLot(CreatePartnerLotRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN);
        if (request == null || request.lotName() == null || request.lotName().trim().length() < 3) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Tên bãi xe phải có ít nhất 3 ký tự");
        }
        String lotName = request.lotName().trim();
        String email = ControlCredentialSupport.requireValidEmail(request.ownerEmail(), "Email chủ bãi");
        String phone = ControlCredentialSupport.requireValidPhone(request.ownerPhone(), "số điện thoại chủ bãi");

        if (request.motorbikeCapacity() < 0 || request.carCapacity() < 0 || (request.motorbikeCapacity() + request.carCapacity()) < 1) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Tổng sức chứa bãi xe phải lớn hơn hoặc bằng 1 chỗ và không âm");
        }
        String lotType = ControlCredentialSupport.normalizeOptionalEnum(
                request.lotType(),
                Set.of("HOUSEHOLD", "MINI_APARTMENT", "RESIDENTIAL", "OFFICE", "COMMERCIAL", "PUBLIC"),
                "COMMERCIAL",
                "Loại hình bãi xe"
        );
        String opMode = ControlCredentialSupport.normalizeOptionalEnum(
                request.operatingMode(),
                Set.of("MANUAL", "SEMI_AUTOMATED", "AUTOMATED"),
                "MANUAL",
                "Chế độ vận hành"
        );
        String env = ControlCredentialSupport.normalizeOptionalEnum(
                request.environment(),
                Set.of("INDOOR", "OUTDOOR"),
                "OUTDOOR",
                "Môi trường bãi"
        );
        String address = (request.address() == null || request.address().isBlank())
                ? "Chưa cập nhật địa chỉ"
                : request.address().trim();
        String ownerName = (request.ownerFullName() == null || request.ownerFullName().isBlank())
                ? "Chủ bãi " + lotName
                : request.ownerFullName().trim();

        // Advisory transaction lock on owner email to serialize concurrent onboarding for the same email
        jdbcTemplate.queryForObject("SELECT pg_advisory_xact_lock(hashtext(?))", Object.class, "PARTNER_ONBOARD:" + email);

        List<Map<String, Object>> existingUsers = jdbcTemplate.queryForList(
                "SELECT id, full_name, status, phone FROM users WHERE LOWER(email) = ?",
                email
        );

        UUID ownerId;
        boolean createdNewAccount = false;
        if (existingUsers.isEmpty()) {
            Integer phoneDup = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users WHERE phone = ?", Integer.class, phone);
            if (phoneDup != null && phoneDup > 0) {
                throw new ApiException(ErrorCode.VERSION_CONFLICT, "Số điện thoại chủ bãi đã được sử dụng bởi tài khoản khác");
            }
            ownerId = UUID.randomUUID();
            String smartId = ControlCredentialSupport.generateSmartId("SP-OWN-");
            String randomTempPassword = ControlCredentialSupport.generateTemporaryPassword();
            try {
                jdbcTemplate.update(
                        """
                        INSERT INTO users (id, email, phone, smart_id, full_name, password_hash, status, phone_verified, two_fa_enabled, must_change_password)
                        VALUES (?, ?, ?, ?, ?, ?, 'ACTIVE', FALSE, FALSE, TRUE)
                        """,
                        ownerId, email, phone, smartId, ownerName, passwordEncoder.encode(randomTempPassword)
                );
                createdNewAccount = true;
            } catch (DataIntegrityViolationException ex) {
                throw new ApiException(ErrorCode.VERSION_CONFLICT, "Email hoặc số điện thoại chủ bãi đã tồn tại (xung đột đồng thời)");
            }
        } else {
            Map<String, Object> existing = existingUsers.getFirst();
            ownerId = (UUID) existing.get("id");
            String status = (String) existing.get("status");
            if (!"ACTIVE".equals(status)) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Tài khoản chủ bãi hiện hữu đang ở trạng thái " + status + ", không thể gán bãi mới");
            }
            List<String> existingRoles = jdbcTemplate.queryForList(
                    "SELECT role FROM user_roles WHERE user_id = ? AND status = 'ACTIVE'",
                    String.class,
                    ownerId
            );
            boolean isPlatformStaff = existingRoles.stream().anyMatch(PLATFORM_ROLES::contains);
            if (isPlatformStaff) {
                throw new ApiException(ErrorCode.FORBIDDEN, "Không thể gán quyền Chủ bãi cho tài khoản nhân sự quản trị nền tảng Control");
            }
            ownerName = (String) existing.get("full_name");
        }

        Integer dupLot = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM lots l
                JOIN user_roles ur ON ur.lot_id = l.id AND ur.role = 'OWNER' AND ur.status = 'ACTIVE'
                WHERE ur.user_id = ? AND LOWER(l.name) = LOWER(?)
                """,
                Integer.class,
                ownerId,
                lotName
        );
        if (dupLot != null && dupLot > 0) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Chủ bãi này đã có bãi xe trùng tên \"" + lotName + "\"");
        }

        UUID lotId = UUID.randomUUID();
        try {
            jdbcTemplate.update(
                    """
                    INSERT INTO lots (id, name, address, latitude, longitude, lot_type, environment, operating_mode, ui_preset, status, config_version)
                    VALUES (?, ?, ?, 21.028500, 105.854200, ?, ?, ?, 'STANDARD', 'ACTIVE', 1)
                    """,
                    lotId, lotName, address, lotType, env, opMode
            );
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Bãi xe trùng tên và địa chỉ này đang được tạo đồng thời");
        }

        jdbcTemplate.update(
                "INSERT INTO user_roles (user_id, role, lot_id, status) VALUES (?, 'OWNER', ?, 'ACTIVE')",
                ownerId, lotId
        );
        if (request.motorbikeCapacity() > 0) {
            int motoCap = request.motorbikeCapacity();
            jdbcTemplate.update(
                    "INSERT INTO lot_capacities (lot_id, vehicle_type, capacity, reservation_quota, version) VALUES (?, 'MOTORBIKE', ?, ?, 1)",
                    lotId, motoCap, Math.min(motoCap, Math.max(0, motoCap / 5))
            );
        }
        if (request.carCapacity() > 0) {
            int carCap = request.carCapacity();
            jdbcTemplate.update(
                    "INSERT INTO lot_capacities (lot_id, vehicle_type, capacity, reservation_quota, version) VALUES (?, 'CAR', ?, ?, 1)",
                    lotId, carCap, Math.min(carCap, Math.max(0, carCap / 5))
            );
        }
        jdbcTemplate.update(
                "INSERT INTO gates (lot_id, code, direction, status) VALUES (?, 'GATE-IN-01', 'ENTRY', 'ACTIVE'), (?, 'GATE-OUT-01', 'EXIT', 'ACTIVE')",
                lotId, lotId
        );
        for (String cap : ALL_CAPABILITIES) {
            boolean enabled = (!cap.equals("ALPR") && !cap.equals("AUTO_BARRIER")) || opMode.equals("AUTOMATED");
            jdbcTemplate.update(
                    "INSERT INTO lot_capabilities (lot_id, capability, enabled) VALUES (?, ?, ?)",
                    lotId, cap, enabled
            );
        }

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("lotName", lotName);
        after.put("lotType", lotType);
        after.put("operatingMode", opMode);
        after.put("motorbikeCapacity", request.motorbikeCapacity());
        after.put("carCapacity", request.carCapacity());
        after.put("ownerUserId", ownerId.toString());
        after.put("newOwnerAccountCreated", createdNewAccount);
        auditService.record(
                principal.userId(),
                lotId,
                "PARTNER_LOT_CREATED",
                "LOT",
                lotId,
                null,
                after,
                "Khởi tạo đối tác & bãi xe mới từ SmartPark Control"
        );

        return new CreatePartnerLotResponse(lotId, lotName, ownerId, ownerName, "ACTIVE", createdNewAccount, createdNewAccount);
    }
}
