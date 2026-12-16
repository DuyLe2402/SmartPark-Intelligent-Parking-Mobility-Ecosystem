package com.smartpark.modules.control.postpaid;

import com.smartpark.modules.control.postpaid.dto.request.PostpaidRemindRequest;
import com.smartpark.modules.control.postpaid.dto.response.PostpaidHistoryItemDto;
import com.smartpark.modules.control.postpaid.dto.response.PostpaidRemindResponse;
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
@RequestMapping("/api/v1/super-admin/postpaid")
public class ControlPostpaidController {

    private final PostpaidManagementService postpaidManagementService;

    public ControlPostpaidController(PostpaidManagementService postpaidManagementService) {
        this.postpaidManagementService = postpaidManagementService;
    }

    @PostMapping("/{userId}/remind")
    public ResponseEntity<PostpaidRemindResponse> sendPostpaidReminder(
            @PathVariable UUID userId,
            @RequestBody(required = false) PostpaidRemindRequest request) {
        return ResponseEntity.ok(postpaidManagementService.sendPostpaidReminder(userId, request));
    }

    @GetMapping("/{userId}/history")
    public ResponseEntity<List<PostpaidHistoryItemDto>> getPostpaidHistory(@PathVariable UUID userId) {
        return ResponseEntity.ok(postpaidManagementService.getPostpaidHistory(userId));
    }
}
