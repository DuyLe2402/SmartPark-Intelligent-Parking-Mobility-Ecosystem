package com.smartpark.modules.identity.api;

import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.identity.application.AuthService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * SmartPark Go user-scoped endpoint (SRS Section I.2 / V.6).
 * Strictly derives userId from authenticated Go principal.
 */
@RestController
@RequestMapping("/api/v1/me")
public class GoProfileController {

    private final TenantAuthorizationService tenantAuthorizationService;
    private final AuthService authService;

    public GoProfileController(TenantAuthorizationService tenantAuthorizationService, AuthService authService) {
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.authService = authService;
    }

    @GetMapping("/profile")
    public ResponseEntity<AuthDtos.AuthenticatedUserResponse> getMyProfile() {
        SmartParkPrincipal principal = tenantAuthorizationService.requireGoUser();
        return ResponseEntity.ok(authService.getProfile(principal));
    }
}
