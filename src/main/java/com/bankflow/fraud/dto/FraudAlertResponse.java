package com.bankflow.fraud.dto;

import com.bankflow.fraud.model.FraudAlert;
import com.bankflow.fraud.model.enums.AlertStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record FraudAlertResponse(
        Long id,
        Long evaluationId,
        Long customerId,
        Long fromAccountId,
        Long toAccountId,
        BigDecimal amount,
        int riskScore,
        String decision,
        String reasons,
        AlertStatus status,
        String reviewerNote,
        Instant createdAt,
        Instant resolvedAt
) {
    public static FraudAlertResponse from(FraudAlert alert) {
        var e = alert.getEvaluation();
        return new FraudAlertResponse(
                alert.getId(),
                e.getId(),
                e.getCustomerId(),
                e.getFromAccountId(),
                e.getToAccountId(),
                e.getAmount(),
                e.getRiskScore(),
                e.getDecision().name(),
                e.getReasons(),
                alert.getStatus(),
                alert.getReviewerNote(),
                alert.getCreatedAt(),
                alert.getResolvedAt()
        );
    }
}
