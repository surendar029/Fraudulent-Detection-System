package com.bankflow.fraud.dto;

import com.bankflow.fraud.model.enums.CustomerType;
import com.bankflow.fraud.model.enums.TransactionType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;

public record EvaluateTransferRequest(
        @NotBlank(message = "Idempotency key is required")
        String idempotencyKey,

        @NotNull(message = "Customer ID is required")
        Long customerId,

        CustomerType customerType,

        Instant userCreatedAt,

        @NotNull(message = "From account ID is required")
        Long fromAccountId,

        @NotNull(message = "To account ID is required")
        Long toAccountId,

        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
        BigDecimal amount,

        @NotBlank(message = "Currency is required")
        String currency,

        @NotNull(message = "Transaction type is required")
        TransactionType transactionType,

        String ipAddress,
        String country,
        String city,
        Double lat,
        Double lon,
        Instant timestamp
) {
}
