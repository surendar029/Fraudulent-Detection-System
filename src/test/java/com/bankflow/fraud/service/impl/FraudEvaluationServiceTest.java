package com.bankflow.fraud.service.impl;

import com.bankflow.fraud.dto.EvaluateTransferRequest;
import com.bankflow.fraud.dto.PreCheckResult;
import com.bankflow.fraud.engine.FraudRuleEngine;
import com.bankflow.fraud.model.FraudAlert;
import com.bankflow.fraud.model.FraudEvaluation;
import com.bankflow.fraud.model.UserRiskProfile;
import com.bankflow.fraud.model.enums.CustomerType;
import com.bankflow.fraud.model.enums.FraudDecision;
import com.bankflow.fraud.model.enums.TransactionType;
import com.bankflow.fraud.repository.FraudAlertRepository;
import com.bankflow.fraud.repository.FraudEvaluationRepository;
import com.bankflow.fraud.repository.FraudRuleRepository;
import com.bankflow.fraud.repository.UserRiskProfileRepository;
import com.bankflow.fraud.service.HardPreCheckService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FraudEvaluationServiceTest {

    @Mock
    private FraudEvaluationRepository evaluationRepository;
    @Mock
    private FraudRuleRepository ruleRepository;
    @Mock
    private UserRiskProfileRepository profileRepository;
    @Mock
    private FraudAlertRepository alertRepository;
    @Mock
    private HardPreCheckService hardPreCheckService;
    @Mock
    private FraudRuleEngine ruleEngine;

    @InjectMocks
    private FraudEvaluationServiceImpl service;

    private final Instant now = Instant.parse("2027-01-01T10:00:00Z");

    private EvaluateTransferRequest req(String key, String amount) {
        return new EvaluateTransferRequest(
                key, 1L, CustomerType.NATURAL, now.minusSeconds(30 * 86400L),
                1L, 2L, new BigDecimal(amount), "INR", TransactionType.TRANSFER,
                "103.21.244.10", "IN", "Chennai", 13.08, 80.27, now
        );
    }

    @Test
    void returnsExistingEvaluationOnIdempotentReplay() {
        var existing = FraudEvaluation.builder()
                .id(7L)
                .idempotencyKey("tx-dup")
                .customerId(1L)
                .customerType(CustomerType.NATURAL)
                .fromAccountId(1L)
                .toAccountId(2L)
                .amount(new BigDecimal("500.00"))
                .currency("INR")
                .transactionType(TransactionType.TRANSFER)
                .riskScore(0)
                .decision(FraudDecision.ALLOW)
                .evaluatedAt(now)
                .build();
        when(evaluationRepository.findByIdempotencyKey("tx-dup")).thenReturn(Optional.of(existing));

        var res = service.evaluate(req("tx-dup", "500.00"));

        assertThat(res.evaluationId()).isEqualTo(7L);
        verify(evaluationRepository).lockCustomer(1L);
        verifyNoInteractions(hardPreCheckService, ruleEngine, alertRepository, profileRepository);
    }

    @Test
    void hardPreCheckBlockOpensAlertAndDoesNotUpdateBaseline() {
        when(evaluationRepository.findByIdempotencyKey("tx-ip-bad")).thenReturn(Optional.empty());
        when(hardPreCheckService.check(1L, "103.21.244.10", now))
                .thenReturn(PreCheckResult.block("IP_BLOCKLIST", "Blocked by CERT_IN"));
        when(profileRepository.findById(1L)).thenReturn(Optional.empty());
        when(evaluationRepository.save(any(FraudEvaluation.class))).thenAnswer(inv -> {
            FraudEvaluation e = inv.getArgument(0);
            e.setId(42L);
            return e;
        });

        var res = service.evaluate(req("tx-ip-bad", "500.00"));

        assertThat(res.decision()).isEqualTo(FraudDecision.BLOCK);
        assertThat(res.riskScore()).isEqualTo(100);
        assertThat(res.reasons()).contains("IP_BLOCKLIST", "CERT_IN");
        verifyNoInteractions(ruleEngine);
        verify(alertRepository, times(1)).save(any(FraudAlert.class));
        verify(profileRepository, never()).save(any());
    }

    @Test
    void allowTransferUpdatesUserBaselineRunningAverage() {
        var existingProfile = UserRiskProfile.builder()
                .customerId(1L)
                .txCount(2)
                .avgAmount(new BigDecimal("1000.00"))
                .build();
        when(evaluationRepository.findByIdempotencyKey("tx-ok")).thenReturn(Optional.empty());
        when(hardPreCheckService.check(1L, "103.21.244.10", now)).thenReturn(PreCheckResult.pass());
        when(profileRepository.findById(1L)).thenReturn(Optional.of(existingProfile));
        when(ruleRepository.findByCustomerTypeAndEnabledTrueOrderByCodeAsc(CustomerType.NATURAL)).thenReturn(List.of());
        when(ruleEngine.evaluate(any(), any(), any()))
                .thenReturn(new FraudRuleEngine.RuleEvaluationResult(0, FraudDecision.ALLOW, List.of()));
        when(evaluationRepository.save(any(FraudEvaluation.class))).thenAnswer(inv -> {
            FraudEvaluation e = inv.getArgument(0);
            e.setId(50L);
            return e;
        });

        var res = service.evaluate(req("tx-ok", "4000.00"));

        assertThat(res.decision()).isEqualTo(FraudDecision.ALLOW);
        verify(alertRepository, never()).save(any());
        var captor = ArgumentCaptor.forClass(UserRiskProfile.class);
        verify(profileRepository).save(captor.capture());
        assertThat(captor.getValue().getTxCount()).isEqualTo(3);
        assertThat(captor.getValue().getAvgAmount()).isEqualByComparingTo("2000.00");
        assertThat(captor.getValue().getLastCity()).isEqualTo("Chennai");
    }
}
