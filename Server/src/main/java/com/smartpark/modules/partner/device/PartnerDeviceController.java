package com.smartpark.modules.partner.device;

import com.smartpark.modules.partner.device.dto.request.PartnerDeviceActionRequest;
import com.smartpark.modules.partner.device.dto.response.PartnerDeviceDto;
import com.smartpark.modules.partner.device.dto.response.PartnerDevicesOverviewDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/partner/lots/{lotId}/devices")
public class PartnerDeviceController {

    private final PartnerDeviceService deviceService;

    public PartnerDeviceController(PartnerDeviceService deviceService) {
        this.deviceService = deviceService;
    }

    @GetMapping
    public ResponseEntity<PartnerDevicesOverviewDto> listLotDevices(@PathVariable UUID lotId) {
        return ResponseEntity.ok(deviceService.listLotDevices(lotId));
    }

    @PostMapping("/{deviceId}/action")
    public ResponseEntity<PartnerDeviceDto> performDeviceAction(
            @PathVariable UUID lotId,
            @PathVariable UUID deviceId,
            @RequestBody PartnerDeviceActionRequest request) {
        return ResponseEntity.ok(deviceService.performDeviceAction(lotId, deviceId, request));
    }
}
