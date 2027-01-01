package com.bankflow.fraud.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record IpBlocklistRequest(
        @NotBlank(message = "IP or CIDR range is required")
        @Size(max = 50)
        String ipRange,

        @NotBlank(message = "Source is required")
        @Size(max = 50)
        String source,

        @Size(max = 100)
        String referenceId,

        @NotBlank(message = "Reason is required")
        @Size(max = 255)
        String reason,

        Instant expiresAt
) {
}
