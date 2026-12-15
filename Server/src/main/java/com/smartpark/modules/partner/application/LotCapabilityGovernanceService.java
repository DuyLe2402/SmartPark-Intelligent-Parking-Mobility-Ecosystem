package com.smartpark.modules.partner.application;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import com.smartpark.modules.partner.api.PartnerWorkspaceDtos;
import com.smartpark.modules.partner.domain.LotCapabilityEntity;
import com.smartpark.modules.partner.domain.LotEntity;
import com.smartpark.modules.partner.infrastructure.LotCapabilityRepository;
import com.smartpark.modules.partner.infrastructure.LotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Lot model & capability governance service (SRS V4.2: V31-01, S49, A42, BE-04, BR31-09).
 *
 * Enforces:
 * - Strict portal + role RBAC and tenant lot_id isolation
 * - Optimistic concurrency via If-Match / ETag backed by atomic config_version update
 * - Canonical allowlists matching PostgreSQL CHECK constraints (V001)
 * - Append-only audit logging with mandatory reason and before/after snapshots
 * - Non-destructive toggles: disabling a capability never deletes existing sessions/obligations
 */
@Service
public class LotCapabilityGovernanceService {

    public static final List<String> CANONICAL_CAPABILITIES = List.of(
            "MANUAL_ENTRY",
            "QR_SCAN",
            "PHOTO_CAPTURE",
            "RESIDENT_MANAGEMENT",
            "MONTHLY_PASS",
            "GUEST_PARKING",
            "CASH_PAYMENT",
            "WALLET_PAYMENT",
            "RESERVATION",
            "SHIFT_MANAGEMENT",
            "MULTI_GATE",
            "ALPR",
            "AUTO_BARRIER"
    );

    public static final Set<String> ALLOWED_CAPABILITIES = Set.copyOf(CANONICAL_CAPABILITIES);

    public static final Set<String> ALLOWED_LOT_TYPES = Set.of(
            "HOUSEHOLD",
            "MINI_APARTMENT",
            "RESIDENTIAL",
            "OFFICE",
            "COMMERCIAL",
            "PUBLIC"
    );

    public static final Set<String> ALLOWED_OPERATING_MODES = Set.of(
            "MANUAL",
            "SEMI_AUTOMATED",
            "AUTOMATED"
    );

    public static final Set<String> ALLOWED_UI_PRESETS = Set.of(
            "LITE",
            "STANDARD",
            "ADVANCED"
    );

    private final TenantAuthorizationService tenantAuthorizationService;
    private final LotRepository lotRepository;
    private final LotCapabilityRepository lotCapabilityRepository;
    private final AuditService auditService;
    private final Clock clock;

    public LotCapabilityGovernanceService(TenantAuthorizationService tenantAuthorizationService,
                                          LotRepository lotRepository,
                                          LotCapabilityRepository lotCapabilityRepository,
                                          AuditService auditService,
                                          Clock clock) {
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.lotRepository = lotRepository;
        this.lotCapabilityRepository = lotCapabilityRepository;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PartnerWorkspaceDtos.LotCapabilitiesResponse getPartnerCapabilities(UUID lotId) {
        tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER, RoleName.MANAGER);
        return loadCapabilitiesResponse(lotId);
    }

