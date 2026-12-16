package com.smartpark.modules.control.customer;

import com.smartpark.modules.control.customer.dto.request.UpdateCustomerStatusRequest;
import com.smartpark.modules.control.customer.dto.response.UpdateCustomerStatusResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/super-admin/customers")
public class ControlCustomerController {

    private final CustomerManagementService customerManagementService;

    public ControlCustomerController(CustomerManagementService customerManagementService) {
        this.customerManagementService = customerManagementService;
    }

    @PatchMapping("/{userId}/status")
    public ResponseEntity<UpdateCustomerStatusResponse> updateCustomerStatus(
            @PathVariable UUID userId,
            @RequestBody UpdateCustomerStatusRequest request) {
        return ResponseEntity.ok(customerManagementService.updateCustomerStatus(userId, request));
    }
}
