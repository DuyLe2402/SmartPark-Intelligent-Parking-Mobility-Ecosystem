package com.smartpark.common.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DomainEdgeCasesUnitTest {

    @Test
    void moneyVndGuardsAllBoundariesAndOverflow() {
        assertThat(MoneyVnd.roundUpCash(12_001L, 1)).isEqualTo(12_001L);
        assertThat(MoneyVnd.roundUpCash(12_500L, 500)).isEqualTo(12_500L);
        assertThat(MoneyVnd.roundUpCash(12_501L, 500)).isEqualTo(13_000L);
        assertThat(MoneyVnd.addExact(100L, 250L)).isEqualTo(350L);
        assertThat(MoneyVnd.calculatePercentageHalfUp(105L, new BigDecimal("5"))).isEqualTo(5L);
        assertThat(MoneyVnd.calculatePercentageHalfUp(110L, new BigDecimal("5"))).isEqualTo(6L); // 5.5 -> HALF_UP = 6

        assertThatThrownBy(() -> MoneyVnd.requireNonNegative(-1L, "amount"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MoneyVnd.roundUpCash(-1L, 1000))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MoneyVnd.roundUpCash(1000L, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MoneyVnd.roundUpCash(Long.MAX_VALUE, 1000))
                .isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(() -> MoneyVnd.subtractExactNonNegative(100L, -1L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MoneyVnd.calculatePercentageHalfUp(1000L, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MoneyVnd.calculatePercentageHalfUp(1000L, new BigDecimal("-0.01")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void plateNormalizerEnforcesLengthAndCharacterRules() {
        assertThat(PlateNormalizer.normalize("51-F1 234.56")).isEqualTo("51F123456");
        assertThat(PlateNormalizer.normalize("30A999999999999")).hasSize(15);

        assertThatThrownBy(() -> PlateNormalizer.normalize(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PlateNormalizer.normalize("---")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PlateNormalizer.normalize("51F1")).isInstanceOf(IllegalArgumentException.class); // 4 chars
        assertThatThrownBy(() -> PlateNormalizer.normalize("30A1234567890123")).isInstanceOf(IllegalArgumentException.class); // 16 chars
    }

    @Test
    void capacitySnapshotClampsOverflowOccupancyAndRejectsNegativeInputs() {
        CapacitySnapshot overbooked = CapacitySnapshot.compute(VehicleType.MOTORBIKE, 10, 8, 4, 2, 3L);
        assertThat(overbooked.available()).isZero();
        assertThat(overbooked.canAcceptNewEntry()).isFalse();
        assertThat(overbooked.canReduceCapacityTo(12)).isTrue();
        assertThat(overbooked.canReduceCapacityTo(11)).isFalse();
        assertThat(overbooked.canReduceCapacityTo(-1)).isFalse();

        assertThatThrownBy(() -> CapacitySnapshot.compute(VehicleType.CAR, -1, 0, 0, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CapacitySnapshot.compute(VehicleType.CAR, 10, -1, 0, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CapacitySnapshot.compute(VehicleType.CAR, 10, 0, -1, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CapacitySnapshot.compute(VehicleType.CAR, 10, 0, 0, -1, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sessionStatusTransitionMatrixAndCapacityOccupancyAreExact() {
        Map<SessionStatus, Set<SessionStatus>> expected = Map.of(
                SessionStatus.ACTIVE, EnumSet.of(SessionStatus.AWAITING_PAYMENT, SessionStatus.PAID, SessionStatus.EXCEPTION, SessionStatus.CANCELLED),
                SessionStatus.AWAITING_PAYMENT, EnumSet.of(SessionStatus.PAID, SessionStatus.EXCEPTION, SessionStatus.CANCELLED),
                SessionStatus.PAID, EnumSet.of(SessionStatus.COMPLETED, SessionStatus.EXCEPTION),
                SessionStatus.EXCEPTION, EnumSet.of(SessionStatus.ACTIVE, SessionStatus.AWAITING_PAYMENT, SessionStatus.PAID, SessionStatus.COMPLETED, SessionStatus.CANCELLED),
                SessionStatus.COMPLETED, EnumSet.noneOf(SessionStatus.class),
                SessionStatus.CANCELLED, EnumSet.noneOf(SessionStatus.class)
        );

        for (SessionStatus from : SessionStatus.values()) {
            for (SessionStatus to : SessionStatus.values()) {
                assertThat(from.canTransitionTo(to))
                        .as("transition %s -> %s", from, to)
                        .isEqualTo(expected.get(from).contains(to));
            }
        }

        assertThat(SessionStatus.ACTIVE.occupiesLotCapacity()).isTrue();
        assertThat(SessionStatus.AWAITING_PAYMENT.occupiesLotCapacity()).isTrue();
        assertThat(SessionStatus.PAID.occupiesLotCapacity()).isTrue();
        assertThat(SessionStatus.EXCEPTION.occupiesLotCapacity()).isTrue();
        assertThat(SessionStatus.COMPLETED.occupiesLotCapacity()).isFalse();
        assertThat(SessionStatus.CANCELLED.occupiesLotCapacity()).isFalse();
    }

    @Test
    void domainEnumsMatchCanonicalSrsCounts() {
        assertThat(PortalType.values()).containsExactlyInAnyOrder(PortalType.CONTROL, PortalType.PARTNER, PortalType.GO);
        assertThat(VehicleType.values()).containsExactlyInAnyOrder(
                VehicleType.MOTORBIKE, VehicleType.CAR, VehicleType.BICYCLE, VehicleType.EBIKE, VehicleType.TRUCK);
        assertThat(RoleName.values()).hasSize(8);
    }
}
