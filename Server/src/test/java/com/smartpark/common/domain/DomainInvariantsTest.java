package com.smartpark.common.domain;

import com.smartpark.common.security.JwtProperties;
import com.smartpark.common.security.JwtService;
import com.smartpark.common.security.SmartParkPrincipal;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DomainInvariantsTest {

    @Test
    void moneyVndEnforcesExactWalletAndCeilingCashRounding() {
        assertThat(MoneyVnd.roundUpCash(12_345L, 1000)).isEqualTo(13_000L);
        assertThat(MoneyVnd.roundUpCash(15_000L, 1000)).isEqualTo(15_000L);
        assertThat(MoneyVnd.roundUpCash(0L, 1000)).isEqualTo(0L);
        assertThat(MoneyVnd.subtractExactNonNegative(50_000L, 12_345L)).isEqualTo(37_655L);
        assertThat(MoneyVnd.calculatePercentageHalfUp(100_000L, new BigDecimal("7.50"))).isEqualTo(7_500L);

        assertThatThrownBy(() -> MoneyVnd.subtractExactNonNegative(10_000L, 10_001L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MoneyVnd.addExact(Long.MAX_VALUE, 1L))
                .isInstanceOf(ArithmeticException.class);
    }

    @Test
    void plateNormalizerCanonicalizesAndRejectsInvalidPlates() {
        assertThat(PlateNormalizer.normalize(" 51F-123.45 ")).isEqualTo("51F12345");
        assertThat(PlateNormalizer.normalize("29a 888.99")).isEqualTo("29A88899");
        assertThatThrownBy(() -> PlateNormalizer.normalize("   "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PlateNormalizer.normalize("12"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void capacitySnapshotEnforcesFormulaAndReductionGuard() {
        CapacitySnapshot snap = CapacitySnapshot.compute(VehicleType.MOTORBIKE, 100, 70, 20, 30, 1L);
        assertThat(snap.available()).isEqualTo(10);
        assertThat(snap.canAcceptNewEntry()).isTrue();
        assertThat(snap.canReduceCapacityTo(90)).isTrue();
        assertThat(snap.canReduceCapacityTo(89)).isFalse();

        CapacitySnapshot full = CapacitySnapshot.compute(VehicleType.CAR, 50, 40, 10, 10, 2L);
        assertThat(full.available()).isZero();
        assertThat(full.canAcceptNewEntry()).isFalse();
    }

    @Test
    void sessionStatusEnforcesPaidIsNotCompletedInvariant() {
        assertThat(SessionStatus.PAID.occupiesLotCapacity()).isTrue();
        assertThat(SessionStatus.COMPLETED.occupiesLotCapacity()).isFalse();
        assertThat(SessionStatus.ACTIVE.canTransitionTo(SessionStatus.COMPLETED)).isFalse();
        assertThat(SessionStatus.ACTIVE.canTransitionTo(SessionStatus.AWAITING_PAYMENT)).isTrue();
        assertThat(SessionStatus.AWAITING_PAYMENT.canTransitionTo(SessionStatus.PAID)).isTrue();
        assertThat(SessionStatus.PAID.canTransitionTo(SessionStatus.COMPLETED)).isTrue();
        assertThat(SessionStatus.COMPLETED.canTransitionTo(SessionStatus.ACTIVE)).isFalse();
    }

    @Test
    void jwtServiceIssuesAndParsesPrincipalAndRejectsExpiredTokens() {
        Instant fixedNow = Instant.parse("2026-12-11T08:00:00Z");
        Clock clock = Clock.fixed(fixedNow, ZoneOffset.UTC);
        JwtProperties props = new JwtProperties(
                "smartpark-server",
                "unit-test-secret-key-with-at-least-32-bytes-length",
                600,
                3600,
                "sp_refresh_token",
                false
        );
        JwtService jwtService = new JwtService(props, clock);

        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        UUID lotId = UUID.randomUUID();
        SmartParkPrincipal principal = new SmartParkPrincipal(
                userId,
                "SP-OWN-1001",
                PortalType.PARTNER,
                sessionId,
                List.of(new SmartParkPrincipal.RoleGrant(RoleName.OWNER, lotId))
        );

        String token = jwtService.issueAccessToken(principal);
        Optional<SmartParkPrincipal> parsed = jwtService.parseAccessToken(token);
        assertThat(parsed).isPresent();
        assertThat(parsed.get().userId()).isEqualTo(userId);
        assertThat(parsed.get().authSessionId()).isEqualTo(sessionId);
        assertThat(parsed.get().hasLotRole(lotId, RoleName.OWNER)).isTrue();

        // Advance clock past TTL -> must reject
        JwtService expiredClockService = new JwtService(props, Clock.fixed(fixedNow.plusSeconds(601), ZoneOffset.UTC));
        assertThat(expiredClockService.parseAccessToken(token)).isEmpty();
    }
}
