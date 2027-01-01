package com.bankflow.fraud.controller;

import com.bankflow.fraud.dto.EvaluateTransferRequest;
import com.bankflow.fraud.dto.FraudEvaluationResponse;
import com.bankflow.fraud.service.FraudEvaluationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/fraud")
public class FraudEvaluationController {

    private final FraudEvaluationService evaluationService;

    public FraudEvaluationController(FraudEvaluationService evaluationService) {
        this.evaluationService = evaluationService;
    }

    @PostMapping("/evaluate")
    public ResponseEntity<FraudEvaluationResponse> evaluate(@Valid @RequestBody EvaluateTransferRequest request) {
        return ResponseEntity.ok(evaluationService.evaluate(request));
    }

    @GetMapping("/evaluations/{id}")
    public ResponseEntity<FraudEvaluationResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(evaluationService.getById(id));
    }

    @GetMapping("/evaluations/account/{accountId}")
    public ResponseEntity<List<FraudEvaluationResponse>> getByAccount(@PathVariable Long accountId) {
        return ResponseEntity.ok(evaluationService.getByAccount(accountId));
    }
}
