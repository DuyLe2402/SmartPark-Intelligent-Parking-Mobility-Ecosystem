package com.smartpark.modules.partner.api;

import com.smartpark.common.domain.CapacitySnapshot;
import com.smartpark.common.domain.RoleName;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class PartnerWorkspaceDtos {

    private PartnerWorkspaceDtos() {
    }

    public record LotCapacitySummaryResponse(
            UUID lotId,
            int totalCapacity,
            int totalPresent,
            int totalHeld,
            int totalAvailable,
            List<CapacitySnapshot> byVehicleType,
            Instant computedAtUtc
    ) {
    }

    public record PartnerWorkspaceResponse(
            UUID lotId,
            String lotName,
            String lotStatus,
            String lotType,
            String environment,
            String operatingMode,
            String uiPreset,
            long configVersion,
            Set<RoleName> actorRoles,
            List<String> enabledCapabilities,
            List<String> allowedActions,
            LotCapacitySummaryResponse capacity,
            Instant generatedAtUtc
    ) {
    }
}
