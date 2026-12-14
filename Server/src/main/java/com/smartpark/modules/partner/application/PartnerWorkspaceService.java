package com.smartpark.modules.partner.application;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.CapacitySnapshot;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.domain.VehicleType;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.parking.application.ParkingOccupancyQueryPort;
import com.smartpark.modules.partner.api.PartnerWorkspaceDtos;
import com.smartpark.modules.partner.domain.LotCapabilityEntity;
import com.smartpark.modules.partner.domain.LotCapacityEntity;
import com.smartpark.modules.partner.domain.LotEntity;
import com.smartpark.modules.partner.infrastructure.LotCapabilityRepository;
import com.smartpark.modules.partner.infrastructure.LotCapacityRepository;
import com.smartpark.modules.partner.infrastructure.LotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Partner workspace and capacity query service (SRS A27, BE-04, BE-05, FR-M1-18).
 * Enforces strict lot_id isolation and computes allowedActions = enabledCapabilities ∩ actorRolePermissions.
 */
@Service
public class PartnerWorkspaceService {

    private final TenantAuthorizationService tenantAuthorizationService;
    private final LotRepository lotRepository;
    private final LotCapacityRepository lotCapacityRepository;
    private final LotCapabilityRepository lotCapabilityRepository;
    private final ParkingOccupancyQueryPort occupancyQueryPort;
    private final Clock clock;

    public PartnerWorkspaceService(TenantAuthorizationService tenantAuthorizationService,
                                   LotRepository lotRepository,
                                   LotCapacityRepository lotCapacityRepository,
                                   LotCapabilityRepository lotCapabilityRepository,
                                   ParkingOccupancyQueryPort occupancyQueryPort,
                                   Clock clock) {
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.lotRepository = lotRepository;
        this.lotCapacityRepository = lotCapacityRepository;
        this.lotCapabilityRepository = lotCapabilityRepository;
        this.occupancyQueryPort = occupancyQueryPort;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PartnerWorkspaceDtos.PartnerWorkspaceResponse getWorkspace(UUID lotId) {
        SmartParkPrincipal principal = tenantAuthorizationService.requirePartnerLotAccess(lotId);
        LotEntity lot = lotRepository.findById(lotId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy bãi xe"));

        Set<RoleName> actorRoles = principal.rolesForLot(lotId);
        List<String> enabledCapabilities = lotCapabilityRepository.findByLotIdOrderByCapabilityAsc(lotId).stream()
                .filter(LotCapabilityEntity::isEnabled)
                .map(LotCapabilityEntity::getCapability)
                .toList();

        List<String> allowedActions = computeAllowedActions(actorRoles, Set.copyOf(enabledCapabilities));
        PartnerWorkspaceDtos.LotCapacitySummaryResponse capacitySummary = buildCapacitySummary(lotId);

        return new PartnerWorkspaceDtos.PartnerWorkspaceResponse(
                lot.getId(),
                lot.getName(),
                lot.getStatus(),
                lot.getLotType(),
                lot.getEnvironment(),
                lot.getOperatingMode(),
                lot.getUiPreset(),
                lot.getConfigVersion(),
                actorRoles,
                enabledCapabilities,
                allowedActions,
                capacitySummary,
                clock.instant()
        );
    }

    @Transactional(readOnly = true)
    public PartnerWorkspaceDtos.LotCapacitySummaryResponse getCapacity(UUID lotId) {
        tenantAuthorizationService.requirePartnerLotAccess(lotId);
        if (!lotRepository.existsById(lotId)) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy bãi xe");
        }
        return buildCapacitySummary(lotId);
    }

    private PartnerWorkspaceDtos.LotCapacitySummaryResponse buildCapacitySummary(UUID lotId) {
        List<LotCapacityEntity> configs = lotCapacityRepository.findByLotIdOrderByVehicleTypeAsc(lotId);
        Map<VehicleType, ParkingOccupancyQueryPort.OccupancyCounts> live = occupancyQueryPort.findOccupancyByLot(lotId);

        int totalCap = 0;
        int totalPresent = 0;
        int totalHeld = 0;
        int totalAvailable = 0;
        List<CapacitySnapshot> snapshots = new ArrayList<>();

        for (LotCapacityEntity cfg : configs) {
            ParkingOccupancyQueryPort.OccupancyCounts counts = live.getOrDefault(
                    cfg.getVehicleType(),
                    new ParkingOccupancyQueryPort.OccupancyCounts(0, 0)
            );
            CapacitySnapshot snapshot = CapacitySnapshot.compute(
                    cfg.getVehicleType(),
                    cfg.getCapacity(),
                    counts.present(),
                    counts.held(),
                    cfg.getReservationQuota(),
                    cfg.getVersion()
            );
            snapshots.add(snapshot);
            totalCap += snapshot.capacity();
            totalPresent += snapshot.present();
            totalHeld += snapshot.held();
            totalAvailable += snapshot.available();
        }

        return new PartnerWorkspaceDtos.LotCapacitySummaryResponse(
                lotId,
                totalCap,
                totalPresent,
                totalHeld,
                totalAvailable,
                snapshots,
                Instant.now(clock)
        );
    }

    /**
     * Computes effective actions strictly server-side: lot capability ∩ role RBAC (SRS BE-04, BR31-09).
     */
    private List<String> computeAllowedActions(Set<RoleName> roles, Set<String> capabilities) {
        Set<String> actions = new LinkedHashSet<>();
        boolean isOwner = roles.contains(RoleName.OWNER);
        boolean isManager = roles.contains(RoleName.MANAGER);
        boolean isGuard = roles.contains(RoleName.GUARD);

        if ((isOwner || isManager || isGuard) && capabilities.contains("MANUAL_ENTRY")) {
            actions.add("GATE_MANUAL_ENTRY");
            actions.add("GATE_MANUAL_EXIT");
        }
        if ((isOwner || isManager || isGuard) && capabilities.contains("QR_SCAN")) {
            actions.add("GATE_QR_SCAN");
        }
        if ((isOwner || isManager || isGuard) && capabilities.contains("CASH_PAYMENT")) {
            actions.add("COLLECT_CASH_PAYMENT");
        }
        if ((isOwner || isManager) && capabilities.contains("RESIDENT_MANAGEMENT")) {
            actions.add("MANAGE_RESIDENTS");
            actions.add("APPROVE_RESIDENT_LINKS");
        }
        if (isOwner || isManager) {
            actions.add("MANAGE_CAPACITY");
            actions.add("MANAGE_TARIFFS");
        }
        if (isOwner) {
            actions.add("MANAGE_STAFF");
            actions.add("MANAGE_LOT_CONFIG");
            actions.add("MANAGE_PAYOUT_ACCOUNT");
        }
        return List.copyOf(actions);
    }
}
