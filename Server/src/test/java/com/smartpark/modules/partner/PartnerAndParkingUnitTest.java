package com.smartpark.modules.partner;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.PortalType;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.domain.VehicleType;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.parking.application.ParkingOccupancyQueryPort;
import com.smartpark.modules.parking.infrastructure.ParkingOccupancyQueryAdapter;
import com.smartpark.modules.partner.api.PartnerWorkspaceController;
import com.smartpark.modules.partner.api.PartnerWorkspaceDtos;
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
        PartnerWorkspaceController controller = new PartnerWorkspaceController(service);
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

    private LotCapabilityEntity capability(String name, boolean enabled) {
        LotCapabilityEntity entity = BeanUtils.instantiateClass(LotCapabilityEntity.class);
        ReflectionTestUtils.setField(entity, "capability", name);
        ReflectionTestUtils.setField(entity, "enabled", enabled);
        return entity;
    }
}
