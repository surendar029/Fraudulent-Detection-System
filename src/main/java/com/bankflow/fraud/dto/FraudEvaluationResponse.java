package com.bankflow.fraud.dto;

import com.bankflow.fraud.model.FraudEvaluation;
import com.bankflow.fraud.model.enums.CustomerType;
import com.bankflow.fraud.model.enums.FraudDecision;
import com.bankflow.fraud.model.enums.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;

public record FraudEvaluationResponse(
        Long evaluationId,
        String idempotencyKey,
        Long customerId,
        CustomerType customerType,
        Long fromAccountId,
        Long toAccountId,
        BigDecimal amount,
        String currency,
        TransactionType transactionType,
        String ipAddress,
        String country,
        String city,
        int riskScore,
        FraudDecision decision,
        String reasons,
        Instant evaluatedAt
) {
    public static FraudEvaluationResponse from(FraudEvaluation e) {
        return new FraudEvaluationResponse(
                e.getId(),
                e.getIdempotencyKey(),
                e.getCustomerId(),
                e.getCustomerType(),
                e.getFromAccountId(),
                e.getToAccountId(),
                e.getAmount(),
                e.getCurrency(),
                e.getTransactionType(),
                e.getIpAddress(),
                e.getCountry(),
                e.getCity(),
                e.getRiskScore(),
                e.getDecision(),
                e.getReasons(),
                e.getEvaluatedAt()
        );
    }
}