    @Transactional
    public PartnerWorkspaceDtos.LotCapabilitiesResponse updatePartnerCapabilities(
            UUID lotId,
            String ifMatchHeader,
            PartnerWorkspaceDtos.UpdateLotCapabilitiesRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER);
        return applyCapabilityUpdate(principal, lotId, ifMatchHeader, request, false);
    }

    @Transactional(readOnly = true)
    public PartnerWorkspaceDtos.LotCapabilitiesResponse getPlatformLotCapabilities(UUID lotId) {
        tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_SUPPORT);
        return loadCapabilitiesResponse(lotId);
    }

    @Transactional
    public PartnerWorkspaceDtos.LotCapabilitiesResponse updatePlatformLotCapabilities(
            UUID lotId,
            String ifMatchHeader,
            PartnerWorkspaceDtos.UpdateLotCapabilitiesRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN);
        return applyCapabilityUpdate(principal, lotId, ifMatchHeader, request, true);
    }

    static long parseIfMatchVersion(String ifMatchHeader) {
        if (ifMatchHeader == null || ifMatchHeader.isBlank()) {
            throw new ApiException(
                    ErrorCode.VERSION_CONFLICT,
                    "Thiếu header If-Match xác nhận phiên bản cấu hình bãi xe"
            );
        }
        String normalized = ifMatchHeader.trim();
        if (normalized.startsWith("W/") || normalized.startsWith("w/")) {
            normalized = normalized.substring(2).trim();
        }
        if (normalized.startsWith("\"") && normalized.endsWith("\"") && normalized.length() >= 2) {
            normalized = normalized.substring(1, normalized.length() - 1).trim();
        }
        try {
            long version = Long.parseLong(normalized);
            if (version < 0) {
                throw new NumberFormatException("negative");
            }
            return version;
        } catch (NumberFormatException ex) {
            throw new ApiException(
                    ErrorCode.VERSION_CONFLICT,
                    "Header If-Match không đúng định dạng phiên bản cấu hình"
            );
        }
    }

    private PartnerWorkspaceDtos.LotCapabilitiesResponse loadCapabilitiesResponse(UUID lotId) {
        LotEntity lot = lotRepository.findById(lotId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy bãi xe"));
        List<LotCapabilityEntity> stored = lotCapabilityRepository.findByLotIdOrderByCapabilityAsc(lotId);
        return toResponse(lot, lot.getLotType(), lot.getOperatingMode(), lot.getUiPreset(), lot.getConfigVersion(), stored);
    }

    private PartnerWorkspaceDtos.LotCapabilitiesResponse applyCapabilityUpdate(
            SmartParkPrincipal principal,
            UUID lotId,
            String ifMatchHeader,
            PartnerWorkspaceDtos.UpdateLotCapabilitiesRequest request,
            boolean allowLotTypeChange) {
        long expectedVersion = parseIfMatchVersion(ifMatchHeader);

        if (request == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Nội dung cập nhật cấu hình không được để trống");
        }

        String trimmedReason = request.reason() == null ? "" : request.reason().trim();
        if (trimmedReason.length() < 5 || trimmedReason.length() > 300) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR,
                    "Lý do thay đổi cấu hình phải từ 5 đến 300 ký tự"
            );
        }

        String requestedLotType = normalizeOptionalEnum(request.lotType(), ALLOWED_LOT_TYPES, "Loại hình bãi xe không hợp lệ");
        String requestedMode = normalizeOptionalEnum(request.operatingMode(), ALLOWED_OPERATING_MODES, "Chế độ vận hành không hợp lệ");
        String requestedPreset = normalizeOptionalEnum(request.uiPreset(), ALLOWED_UI_PRESETS, "Giao diện vận hành không hợp lệ");
        Map<String, Boolean> normalizedCapabilities = validateCapabilityUpdates(request.capabilities());

        if (requestedLotType == null && requestedMode == null && requestedPreset == null && normalizedCapabilities.isEmpty()) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR,
                    "Cần chọn ít nhất một cấu hình hoặc khả năng vận hành để cập nhật"
            );
        }

        LotEntity lot = lotRepository.findById(lotId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy bãi xe"));

        if (!allowLotTypeChange && requestedLotType != null && !requestedLotType.equals(lot.getLotType())) {
            throw new ApiException(
                    ErrorCode.FORBIDDEN,
                    "Chỉ quản trị hệ thống mới được thay đổi loại hình bãi xe"
            );
        }

        if (lot.getConfigVersion() != expectedVersion) {
            throw new ApiException(
                    ErrorCode.VERSION_CONFLICT,
                    "Phiên bản cấu hình bãi xe đã thay đổi, vui lòng tải lại trước khi lưu"
            );
        }

        List<LotCapabilityEntity> beforeEntities = lotCapabilityRepository.findByLotIdOrderByCapabilityAsc(lotId);
        Map<String, Object> beforeSnapshot = buildAuditSnapshot(
                lot.getLotType(),
                lot.getOperatingMode(),
                lot.getUiPreset(),
                lot.getConfigVersion(),
                beforeEntities
        );

        String nextLotType = requestedLotType != null ? requestedLotType : lot.getLotType();
        String nextOperatingMode = requestedMode != null ? requestedMode : lot.getOperatingMode();
        String nextUiPreset = requestedPreset != null ? requestedPreset : lot.getUiPreset();

        int updatedRows = lotRepository.updateConfigAtomically(
                lotId,
                expectedVersion,
                nextLotType,
                nextOperatingMode,
                nextUiPreset
        );
        if (updatedRows == 0) {
            throw new ApiException(
                    ErrorCode.VERSION_CONFLICT,
                    "Phiên bản cấu hình bãi xe vừa bị cập nhật đồng thời, vui lòng tải lại"
            );
        }

        long newConfigVersion = expectedVersion + 1;
        Instant now = clock.instant();

        List<LotCapabilityEntity> currentEntities = new ArrayList<>(
                lotCapabilityRepository.findByLotIdOrderByCapabilityAsc(lotId)
        );
        Map<String, LotCapabilityEntity> byCapability = new LinkedHashMap<>();
        for (LotCapabilityEntity entity : currentEntities) {
            byCapability.put(entity.getCapability(), entity);
        }

        List<LotCapabilityEntity> toPersist = new ArrayList<>();
        for (Map.Entry<String, Boolean> entry : normalizedCapabilities.entrySet()) {
            String capName = entry.getKey();
            boolean targetEnabled = entry.getValue();
            LotCapabilityEntity existing = byCapability.get(capName);
            if (existing == null) {
                LotCapabilityEntity created = new LotCapabilityEntity(
                        UUID.randomUUID(),
                        now,
                        lotId,
                        capName,
                        targetEnabled
                );
                byCapability.put(capName, created);
                toPersist.add(created);
            } else if (existing.updateEnabled(targetEnabled)) {
                toPersist.add(existing);
            }
        }

        if (!toPersist.isEmpty()) {
            lotCapabilityRepository.saveAllAndFlush(toPersist);
        }

        List<LotCapabilityEntity> afterEntities = new ArrayList<>(byCapability.values());
        Map<String, Object> afterSnapshot = buildAuditSnapshot(
                nextLotType,
                nextOperatingMode,
                nextUiPreset,
                newConfigVersion,
                afterEntities
        );

        String auditAction = allowLotTypeChange
                ? "PLATFORM_LOT_CAPABILITIES_UPDATED"
                : "LOT_CAPABILITIES_UPDATED";
        auditService.record(
                principal.userId(),
                lotId,
                auditAction,
                "LOT",
                lotId,
                beforeSnapshot,
                afterSnapshot,
                trimmedReason
        );

        return toResponse(lot, nextLotType, nextOperatingMode, nextUiPreset, newConfigVersion, afterEntities);
    }

    private String normalizeOptionalEnum(String raw, Set<String> allowlist, String errorMessage) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!allowlist.contains(normalized)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, errorMessage + ": " + raw.trim());
        }
        return normalized;
    }

    private Map<String, Boolean> validateCapabilityUpdates(Map<String, Boolean> rawCapabilities) {
        Map<String, Boolean> normalized = new LinkedHashMap<>();
        if (rawCapabilities == null || rawCapabilities.isEmpty()) {
            return normalized;
        }
        for (Map.Entry<String, Boolean> entry : rawCapabilities.entrySet()) {
            String rawKey = entry.getKey();
            Boolean value = entry.getValue();
            if (rawKey == null || rawKey.isBlank() || value == null) {
                throw new ApiException(
                        ErrorCode.VALIDATION_ERROR,
                        "Danh sách khả năng vận hành chứa khóa hoặc trạng thái không hợp lệ"
                );
            }
            String key = rawKey.trim().toUpperCase(Locale.ROOT);
            if (!ALLOWED_CAPABILITIES.contains(key)) {
                throw new ApiException(
                        ErrorCode.VALIDATION_ERROR,
                        "Khả năng vận hành không được hỗ trợ: " + rawKey.trim()
                );
            }
            normalized.put(key, value);
        }
        return normalized;
    }

    private Map<String, Object> buildAuditSnapshot(
            String lotType,
            String operatingMode,
            String uiPreset,
            long configVersion,
            List<LotCapabilityEntity> entities) {
        Map<String, Boolean> capabilityStates = new LinkedHashMap<>();
        for (String cap : CANONICAL_CAPABILITIES) {
            capabilityStates.put(cap, false);
        }
        for (LotCapabilityEntity entity : entities) {
            if (capabilityStates.containsKey(entity.getCapability())) {
                capabilityStates.put(entity.getCapability(), entity.isEnabled());
            }
        }
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("lotType", lotType);
        snapshot.put("operatingMode", operatingMode);
        snapshot.put("uiPreset", uiPreset);
        snapshot.put("configVersion", configVersion);
        snapshot.put("capabilities", capabilityStates);
        return snapshot;
    }

    private PartnerWorkspaceDtos.LotCapabilitiesResponse toResponse(
            LotEntity lot,
            String lotType,
            String operatingMode,
            String uiPreset,
            long configVersion,
            List<LotCapabilityEntity> stored) {
        Map<String, LotCapabilityEntity> byCapability = new LinkedHashMap<>();
        for (LotCapabilityEntity entity : stored) {
            byCapability.put(entity.getCapability(), entity);
        }

        List<PartnerWorkspaceDtos.CapabilityItemDto> items = new ArrayList<>(CANONICAL_CAPABILITIES.size());
        for (String capability : CANONICAL_CAPABILITIES) {
            LotCapabilityEntity entity = byCapability.get(capability);
            if (entity != null) {
                items.add(new PartnerWorkspaceDtos.CapabilityItemDto(
                        capability,
                        entity.isEnabled(),
                        entity.getVersion()
                ));
            } else {
                items.add(new PartnerWorkspaceDtos.CapabilityItemDto(capability, false, 0L));
            }
        }

        return new PartnerWorkspaceDtos.LotCapabilitiesResponse(
                lot.getId(),
                lot.getName(),
                lot.getStatus(),
                lotType,
                lot.getEnvironment(),
                operatingMode,
                uiPreset,
                configVersion,
                List.copyOf(items),
                clock.instant()
        );
    }
}
