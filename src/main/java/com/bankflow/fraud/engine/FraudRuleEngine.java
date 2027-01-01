package com.bankflow.fraud.engine;

import com.bankflow.fraud.dto.EvaluateTransferRequest;
import com.bankflow.fraud.model.FraudRule;
import com.bankflow.fraud.model.enums.FraudDecision;
import com.bankflow.fraud.model.enums.TransactionType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Pure, stateless, thread-safe risk-scoring engine (zero repository/DB dependencies). */
@Component
public class FraudRuleEngine {

    private static final double EARTH_RADIUS_KM = 6371.0;
    private static final BigDecimal ANOMALY_MIN_AMOUNT = new BigDecimal("5000.00");

    private final int flagThreshold;
    private final int blockThreshold;
    private final int minTxCount;
    private final long minAccountAgeDays;

    public FraudRuleEngine(
            @Value("${fraud.thresholds.flag:40}") int flagThreshold,
            @Value("${fraud.thresholds.block:70}") int blockThreshold,
            @Value("${fraud.probation.min-tx-count:5}") int minTxCount,
            @Value("${fraud.probation.min-account-age-days:7}") long minAccountAgeDays
    ) {
        this.flagThreshold = flagThreshold;
        this.blockThreshold = blockThreshold;
        this.minTxCount = minTxCount;
        this.minAccountAgeDays = minAccountAgeDays;
    }

