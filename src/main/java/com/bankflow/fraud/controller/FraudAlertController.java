package com.bankflow.fraud.controller;

import com.bankflow.fraud.dto.FraudAlertResponse;
import com.bankflow.fraud.dto.UpdateAlertRequest;
import com.bankflow.fraud.model.enums.AlertStatus;
import com.bankflow.fraud.service.FraudAlertService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/fraud/alerts")
public class FraudAlertController {

    private final FraudAlertService alertService;

    public FraudAlertController(FraudAlertService alertService) {
        this.alertService = alertService;
    }

    @GetMapping
    public ResponseEntity<List<FraudAlertResponse>> listAlerts(
            @RequestParam(required = false) AlertStatus status
    ) {
        return ResponseEntity.ok(alertService.listAlerts(status));
    }

    @PatchMapping("/{alertId}")
    public ResponseEntity<FraudAlertResponse> updateAlert(
            @PathVariable Long alertId,
            @Valid @RequestBody UpdateAlertRequest request
    ) {
        return ResponseEntity.ok(alertService.updateAlert(alertId, request));
    }
}
