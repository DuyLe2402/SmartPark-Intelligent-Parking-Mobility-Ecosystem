package com.smartpark.common.security;

import com.smartpark.common.api.ApiErrorResponse;
import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.PortalType;
import com.smartpark.common.domain.RoleName;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecurityAndAuthorizationUnitTest {

    private final TenantAuthorizationService authz = new TenantAuthorizationService();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void roleNameMapsPortalsAndLotScopesAccurately() {
        assertThat(RoleName.SYS_ADMIN.isControlRole()).isTrue();
        assertThat(RoleName.SYS_ADMIN.requiresLotScope()).isFalse();
        assertThat(RoleName.SYS_ACCOUNTANT.isControlRole()).isTrue();
        assertThat(RoleName.SYS_SUPPORT.isControlRole()).isTrue();

        assertThat(RoleName.OWNER.isPartnerRole()).isTrue();
        assertThat(RoleName.OWNER.requiresLotScope()).isTrue();
        assertThat(RoleName.MANAGER.requiresLotScope()).isTrue();
        assertThat(RoleName.GUARD.requiresLotScope()).isTrue();

        assertThat(RoleName.DRIVER.isGoRole()).isTrue();
        assertThat(RoleName.DRIVER.requiresLotScope()).isFalse();
        assertThat(RoleName.GUEST.isGoRole()).isTrue();
    }

    @Test
    void tokenHasherProducesUniqueTokensAndDeterministicSha256Hex() {
        String t1 = TokenHasher.generateOpaqueToken();
        String t2 = TokenHasher.generateOpaqueToken();
        assertThat(t1).isNotBlank().isNotEqualTo(t2);
        assertThat(TokenHasher.sha256Hex(t1))
                .hasSize(64)
                .isEqualTo(TokenHasher.sha256Hex(t1))
                .isNotEqualTo(TokenHasher.sha256Hex(t2));
    }

    @Test
    void tenantAuthorizationRejectsUnauthenticatedCaller() {
        assertThatThrownBy(authz::requirePrincipal)
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(ErrorCode.AUTH_REQUIRED);
    }

    @Test
    void tenantAuthorizationEnforcesPartnerLotIsolationAndRoleFilter() {
        UUID lotA = UUID.randomUUID();
        UUID lotB = UUID.randomUUID();
        SmartParkPrincipal guardOnLotA = new SmartParkPrincipal(
                UUID.randomUUID(), "SP-GRD-1", PortalType.PARTNER, UUID.randomUUID(),
                List.of(new SmartParkPrincipal.RoleGrant(RoleName.GUARD, lotA))
        );
        setPrincipal(guardOnLotA);

        assertThat(authz.requirePartnerLotAccess(lotA)).isEqualTo(guardOnLotA);
        assertThat(authz.requirePartnerLotAccess(lotA, RoleName.GUARD)).isEqualTo(guardOnLotA);

        // Wrong lot -> FORBIDDEN
        assertThatThrownBy(() -> authz.requirePartnerLotAccess(lotB))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(ErrorCode.FORBIDDEN);

        // Insufficient role on same lot -> FORBIDDEN
        assertThatThrownBy(() -> authz.requirePartnerLotAccess(lotA, RoleName.OWNER, RoleName.MANAGER))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(ErrorCode.FORBIDDEN);

        // Wrong portal -> FORBIDDEN
        assertThatThrownBy(() -> authz.requireControlRole(RoleName.SYS_ADMIN))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(ErrorCode.FORBIDDEN);

        assertThatThrownBy(authz::requireGoUser)
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    void errorCodeAndEnvelopeMatchSrsV8Contract() {
        assertThat(ErrorCode.CAPACITY_FULL.httpStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(ErrorCode.IDEMPOTENCY_CONFLICT.httpStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(ErrorCode.QR_EXPIRED.httpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(ErrorCode.PAYMENT_REQUIRED.httpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(ErrorCode.RATE_LIMITED.httpStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);

        ApiErrorResponse error = ApiErrorResponse.of(ErrorCode.FORBIDDEN, "Không có quyền", "req-123");
        assertThat(error.code()).isEqualTo("FORBIDDEN");
        assertThat(error.fieldErrors()).isEmpty();
        assertThat(error.requestId()).isEqualTo("req-123");
    }

    private void setPrincipal(SmartParkPrincipal principal) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of())
        );
    }
}
