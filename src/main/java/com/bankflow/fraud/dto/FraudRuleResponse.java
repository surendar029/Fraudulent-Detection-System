package com.bankflow.fraud.dto;

import com.bankflow.fraud.model.FraudRule;
import com.bankflow.fraud.model.enums.CustomerType;

import java.math.BigDecimal;
import java.time.Instant;

public record FraudRuleResponse(
        String code,
        CustomerType customerType,
        boolean enabled,
        BigDecimal thresholdValue,
        int windowSeconds,
        int riskScore,
        String description,
        Instant updatedAt
) {
    public static FraudRuleResponse from(FraudRule rule) {
        return new FraudRuleResponse(
                rule.getCode(),
                rule.getCustomerType(),
                rule.isEnabled(),
                rule.getThresholdValue(),
                rule.getWindowSeconds(),
                rule.getRiskScore(),
                rule.getDescription(),
                rule.getUpdatedAt()
        );
    }
}
