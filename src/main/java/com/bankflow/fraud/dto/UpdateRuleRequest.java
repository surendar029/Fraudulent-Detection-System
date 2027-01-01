package com.bankflow.fraud.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.math.BigDecimal;

public record UpdateRuleRequest(
        Boolean enabled,

        @DecimalMin(value = "0.00", message = "Threshold value cannot be negative")
        BigDecimal thresholdValue,

        @Min(value = 0, message = "Window seconds cannot be negative")
        Integer windowSeconds,

        @Min(value = 0, message = "Risk score must be between 0 and 100")
        @Max(value = 100, message = "Risk score must be between 0 and 100")
        Integer riskScore
) {
}
