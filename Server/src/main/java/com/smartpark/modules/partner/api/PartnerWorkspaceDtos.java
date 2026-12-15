package com.smartpark.modules.partner.api;

import com.smartpark.common.domain.CapacitySnapshot;
import com.smartpark.common.domain.RoleName;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;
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

    public record CapabilityItemDto(
            String capability,
            boolean enabled,
            long version
    ) {
    }

    public record LotCapabilitiesResponse(
            UUID lotId,
            String lotName,
            String lotStatus,
            String lotType,
            String environment,
            String operatingMode,
            String uiPreset,
            long configVersion,
            List<CapabilityItemDto> capabilities,
            Instant updatedAtUtc
    ) {
    }

    public record UpdateLotCapabilitiesRequest(
            @Size(max = 30, message = "Loại hình bãi xe không hợp lệ")
            String lotType,

            @Size(max = 20, message = "Chế độ vận hành không hợp lệ")
            String operatingMode,

            @Size(max = 20, message = "Giao diện vận hành không hợp lệ")
            String uiPreset,

            Map<String, Boolean> capabilities,

            @NotBlank(message = "Lý do thay đổi cấu hình bãi xe không được để trống")
            @Size(min = 5, max = 300, message = "Lý do thay đổi cấu hình phải từ 5 đến 300 ký tự")
            String reason
    ) {
    }
}
