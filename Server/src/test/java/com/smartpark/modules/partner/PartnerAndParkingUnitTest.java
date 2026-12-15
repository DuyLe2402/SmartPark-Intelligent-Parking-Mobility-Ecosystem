package com.smartpark.modules.partner;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.PortalType;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.domain.VehicleType;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import com.smartpark.modules.parking.application.ParkingOccupancyQueryPort;
import com.smartpark.modules.parking.infrastructure.ParkingOccupancyQueryAdapter;
import com.smartpark.modules.partner.api.ControlLotGovernanceController;
import com.smartpark.modules.partner.api.PartnerWorkspaceController;
import com.smartpark.modules.partner.api.PartnerWorkspaceDtos;
import com.smartpark.modules.partner.application.LotCapabilityGovernanceService;
import com.smartpark.modules.partner.application.PartnerWorkspaceService;
import com.smartpark.modules.partner.domain.LotCapabilityEntity;
import com.smartpark.modules.partner.domain.LotCapacityEntity;
import com.smartpark.modules.partner.domain.LotEntity;
import com.smartpark.modules.partner.infrastructure.LotCapabilityRepository;
import com.smartpark.modules.partner.infrastructure.LotCapacityRepository;
import com.smartpark.modules.partner.infrastructure.LotRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.test.util.ReflectionTestUtils;

