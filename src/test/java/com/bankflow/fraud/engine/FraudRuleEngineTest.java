package com.bankflow.fraud.engine;

import com.bankflow.fraud.dto.EvaluateTransferRequest;
import com.bankflow.fraud.model.FraudRule;
import com.bankflow.fraud.model.enums.CustomerType;
import com.bankflow.fraud.model.enums.FraudDecision;
import com.bankflow.fraud.model.enums.TransactionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FraudRuleEngineTest {

    private FraudRuleEngine engine;
    private List<FraudRule> rules;
    private final Instant now = Instant.parse("2027-01-01T10:00:00Z");

    @BeforeEach
    void setUp() {
        engine = new FraudRuleEngine(40, 70, 5, 7);
        rules = List.of(
                rule("NEW_ACCOUNT_HIGH_AMOUNT", "10000.00", 0, 40),
                rule("HIGH_AMOUNT", "50000.00", 0, 40),
                rule("VELOCITY_1M", "3.00", 60, 40),
                rule("VELOCITY_1H", "10.00", 3600, 40),
                rule("DAILY_LIMIT", "100000.00", 86400, 40),
                rule("BENEFICIARY_FAN_OUT", "5.00", 86400, 45),
                rule("NEW_RECIPIENT", "0.00", 0, 15),
                rule("AMOUNT_ANOMALY", "3.00", 0, 35),
                rule("NEW_IP", "0.00", 0, 15),
                rule("NEW_LOCATION", "0.00", 0, 20),
                rule("IMPOSSIBLE_TRAVEL", "900.00", 0, 50)
        );
    }

    private FraudRule rule(String code, String threshold, int window, int score) {
        return FraudRule.builder()
                .code(code)
                .customerType(CustomerType.NATURAL)
                .enabled(true)
                .thresholdValue(new BigDecimal(threshold))
                .windowSeconds(window)
                .riskScore(score)
                .description(code)
                .build();
    }

    private EvaluateTransferRequest req(String amount, Instant userCreatedAt, String ip, String country, String city, Double lat, Double lon) {
        return new EvaluateTransferRequest(
                "tx-1", 1L, CustomerType.NATURAL, userCreatedAt,
                1L, 2L, new BigDecimal(amount), "INR", TransactionType.TRANSFER,
                ip, country, city, lat, lon, now
        );
    }

    @Test
    void brandNewAccountFirstSmallTransferDoesNotTriggerBaselineRules() {
        var ctx = new EvaluationContext(0, 0, BigDecimal.ZERO, 0, false, 0, BigDecimal.ZERO, false, false, false, null, null, null, now);

        var result = engine.evaluate(req("500.00", now.minusSeconds(3600), "103.21.244.10", "IN", "Chennai", 13.08, 80.27), ctx, rules);

        assertThat(result.riskScore()).isEqualTo(15);
        assertThat(result.decision()).isEqualTo(FraudDecision.ALLOW);
        assertThat(result.reasons()).hasSize(1);
        assertThat(result.reasons().get(0)).startsWith("NEW_RECIPIENT");
    }

    @Test
    void brandNewAccountTriggersProbationLimitAbove10k() {
        var ctx = new EvaluationContext(0, 0, BigDecimal.ZERO, 0, false, 0, BigDecimal.ZERO, false, false, false, null, null, null, now);

        var result = engine.evaluate(req("15000.00", now.minusSeconds(3600), "103.21.244.10", "IN", "Chennai", 13.08, 80.27), ctx, rules);

        assertThat(result.riskScore()).isEqualTo(55);
        assertThat(result.decision()).isEqualTo(FraudDecision.FLAG);
        assertThat(result.reasons()).anyMatch(r -> r.startsWith("NEW_ACCOUNT_HIGH_AMOUNT"));
    }

    @Test
    void catchesLowAndSlowVelocityAndFanOut() {
        var ctx = new EvaluationContext(0, 9, new BigDecimal("50000.00"), 4, false, 10, new BigDecimal("2000.00"), true, true, true, 13.08, 80.27, now.minusSeconds(600), now);

        var result = engine.evaluate(req("2000.00", now.minusSeconds(30 * 86400L), "103.21.244.10", "IN", "Chennai", 13.08, 80.27), ctx, rules);

        assertThat(result.riskScore()).isEqualTo(100);
        assertThat(result.decision()).isEqualTo(FraudDecision.BLOCK);
        assertThat(result.reasons()).anyMatch(r -> r.startsWith("VELOCITY_1H"));
        assertThat(result.reasons()).anyMatch(r -> r.startsWith("BENEFICIARY_FAN_OUT"));
    }

    @Test
    void catchesOldIpWithNewLocationAndImpossibleTravel() {
        // Chennai -> Mumbai (~1030 km) in 5 minutes
        var ctx = new EvaluationContext(0, 1, new BigDecimal("500.00"), 0, true, 10, new BigDecimal("1000.00"), true, true, false, 13.0827, 80.2707, now.minusSeconds(300), now);

        var result = engine.evaluate(req("1000.00", now.minusSeconds(30 * 86400L), "103.21.244.10", "IN", "Mumbai", 19.0760, 72.8777), ctx, rules);

        assertThat(result.riskScore()).isEqualTo(70);
        assertThat(result.decision()).isEqualTo(FraudDecision.BLOCK);
        assertThat(result.reasons()).anyMatch(r -> r.startsWith("NEW_LOCATION"));
        assertThat(result.reasons()).anyMatch(r -> r.startsWith("IMPOSSIBLE_TRAVEL"));
        assertThat(result.reasons()).noneMatch(r -> r.startsWith("NEW_IP"));
    }

    @Test
    void catchesAmountAnomalyForEstablishedUser() {
        var ctx = new EvaluationContext(0, 0, BigDecimal.ZERO, 0, true, 10, new BigDecimal("2000.00"), true, true, true, 13.08, 80.27, now.minusSeconds(7200), now);

        var result = engine.evaluate(req("10000.00", now.minusSeconds(30 * 86400L), "103.21.244.10", "IN", "Chennai", 13.08, 80.27), ctx, rules);

        assertThat(result.riskScore()).isEqualTo(35);
        assertThat(result.decision()).isEqualTo(FraudDecision.ALLOW);
        assertThat(result.reasons()).anyMatch(r -> r.startsWith("AMOUNT_ANOMALY"));
    }
}
