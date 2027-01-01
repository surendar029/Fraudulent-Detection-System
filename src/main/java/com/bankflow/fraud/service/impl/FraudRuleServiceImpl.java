package com.bankflow.fraud.service.impl;

import com.bankflow.fraud.dto.FraudRuleResponse;
import com.bankflow.fraud.dto.UpdateRuleRequest;
import com.bankflow.fraud.exception.ResourceNotFoundException;
import com.bankflow.fraud.model.FraudRule;
import com.bankflow.fraud.model.enums.CustomerType;
import com.bankflow.fraud.repository.FraudRuleRepository;
import com.bankflow.fraud.service.FraudRuleService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class FraudRuleServiceImpl implements FraudRuleService {

    private final FraudRuleRepository ruleRepository;

    public FraudRuleServiceImpl(FraudRuleRepository ruleRepository) {
        this.ruleRepository = ruleRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FraudRuleResponse> listRules() {
        return ruleRepository.findAllByOrderByCustomerTypeAscCodeAsc().stream()
                .map(FraudRuleResponse::from)
                .toList();
    }

    @Override
    @Transactional
    public FraudRuleResponse updateRule(String code, CustomerType customerType, UpdateRuleRequest request) {
        CustomerType type = customerType != null ? customerType : CustomerType.NATURAL;
        FraudRule rule = ruleRepository.findByCodeAndCustomerType(code.trim().toUpperCase(), type)
                .orElseThrow(() -> new ResourceNotFoundException("Fraud rule not found: " + code + " (" + type + ")"));

        if (request.enabled() != null) {
            rule.setEnabled(request.enabled());
        }
        if (request.thresholdValue() != null) {
            rule.setThresholdValue(request.thresholdValue());
        }
        if (request.windowSeconds() != null) {
            rule.setWindowSeconds(request.windowSeconds());
        }
        if (request.riskScore() != null) {
            rule.setRiskScore(request.riskScore());
        }
        return FraudRuleResponse.from(ruleRepository.save(rule));
    }
}
