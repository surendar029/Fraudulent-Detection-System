package com.bankflow.fraud.controller;

import com.bankflow.fraud.dto.FraudRuleResponse;
import com.bankflow.fraud.dto.UpdateRuleRequest;
import com.bankflow.fraud.model.enums.CustomerType;
import com.bankflow.fraud.service.FraudRuleService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/fraud/rules")
public class FraudRuleController {

    private final FraudRuleService ruleService;

    public FraudRuleController(FraudRuleService ruleService) {
        this.ruleService = ruleService;
    }

    @GetMapping
    public ResponseEntity<List<FraudRuleResponse>> listRules() {
        return ResponseEntity.ok(ruleService.listRules());
    }

    @PatchMapping("/{code}")
    public ResponseEntity<FraudRuleResponse> updateRule(
            @PathVariable String code,
            @RequestParam(required = false, defaultValue = "NATURAL") CustomerType customerType,
            @Valid @RequestBody UpdateRuleRequest request
    ) {
        return ResponseEntity.ok(ruleService.updateRule(code, customerType, request));
    }
}
