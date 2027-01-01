package com.bankflow.fraud.service.impl;

import com.bankflow.fraud.model.IpBlocklist;
import com.bankflow.fraud.model.enums.FraudDecision;
import com.bankflow.fraud.repository.FraudEvaluationRepository;
import com.bankflow.fraud.repository.IpBlocklistRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HardPreCheckServiceTest {

    @Mock
    private IpBlocklistRepository ipBlocklistRepository;
    @Mock
    private FraudEvaluationRepository evaluationRepository;

    private HardPreCheckServiceImpl service;
    private final Instant now = Instant.parse("2027-01-01T06:00:00Z");

    @BeforeEach
    void setUp() {
        service = new HardPreCheckServiceImpl(ipBlocklistRepository, evaluationRepository, 60, 3, 2);
    }

    @Test
    void passesWhenIpNotBlockedAndBelowCircuitBreakerLimits() {
        when(ipBlocklistRepository.findActiveMatch("103.21.244.10", now)).thenReturn(Optional.empty());
        when(evaluationRepository.countByFromAccountIdAndDecisionAndEvaluatedAtAfter(eq(1L), eq(FraudDecision.BLOCK), any()))
                .thenReturn(1L);
        when(evaluationRepository.countByFromAccountIdAndDecisionAndEvaluatedAtAfter(eq(1L), eq(FraudDecision.FLAG), any()))
                .thenReturn(2L);

        var result = service.check(1L, "103.21.244.10", now);

        assertThat(result.blocked()).isFalse();
        assertThat(result.ruleCode()).isNull();
    }

    @Test
    void skipsIpLookupWhenIpIsBlank() {
        when(evaluationRepository.countByFromAccountIdAndDecisionAndEvaluatedAtAfter(eq(1L), eq(FraudDecision.BLOCK), any()))
                .thenReturn(0L);
        when(evaluationRepository.countByFromAccountIdAndDecisionAndEvaluatedAtAfter(eq(1L), eq(FraudDecision.FLAG), any()))
                .thenReturn(0L);

        var result = service.check(1L, "   ", now);

        assertThat(result.blocked()).isFalse();
        verifyNoInteractions(ipBlocklistRepository);
    }

    @Test
    void blocksImmediatelyOnActiveIpBlocklistMatch() {
        var entry = IpBlocklist.builder()
                .ipRange("198.51.100.0/24")
                .source("CERT_IN")
                .referenceId("ADV-2026-412")
                .reason("Known fraud infrastructure")
                .active(true)
                .build();
        when(ipBlocklistRepository.findActiveMatch("198.51.100.42", now)).thenReturn(Optional.of(entry));

        var result = service.check(1L, "198.51.100.42", now);

        assertThat(result.blocked()).isTrue();
        assertThat(result.ruleCode()).isEqualTo("IP_BLOCKLIST");
        assertThat(result.reason()).contains("CERT_IN", "ADV-2026-412", "Known fraud infrastructure");
        verifyNoInteractions(evaluationRepository);
    }

    @Test
    void blocksWhenRecentBlockCountHitsCircuitBreaker() {
        when(ipBlocklistRepository.findActiveMatch("103.21.244.10", now)).thenReturn(Optional.empty());
        when(evaluationRepository.countByFromAccountIdAndDecisionAndEvaluatedAtAfter(eq(1L), eq(FraudDecision.BLOCK), any()))
                .thenReturn(2L);

        var result = service.check(1L, "103.21.244.10", now);

        assertThat(result.blocked()).isTrue();
        assertThat(result.ruleCode()).isEqualTo("CIRCUIT_BREAKER");
        assertThat(result.reason()).contains("2 blocked attempts");
    }

    @Test
    void blocksWhenRecentFlagCountHitsCircuitBreaker() {
        when(ipBlocklistRepository.findActiveMatch("103.21.244.10", now)).thenReturn(Optional.empty());
        when(evaluationRepository.countByFromAccountIdAndDecisionAndEvaluatedAtAfter(eq(1L), eq(FraudDecision.BLOCK), any()))
                .thenReturn(0L);
        when(evaluationRepository.countByFromAccountIdAndDecisionAndEvaluatedAtAfter(eq(1L), eq(FraudDecision.FLAG), any()))
                .thenReturn(3L);

        var result = service.check(1L, "103.21.244.10", now);

        assertThat(result.blocked()).isTrue();
        assertThat(result.ruleCode()).isEqualTo("CIRCUIT_BREAKER");
        assertThat(result.reason()).contains("3 flagged attempts");
    }
}
