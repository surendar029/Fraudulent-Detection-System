package com.bankflow.fraud.dto;

public record PreCheckResult(
        boolean blocked,
        String ruleCode,
        String reason
) {
    public static PreCheckResult pass() {
        return new PreCheckResult(false, null, null);
    }

    public static PreCheckResult block(String ruleCode, String reason) {
        return new PreCheckResult(true, ruleCode, reason);
    }
}
