package com.smartpark.modules.identity.api;

import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.TenantAuthorizationService;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;

/**
 * SmartPark Control system-wide read-only overview endpoint (SRS S02 / BE-03).
 */
@RestController
@RequestMapping("/api/v1/super-admin")
public class ControlOverviewController {

    private final TenantAuthorizationService tenantAuthorizationService;
    private final JdbcTemplate jdbcTemplate;
    private final Clock clock;

    public ControlOverviewController(TenantAuthorizationService tenantAuthorizationService,
                                     JdbcTemplate jdbcTemplate,
                                     Clock clock) {
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.jdbcTemplate = jdbcTemplate;
        this.clock = clock;
    }

    public record SystemOverviewResponse(
            long totalLots,
            long activeLots,
            long totalUsers,
            long activeParkingSessions,
            Instant generatedAtUtc
    ) {
    }

    @GetMapping("/system-overview")
    public ResponseEntity<SystemOverviewResponse> getSystemOverview() {
        tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_ACCOUNTANT, RoleName.SYS_SUPPORT);

        long totalLots = queryCount("SELECT COUNT(*) FROM lots");
        long activeLots = queryCount("SELECT COUNT(*) FROM lots WHERE status = 'ACTIVE'");
        long totalUsers = queryCount("SELECT COUNT(*) FROM users WHERE status = 'ACTIVE'");
        long activeSessions = queryCount(
                "SELECT COUNT(*) FROM parking_sessions WHERE status IN ('ACTIVE', 'AWAITING_PAYMENT', 'PAID', 'EXCEPTION')"
        );

        return ResponseEntity.ok(new SystemOverviewResponse(
                totalLots,
                activeLots,
                totalUsers,
                activeSessions,
                clock.instant()
        ));
    }

    private long queryCount(String sql) {
        Long value = jdbcTemplate.queryForObject(sql, Long.class);
        return value != null ? value : 0L;
    }
}
