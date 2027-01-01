package com.bankflow.fraud.engine;

import java.math.BigDecimal;
import java.time.Instant;

/** Pre-loaded read-only snapshot passed into the pure FraudRuleEngine (zero DB calls inside engine). */
public record EvaluationContext(
        long txCount1m,
        long txCount1h,
        BigDecimal amountSum24h,
        long distinctNewRecipients24h,
        boolean knownRecipient,
        int baselineTxCount,
        BigDecimal avgAmount,
        boolean knownIp,
        boolean knownCountry,
        boolean knownCity,
        Double lastLat,
        Double lastLon,
        Instant lastSeenAt,
        Instant evaluatedAt
) {
}
