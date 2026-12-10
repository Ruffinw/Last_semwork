package com.finwise.api.web;

import com.finwise.api.service.AnalyticsService;
import com.finwise.api.service.DashboardService;
import com.finwise.api.web.ApiDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/spaces/{spaceId}")
@RequiredArgsConstructor
public class AnalyticsController {
    private final AnalyticsService analyticsService;
    private final DashboardService dashboardService;

    @GetMapping("/dashboard")
    DashboardView dashboard(@PathVariable UUID spaceId) { return dashboardService.dashboard(spaceId); }

    @GetMapping("/analytics")
    AnalyticsView analytics(@PathVariable UUID spaceId, @RequestParam(defaultValue = "6") int months) {
        return analyticsService.overview(spaceId, months);
    }

    @PostMapping("/forecast")
    ForecastView forecast(@PathVariable UUID spaceId, @RequestParam(defaultValue = "60") int horizonDays) {
        return analyticsService.forecast(spaceId, horizonDays);
    }

    @GetMapping("/reports/monthly")
    MonthlyReportView monthlyReport(@PathVariable UUID spaceId,
                                    @RequestParam(required = false) LocalDate month) {
        return analyticsService.monthlyReport(spaceId, month);
    }
}

