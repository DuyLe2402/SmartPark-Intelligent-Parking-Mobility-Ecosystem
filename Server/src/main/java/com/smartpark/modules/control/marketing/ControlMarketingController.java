package com.smartpark.modules.control.marketing;

import com.smartpark.modules.control.marketing.dto.request.CreateCampaignRequest;
import com.smartpark.modules.control.marketing.dto.request.UpdateCampaignRequest;
import com.smartpark.modules.control.marketing.dto.response.CampaignDto;
import com.smartpark.modules.control.marketing.dto.response.MarketingOverviewDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/super-admin/marketing")
public class ControlMarketingController {

    private final MarketingLoyaltyService marketingLoyaltyService;

    public ControlMarketingController(MarketingLoyaltyService marketingLoyaltyService) {
        this.marketingLoyaltyService = marketingLoyaltyService;
    }

    @GetMapping
    public ResponseEntity<MarketingOverviewDto> getMarketingOverview() {
        return ResponseEntity.ok(marketingLoyaltyService.getMarketingOverview());
    }

    @PostMapping("/campaigns")
    public ResponseEntity<CampaignDto> createCampaign(@RequestBody CreateCampaignRequest request) {
        return ResponseEntity.ok(marketingLoyaltyService.createCampaign(request));
    }

    @PatchMapping("/campaigns/{promoId}")
    public ResponseEntity<CampaignDto> updateCampaign(
            @PathVariable UUID promoId,
            @RequestBody UpdateCampaignRequest request) {
        return ResponseEntity.ok(marketingLoyaltyService.updateCampaign(promoId, request));
    }
}
