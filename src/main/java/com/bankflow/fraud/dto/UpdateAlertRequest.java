package com.bankflow.fraud.dto;

import com.bankflow.fraud.model.enums.AlertStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateAlertRequest(
        @NotNull(message = "Status is required")
        AlertStatus status,

        @Size(max = 500, message = "Reviewer note must be at most 500 characters")
        String reviewerNote
) {
}
