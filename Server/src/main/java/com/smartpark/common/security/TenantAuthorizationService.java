package com.smartpark.common.security;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.PortalType;
import com.smartpark.common.domain.RoleName;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Central server-side RBAC and multi-tenant lot_id isolation guard (SRS FR-M1-18, BE-03, BR31-09).
 * Never trusts lot_id or user_id from client headers/payloads; derives authority solely from verified grants.
 */
@Service
public class TenantAuthorizationService {

    public SmartParkPrincipal requirePrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof SmartParkPrincipal principal)) {
            throw new ApiException(ErrorCode.AUTH_REQUIRED, "Vui lòng đăng nhập để tiếp tục");
        }
        return principal;
    }

    public SmartParkPrincipal requirePartnerLotAccess(UUID lotId, RoleName... allowedRoles) {
        SmartParkPrincipal principal = requirePrincipal();
        if (principal.portal() != PortalType.PARTNER) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Tài khoản không thuộc cổng quản lý bãi");
        }
        RoleName[] effectiveRoles = (allowedRoles == null || allowedRoles.length == 0)
                ? new RoleName[]{RoleName.OWNER, RoleName.MANAGER, RoleName.GUARD}
                : allowedRoles;
        if (!principal.hasLotRole(lotId, effectiveRoles)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Bạn không có quyền truy cập bãi xe này");
        }
        return principal;
    }

    public SmartParkPrincipal requireControlRole(RoleName... allowedRoles) {
        SmartParkPrincipal principal = requirePrincipal();
        if (principal.portal() != PortalType.CONTROL) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Tài khoản không thuộc cổng quản trị hệ thống");
        }
        RoleName[] effectiveRoles = (allowedRoles == null || allowedRoles.length == 0)
                ? new RoleName[]{RoleName.SYS_ADMIN, RoleName.SYS_ACCOUNTANT, RoleName.SYS_SUPPORT}
                : allowedRoles;
        if (!principal.hasPlatformRole(effectiveRoles)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Bạn không có quyền quản trị cho thao tác này");
        }
        return principal;
    }

    public SmartParkPrincipal requireGoUser() {
        SmartParkPrincipal principal = requirePrincipal();
        if (principal.portal() != PortalType.GO) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Tài khoản không thuộc cổng khách hàng SmartPark Go");
        }
        if (!principal.hasPlatformRole(RoleName.DRIVER, RoleName.GUEST)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Bạn không có quyền truy cập khu vực khách hàng");
        }
        return principal;
    }
}
