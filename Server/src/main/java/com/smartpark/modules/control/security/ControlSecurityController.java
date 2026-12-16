package com.smartpark.modules.control.security;

import com.smartpark.modules.control.security.dto.request.RevokeSessionRequest;
import com.smartpark.modules.control.security.dto.response.AuthSessionItemDto;
import com.smartpark.modules.control.security.dto.response.RevokeSessionResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/super-admin/security")
public class ControlSecurityController {

    private final SecuritySessionService securitySessionService;

    public ControlSecurityController(SecuritySessionService securitySessionService) {
        this.securitySessionService = securitySessionService;
    }

    @GetMapping("/sessions")
    public ResponseEntity<List<AuthSessionItemDto>> listAuthSessions() {
        return ResponseEntity.ok(securitySessionService.listAuthSessions());
    }

    @PostMapping("/sessions/{sessionId}/revoke")
    public ResponseEntity<RevokeSessionResponse> revokeAuthSession(
            @PathVariable UUID sessionId,
            @RequestBody(required = false) RevokeSessionRequest request) {
        return ResponseEntity.ok(securitySessionService.revokeAuthSession(sessionId, request));
    }
}