    public RuleEvaluationResult evaluate(
            EvaluateTransferRequest request,
            EvaluationContext ctx,
            List<FraudRule> enabledRules
    ) {
        if (request.transactionType() != TransactionType.TRANSFER) {
            return new RuleEvaluationResult(0, FraudDecision.ALLOW, List.of());
        }

        boolean inProbation = isInProbation(request, ctx);
        boolean baselineReady = ctx.baselineTxCount() >= minTxCount;

        List<String> reasons = new ArrayList<>();
        int totalScore = 0;

        for (FraudRule rule : enabledRules) {
            int score = 0;
            String reason = null;

            switch (rule.getCode()) {
                case "NEW_ACCOUNT_HIGH_AMOUNT" -> {
                    if (inProbation && request.amount().compareTo(rule.getThresholdValue()) > 0) {
                        score = rule.getRiskScore();
                        reason = "New account transfer " + request.amount().toPlainString()
                                + " exceeds probation limit " + rule.getThresholdValue().toPlainString();
                    }
                }
                case "HIGH_AMOUNT" -> {
                    if (request.amount().compareTo(rule.getThresholdValue()) > 0) {
                        score = rule.getRiskScore();
                        reason = "Amount " + request.amount().toPlainString()
                                + " exceeds " + rule.getThresholdValue().toPlainString();
                    }
                }
                case "VELOCITY_1M" -> {
                    long count = ctx.txCount1m() + 1;
                    if (count >= rule.getThresholdValue().longValue()) {
                        score = rule.getRiskScore();
                        reason = count + " transfers in last " + rule.getWindowSeconds() + "s";
                    }
                }
                case "VELOCITY_1H" -> {
                    long count = ctx.txCount1h() + 1;
                    if (count >= rule.getThresholdValue().longValue()) {
                        score = rule.getRiskScore();
                        reason = count + " transfers in last " + rule.getWindowSeconds() + "s";
                    }
                }
                case "DAILY_LIMIT" -> {
                    BigDecimal projected = ctx.amountSum24h().add(request.amount());
                    if (projected.compareTo(rule.getThresholdValue()) > 0) {
                        score = rule.getRiskScore();
                        reason = "24h total " + projected.toPlainString()
                                + " exceeds " + rule.getThresholdValue().toPlainString();
                    }
                }
                case "BENEFICIARY_FAN_OUT" -> {
                    long newDistinct = ctx.distinctNewRecipients24h() + (ctx.knownRecipient() ? 0 : 1);
                    if (newDistinct >= rule.getThresholdValue().longValue()) {
                        score = rule.getRiskScore();
                        reason = newDistinct + " new recipients in last 24h";
                    }
                }
                case "NEW_RECIPIENT" -> {
                    if (!ctx.knownRecipient()) {
                        score = rule.getRiskScore();
                        reason = "First transfer to account " + request.toAccountId();
                    }
                }
                case "AMOUNT_ANOMALY" -> {
                    if (baselineReady
                            && ctx.avgAmount().compareTo(BigDecimal.ZERO) > 0
                            && request.amount().compareTo(ANOMALY_MIN_AMOUNT) >= 0) {
                        BigDecimal limit = ctx.avgAmount().multiply(rule.getThresholdValue());
                        if (request.amount().compareTo(limit) > 0) {
                            score = rule.getRiskScore();
                            reason = "Amount " + request.amount().toPlainString()
                                    + " exceeds " + rule.getThresholdValue().stripTrailingZeros().toPlainString()
                                    + "x avg (" + ctx.avgAmount().toPlainString() + ")";
                        }
                    }
                }
                case "NEW_IP" -> {
                    if (baselineReady && request.ipAddress() != null && !request.ipAddress().isBlank() && !ctx.knownIp()) {
                        score = rule.getRiskScore();
                        reason = "New IP " + request.ipAddress().trim();
                    }
                }
                case "NEW_LOCATION" -> {
                    if (baselineReady && hasText(request.country())) {
                        if (!ctx.knownCountry()) {
                            score = 35;
                            reason = "New country " + request.country().trim();
                        } else if (hasText(request.city()) && !ctx.knownCity()) {
                            score = rule.getRiskScore();
                            reason = "New city " + request.city().trim();
                        }
                    }
                }
                case "IMPOSSIBLE_TRAVEL" -> {
                    if (ctx.baselineTxCount() >= 1
                            && hasCoords(request.lat(), request.lon())
                            && hasCoords(ctx.lastLat(), ctx.lastLon())
                            && ctx.lastSeenAt() != null) {
                        double km = haversineKm(ctx.lastLat(), ctx.lastLon(), request.lat(), request.lon());
                        double hours = Math.max(Duration.between(ctx.lastSeenAt(), ctx.evaluatedAt()).toMillis() / 3_600_000.0, 1.0 / 3600.0);
                        double speedKmh = km / hours;
                        if (km > 50 && speedKmh > rule.getThresholdValue().doubleValue()) {
                            score = rule.getRiskScore();
                            reason = String.format("Impossible travel: %.0f km at %.0f km/h", km, speedKmh);
                        }
                    }
                }
                default -> {
                    // Ignore unknown rules gracefully
                }
            }

            if (score > 0 && reason != null) {
                totalScore += score;
                reasons.add(rule.getCode() + "(+" + score + "): " + reason);
            }
        }

        int capped = Math.min(totalScore, 100);
        return new RuleEvaluationResult(capped, toDecision(capped), reasons);
    }

    private boolean isInProbation(EvaluateTransferRequest request, EvaluationContext ctx) {
        if (ctx.baselineTxCount() < minTxCount) {
            return true;
        }
        if (request.userCreatedAt() != null) {
            return Duration.between(request.userCreatedAt(), ctx.evaluatedAt()).toDays() < minAccountAgeDays;
        }
        return false;
    }

    private FraudDecision toDecision(int score) {
        if (score >= blockThreshold) {
            return FraudDecision.BLOCK;
        }
        if (score >= flagThreshold) {
            return FraudDecision.FLAG;
        }
        return FraudDecision.ALLOW;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private boolean hasCoords(Double lat, Double lon) {
        return lat != null && lon != null;
    }

    static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return EARTH_RADIUS_KM * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    public record RuleEvaluationResult(
            int riskScore,
            FraudDecision decision,
            List<String> reasons
    ) {
    }
}
