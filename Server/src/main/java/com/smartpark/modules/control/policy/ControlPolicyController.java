package com.smartpark.modules.control.policy;

import com.smartpark.modules.control.policy.dto.request.UpdatePlatformPoliciesRequest;
import com.smartpark.modules.control.policy.dto.response.PlatformPoliciesDto;
import com.smartpark.modules.control.shared.ControlHttpHeaderSupport;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/super-admin/settings")
public class ControlPolicyController {

    private final PlatformPolicyService platformPolicyService;

    public ControlPolicyController(PlatformPolicyService platformPolicyService) {
        this.platformPolicyService = platformPolicyService;
    }

    @GetMapping("/policies")
    public ResponseEntity<PlatformPoliciesDto> getPlatformPolicies() {
        PlatformPoliciesDto dto = platformPolicyService.getPlatformPolicies();
        return ResponseEntity.ok().eTag(String.valueOf(dto.version())).body(dto);
    }

    @PutMapping("/policies")
    public ResponseEntity<PlatformPoliciesDto> updatePlatformPolicies(
            @RequestHeader(value = "If-Match", required = false) String ifMatch,
            @RequestBody UpdatePlatformPoliciesRequest request) {
        PlatformPoliciesDto dto = platformPolicyService.updatePlatformPolicies(
                request,
                ControlHttpHeaderSupport.parseOptionalVersion(ifMatch)
        );
        return ResponseEntity.ok().eTag(String.valueOf(dto.version())).body(dto);
    }
}