import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PartnerAndParkingUnitTest {

    private static final Instant NOW = Instant.parse("2026-12-15T00:15:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    void partnerWorkspaceServiceIntersectsRoleAndCapabilitiesAndAggregatesCapacity() {
        TenantAuthorizationService authz = mock(TenantAuthorizationService.class);
        LotRepository lotRepo = mock(LotRepository.class);
        LotCapacityRepository capRepo = mock(LotCapacityRepository.class);
        LotCapabilityRepository capabilityRepo = mock(LotCapabilityRepository.class);
        ParkingOccupancyQueryPort occupancyPort = mock(ParkingOccupancyQueryPort.class);

        PartnerWorkspaceService service = new PartnerWorkspaceService(
                authz, lotRepo, capRepo, capabilityRepo, occupancyPort, FIXED_CLOCK
        );

        UUID lotId = UUID.randomUUID();
        SmartParkPrincipal ownerPrincipal = new SmartParkPrincipal(
                UUID.randomUUID(), "SP-OWN-1", PortalType.PARTNER, UUID.randomUUID(),
                List.of(new SmartParkPrincipal.RoleGrant(RoleName.OWNER, lotId))
        );
        when(authz.requirePartnerLotAccess(lotId)).thenReturn(ownerPrincipal);

        LotEntity lot = BeanUtils.instantiateClass(LotEntity.class);
        ReflectionTestUtils.setField(lot, "id", lotId);
        ReflectionTestUtils.setField(lot, "name", "Bai Test");
        ReflectionTestUtils.setField(lot, "status", "ACTIVE");
        ReflectionTestUtils.setField(lot, "lotType", "COMMERCIAL");
        ReflectionTestUtils.setField(lot, "environment", "INDOOR");
        ReflectionTestUtils.setField(lot, "operatingMode", "SEMI_AUTOMATED");
        ReflectionTestUtils.setField(lot, "uiPreset", "STANDARD");
        ReflectionTestUtils.setField(lot, "configVersion", 4L);
        when(lotRepo.findById(lotId)).thenReturn(Optional.of(lot));

        LotCapacityEntity motoCap = BeanUtils.instantiateClass(LotCapacityEntity.class);
        ReflectionTestUtils.setField(motoCap, "vehicleType", VehicleType.MOTORBIKE);
        ReflectionTestUtils.setField(motoCap, "capacity", 100);
        ReflectionTestUtils.setField(motoCap, "reservationQuota", 10);
        ReflectionTestUtils.setField(motoCap, "version", 2L);

        LotCapacityEntity carCap = BeanUtils.instantiateClass(LotCapacityEntity.class);
        ReflectionTestUtils.setField(carCap, "vehicleType", VehicleType.CAR);
        ReflectionTestUtils.setField(carCap, "capacity", 30);
        ReflectionTestUtils.setField(carCap, "reservationQuota", 5);
        ReflectionTestUtils.setField(carCap, "version", 1L);
        when(capRepo.findByLotIdOrderByVehicleTypeAsc(lotId)).thenReturn(List.of(carCap, motoCap));

        LotCapabilityEntity capManual = capability("MANUAL_ENTRY", true);
        LotCapabilityEntity capQr = capability("QR_SCAN", true);
        LotCapabilityEntity capCashDisabled = capability("CASH_PAYMENT", false);
        LotCapabilityEntity capResident = capability("RESIDENT_MANAGEMENT", true);
        when(capabilityRepo.findByLotIdOrderByCapabilityAsc(lotId))
                .thenReturn(List.of(capCashDisabled, capManual, capQr, capResident));

        when(occupancyPort.findOccupancyByLot(lotId)).thenReturn(Map.of(
                VehicleType.MOTORBIKE, new ParkingOccupancyQueryPort.OccupancyCounts(25, 5),
                VehicleType.CAR, new ParkingOccupancyQueryPort.OccupancyCounts(10, 2)
        ));

        PartnerWorkspaceDtos.PartnerWorkspaceResponse ws = service.getWorkspace(lotId);
        assertThat(ws.lotName()).isEqualTo("Bai Test");
        assertThat(ws.configVersion()).isEqualTo(4L);
        assertThat(ws.enabledCapabilities()).containsExactly("MANUAL_ENTRY", "QR_SCAN", "RESIDENT_MANAGEMENT");
        assertThat(ws.allowedActions())
                .contains("GATE_MANUAL_ENTRY", "GATE_MANUAL_EXIT", "GATE_QR_SCAN", "MANAGE_RESIDENTS", "MANAGE_STAFF")
                .doesNotContain("COLLECT_CASH_PAYMENT");
        assertThat(ws.capacity().totalCapacity()).isEqualTo(130);
        assertThat(ws.capacity().totalPresent()).isEqualTo(35);
        assertThat(ws.capacity().totalHeld()).isEqualTo(7);
        assertThat(ws.capacity().totalAvailable()).isEqualTo(88);

        // Controller delegation
        LotCapabilityGovernanceService capabilityService = mock(LotCapabilityGovernanceService.class);
        PartnerWorkspaceController controller = new PartnerWorkspaceController(service, capabilityService);
        assertThat(controller.getWorkspace(lotId).getBody()).isEqualTo(ws);
        when(lotRepo.existsById(lotId)).thenReturn(true);
        assertThat(controller.getCapacity(lotId).getBody().totalAvailable()).isEqualTo(88);

        // Lot missing -> NOT_FOUND
        UUID missingLot = UUID.randomUUID();
        when(authz.requirePartnerLotAccess(missingLot)).thenReturn(ownerPrincipal);
        when(lotRepo.findById(missingLot)).thenReturn(Optional.empty());
        when(lotRepo.existsById(missingLot)).thenReturn(false);
        assertThatThrownBy(() -> service.getWorkspace(missingLot))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(ErrorCode.NOT_FOUND);
        assertThatThrownBy(() -> service.getCapacity(missingLot))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void parkingOccupancyQueryAdapterAggregatesPresentAndHeldCounts() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        ParkingOccupancyQueryAdapter adapter = new ParkingOccupancyQueryAdapter(jdbc, FIXED_CLOCK);
        UUID lotId = UUID.randomUUID();

        doAnswer(invocation -> {
            RowCallbackHandler handler = invocation.getArgument(1);
            ResultSet rs = mock(ResultSet.class);
            when(rs.getString("vehicle_type")).thenReturn("MOTORBIKE", "CAR");
            when(rs.getInt("cnt")).thenReturn(12, 3);
            handler.processRow(rs);
            handler.processRow(rs);
            return null;
        }).when(jdbc).query(anyString(), any(RowCallbackHandler.class), eq(lotId));

        doAnswer(invocation -> {
            RowCallbackHandler handler = invocation.getArgument(1);
            ResultSet rs = mock(ResultSet.class);
            when(rs.getString("vehicle_type")).thenReturn("MOTORBIKE", "EBIKE");
            when(rs.getInt("cnt")).thenReturn(4, 1);
            handler.processRow(rs);
            handler.processRow(rs);
            return null;
        }).when(jdbc).query(anyString(), any(RowCallbackHandler.class), eq(lotId), eq(Timestamp.from(NOW)));

        Map<VehicleType, ParkingOccupancyQueryPort.OccupancyCounts> counts = adapter.findOccupancyByLot(lotId);
        assertThat(counts).containsOnlyKeys(VehicleType.MOTORBIKE, VehicleType.CAR, VehicleType.EBIKE);
        assertThat(counts.get(VehicleType.MOTORBIKE)).isEqualTo(new ParkingOccupancyQueryPort.OccupancyCounts(12, 4));
        assertThat(counts.get(VehicleType.CAR)).isEqualTo(new ParkingOccupancyQueryPort.OccupancyCounts(3, 0));
        assertThat(counts.get(VehicleType.EBIKE)).isEqualTo(new ParkingOccupancyQueryPort.OccupancyCounts(0, 1));
    }

    @Test
    void lotCapabilityGovernanceEnforcesIfMatchAllowlistRoleAndAuditTrail() {
        TenantAuthorizationService authz = mock(TenantAuthorizationService.class);
        LotRepository lotRepo = mock(LotRepository.class);
        LotCapabilityRepository capabilityRepo = mock(LotCapabilityRepository.class);
        AuditService auditService = mock(AuditService.class);

        LotCapabilityGovernanceService service = new LotCapabilityGovernanceService(
                authz, lotRepo, capabilityRepo, auditService, FIXED_CLOCK
        );

        UUID lotId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        SmartParkPrincipal owner = new SmartParkPrincipal(
                ownerId, "SP-OWN-2", PortalType.PARTNER, UUID.randomUUID(),
                List.of(new SmartParkPrincipal.RoleGrant(RoleName.OWNER, lotId))
        );
        SmartParkPrincipal sysAdmin = new SmartParkPrincipal(
                adminId, "SP-ADM-2", PortalType.CONTROL, UUID.randomUUID(),
                List.of(new SmartParkPrincipal.RoleGrant(RoleName.SYS_ADMIN, null))
        );

        LotEntity lot = BeanUtils.instantiateClass(LotEntity.class);
        ReflectionTestUtils.setField(lot, "id", lotId);
        ReflectionTestUtils.setField(lot, "name", "Bai Sunrise");
        ReflectionTestUtils.setField(lot, "status", "ACTIVE");
        ReflectionTestUtils.setField(lot, "lotType", "COMMERCIAL");
        ReflectionTestUtils.setField(lot, "environment", "INDOOR");
        ReflectionTestUtils.setField(lot, "operatingMode", "SEMI_AUTOMATED");
        ReflectionTestUtils.setField(lot, "uiPreset", "STANDARD");
        ReflectionTestUtils.setField(lot, "configVersion", 3L);

        when(authz.requirePartnerLotAccess(lotId, RoleName.OWNER, RoleName.MANAGER)).thenReturn(owner);
        when(authz.requirePartnerLotAccess(lotId, RoleName.OWNER)).thenReturn(owner);
        when(authz.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_SUPPORT)).thenReturn(sysAdmin);
        when(authz.requireControlRole(RoleName.SYS_ADMIN)).thenReturn(sysAdmin);
        when(lotRepo.findById(lotId)).thenReturn(Optional.of(lot));
        when(capabilityRepo.findByLotIdOrderByCapabilityAsc(lotId)).thenReturn(List.of(
                capability("MANUAL_ENTRY", true),
                capability("CASH_PAYMENT", true)
        ));

        // GET returns all 13 canonical capabilities
        PartnerWorkspaceDtos.LotCapabilitiesResponse current = service.getPartnerCapabilities(lotId);
        assertThat(current.configVersion()).isEqualTo(3L);
        assertThat(current.capabilities()).hasSize(13);
        assertThat(current.capabilities().stream().filter(PartnerWorkspaceDtos.CapabilityItemDto::enabled))
                .extracting(PartnerWorkspaceDtos.CapabilityItemDto::capability)
                .containsExactly("MANUAL_ENTRY", "CASH_PAYMENT");

        // Missing or malformed If-Match -> 409 VERSION_CONFLICT
        PartnerWorkspaceDtos.UpdateLotCapabilitiesRequest validPartnerReq =
                new PartnerWorkspaceDtos.UpdateLotCapabilitiesRequest(
                        null, "MANUAL", "LITE", Map.of("CASH_PAYMENT", false, "QR_SCAN", true), "Tạm tắt thu tiền mặt cuối tuần"
                );
        assertThatThrownBy(() -> service.updatePartnerCapabilities(lotId, null, validPartnerReq))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(ErrorCode.VERSION_CONFLICT);
        assertThatThrownBy(() -> service.updatePartnerCapabilities(lotId, "\"not-a-number\"", validPartnerReq))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(ErrorCode.VERSION_CONFLICT);
        assertThatThrownBy(() -> service.updatePartnerCapabilities(lotId, "\"2\"", validPartnerReq))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(ErrorCode.VERSION_CONFLICT);

        // Partner cannot change lotType -> 403 FORBIDDEN
        PartnerWorkspaceDtos.UpdateLotCapabilitiesRequest lotTypeChangeByPartner =
                new PartnerWorkspaceDtos.UpdateLotCapabilitiesRequest(
                        "RESIDENTIAL", null, null, Map.of("QR_SCAN", true), "Thử đổi loại hình bãi từ cổng Partner"
                );
        assertThatThrownBy(() -> service.updatePartnerCapabilities(lotId, "\"3\"", lotTypeChangeByPartner))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(ErrorCode.FORBIDDEN);

        // Unknown capability -> 422 VALIDATION_ERROR
        PartnerWorkspaceDtos.UpdateLotCapabilitiesRequest unknownCapReq =
                new PartnerWorkspaceDtos.UpdateLotCapabilitiesRequest(
                        null, null, null, Map.of("TELEPORT_GATE", true), "Thử bật capability không hợp lệ"
                );
        assertThatThrownBy(() -> service.updatePartnerCapabilities(lotId, "\"3\"", unknownCapReq))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);

        // Empty update -> 422 VALIDATION_ERROR
        PartnerWorkspaceDtos.UpdateLotCapabilitiesRequest emptyReq =
                new PartnerWorkspaceDtos.UpdateLotCapabilitiesRequest(
                        null, null, null, Map.of(), "Không gửi thay đổi nào"
                );
        assertThatThrownBy(() -> service.updatePartnerCapabilities(lotId, "\"3\"", emptyReq))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);

        // Atomic update conflict (0 rows updated) -> 409 VERSION_CONFLICT
        when(lotRepo.updateConfigAtomically(lotId, 3L, "COMMERCIAL", "MANUAL", "LITE")).thenReturn(0);
        assertThatThrownBy(() -> service.updatePartnerCapabilities(lotId, "W/\"3\"", validPartnerReq))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(ErrorCode.VERSION_CONFLICT);

        // Atomic update success -> bumps configVersion to 4, persists capabilities, records audit
        when(lotRepo.updateConfigAtomically(lotId, 3L, "COMMERCIAL", "MANUAL", "LITE")).thenReturn(1);
        PartnerWorkspaceDtos.LotCapabilitiesResponse updated =
                service.updatePartnerCapabilities(lotId, "\"3\"", validPartnerReq);
        assertThat(updated.configVersion()).isEqualTo(4L);
        assertThat(updated.operatingMode()).isEqualTo("MANUAL");
        assertThat(updated.uiPreset()).isEqualTo("LITE");
        assertThat(updated.capabilities().stream()
                .filter(c -> c.capability().equals("QR_SCAN"))
                .findFirst().orElseThrow().enabled()).isTrue();
        assertThat(updated.capabilities().stream()
                .filter(c -> c.capability().equals("CASH_PAYMENT"))
                .findFirst().orElseThrow().enabled()).isFalse();

        // Control SYS_ADMIN can change lotType and controller sets ETag header
        when(lotRepo.updateConfigAtomically(lotId, 3L, "OFFICE", "AUTOMATED", "ADVANCED")).thenReturn(1);
        PartnerWorkspaceDtos.UpdateLotCapabilitiesRequest controlReq =
                new PartnerWorkspaceDtos.UpdateLotCapabilitiesRequest(
                        "OFFICE", "AUTOMATED", "ADVANCED", Map.of("ALPR", true, "AUTO_BARRIER", true), "Nâng cấp bãi văn phòng tự động"
                );
        ControlLotGovernanceController controlController = new ControlLotGovernanceController(service);
        var controlResponse = controlController.updateLotCapabilities(lotId, "\"3\"", controlReq);
        assertThat(controlResponse.getHeaders().getETag()).isEqualTo("\"4\"");
        assertThat(controlResponse.getBody()).isNotNull();
        assertThat(controlResponse.getBody().lotType()).isEqualTo("OFFICE");
    }

    private LotCapabilityEntity capability(String name, boolean enabled) {
        LotCapabilityEntity entity = BeanUtils.instantiateClass(LotCapabilityEntity.class);
        ReflectionTestUtils.setField(entity, "capability", name);
        ReflectionTestUtils.setField(entity, "enabled", enabled);
        return entity;
    }
}
