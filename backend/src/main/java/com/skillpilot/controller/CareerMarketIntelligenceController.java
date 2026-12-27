package com.skillpilot.controller;

import com.skillpilot.dto.response.CareerMarketProfileResponse;
import com.skillpilot.dto.response.MarketObservationResponse;
import com.skillpilot.dto.response.MarketSourceHealthResponse;
import com.skillpilot.service.market.MarketIntelligenceService;
import com.skillpilot.service.market.MarketSourceHealthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Slf4j
public class CareerMarketIntelligenceController {

    private final MarketIntelligenceService marketIntelligenceService;
    private final MarketSourceHealthService healthService;

    @GetMapping("/careers/{careerId}/market")
    public ResponseEntity<CareerMarketProfileResponse> getCareerMarketProfile(
            @PathVariable String careerId,
            @RequestParam(required = false, defaultValue = "LK") String geography
    ) {
        CareerMarketProfileResponse profile = marketIntelligenceService.getCareerMarketProfile(careerId, geography);
        return ResponseEntity.ok(profile);
    }

    @GetMapping("/careers/{careerId}/market/history")
    public ResponseEntity<List<MarketObservationResponse>> getCareerMarketHistory(
            @PathVariable String careerId
    ) {
        List<MarketObservationResponse> history = marketIntelligenceService.getHistoricalObservations(careerId);
        return ResponseEntity.ok(history);
    }

    @GetMapping("/market/sources")
    public ResponseEntity<List<MarketSourceHealthResponse>> getMarketSourceAttribution() {
        return ResponseEntity.ok(healthService.getAllSourceHealth());
    }
}
