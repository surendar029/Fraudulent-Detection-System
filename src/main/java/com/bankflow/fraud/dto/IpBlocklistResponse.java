package com.bankflow.fraud.dto;

import com.bankflow.fraud.model.IpBlocklist;

import java.time.Instant;

public record IpBlocklistResponse(
        Long id,
        String ipRange,
        String source,
        String referenceId,
        String reason,
        boolean active,
        Instant expiresAt,
        Instant createdAt
) {
    public static IpBlocklistResponse from(IpBlocklist b) {
        return new IpBlocklistResponse(
                b.getId(),
                b.getIpRange(),
                b.getSource(),
                b.getReferenceId(),
                b.getReason(),
                b.isActive(),
                b.getExpiresAt(),
                b.getCreatedAt()
        );
    }
}
