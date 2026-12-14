package com.medtrack.notification.controller;

import com.medtrack.notification.domain.StockAlert;
import com.medtrack.notification.dto.DemandForecastResponse;
import com.medtrack.notification.dto.RegionalShortageReport;
import com.medtrack.notification.service.AlertStreamService;
import com.medtrack.notification.service.DemandForecastService;
import com.medtrack.notification.service.NotificationService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ForecastAndAlertController {

    private final DemandForecastService forecastService;
    private final NotificationService notificationService;
    private final AlertStreamService alertStreamService;

    public ForecastAndAlertController(
            DemandForecastService forecastService,
            NotificationService notificationService,
            AlertStreamService alertStreamService) {
        this.forecastService = forecastService;
        this.notificationService = notificationService;
        this.alertStreamService = alertStreamService;
    }

    @GetMapping("/forecast/medicine/{medicineId}")
    public DemandForecastResponse forecastMedicine(
            @PathVariable Long medicineId,
            @RequestParam(required = false) Long organizationId) {
        return forecastService.forecast(organizationId, medicineId);
    }

    @GetMapping("/forecast/shortages/regional")
    public List<RegionalShortageReport> regionalShortages() {
        return forecastService.detectRegionalShortages();
    }

    @GetMapping("/alerts")
    public List<StockAlert> listAlerts(@RequestParam(defaultValue = "false") boolean unacknowledgedOnly) {
        return notificationService.listAlerts(unacknowledgedOnly);
    }

    @GetMapping(value = "/alerts/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamAlerts() {
        return alertStreamService.subscribe();
    }

    @PostMapping("/alerts/{id}/acknowledge")
    public StockAlert acknowledge(@PathVariable Long id) {
        return notificationService.acknowledge(id);
    }

    @PostMapping("/alerts/scan")
    public Map<String, Object> triggerScan() {
        int newAlerts = notificationService.runFullSupplyScan();
        return Map.of("newAlertsGenerated", newAlerts);
    }
}
