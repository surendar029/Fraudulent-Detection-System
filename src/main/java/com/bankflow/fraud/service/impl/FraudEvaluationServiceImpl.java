package com.bankflow.fraud.service.impl;

import com.bankflow.fraud.dto.EvaluateTransferRequest;
import com.bankflow.fraud.dto.FraudEvaluationResponse;
import com.bankflow.fraud.dto.PreCheckResult;
import com.bankflow.fraud.engine.EvaluationContext;
import com.bankflow.fraud.engine.FraudRuleEngine;
import com.bankflow.fraud.exception.ResourceNotFoundException;
import com.bankflow.fraud.model.FraudAlert;
import com.bankflow.fraud.model.FraudEvaluation;
import com.bankflow.fraud.model.FraudRule;
import com.bankflow.fraud.model.UserRiskProfile;
import com.bankflow.fraud.model.enums.AlertStatus;
import com.bankflow.fraud.model.enums.CustomerType;
import com.bankflow.fraud.model.enums.FraudDecision;
import com.bankflow.fraud.model.enums.TransactionType;
import com.bankflow.fraud.repository.FraudAlertRepository;
import com.bankflow.fraud.repository.FraudEvaluationRepository;
import com.bankflow.fraud.repository.FraudRuleRepository;
import com.bankflow.fraud.repository.UserRiskProfileRepository;
import com.bankflow.fraud.service.FraudEvaluationService;
import com.bankflow.fraud.service.HardPreCheckService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class FraudEvaluationServiceImpl implements FraudEvaluationService {

    private final FraudEvaluationRepository evaluationRepository;
    private final FraudRuleRepository ruleRepository;
    private final UserRiskProfileRepository profileRepository;
    private final FraudAlertRepository alertRepository;
    private final HardPreCheckService hardPreCheckService;
    private final FraudRuleEngine ruleEngine;

    public FraudEvaluationServiceImpl(
            FraudEvaluationRepository evaluationRepository,
            FraudRuleRepository ruleRepository,
            UserRiskProfileRepository profileRepository,
            FraudAlertRepository alertRepository,
            HardPreCheckService hardPreCheckService,
            FraudRuleEngine ruleEngine
    ) {
        this.evaluationRepository = evaluationRepository;
        this.ruleRepository = ruleRepository;
        this.profileRepository = profileRepository;
        this.alertRepository = alertRepository;
        this.hardPreCheckService = hardPreCheckService;
        this.ruleEngine = ruleEngine;
    }

    @Override
    @Transactional
    public FraudEvaluationResponse evaluate(EvaluateTransferRequest request) {
        // Serialize concurrent evaluations for the same customer (prevents velocity & baseline races)
        evaluationRepository.lockCustomer(request.customerId());

        String idempotencyKey = request.idempotencyKey().trim();
        Optional<FraudEvaluation> existing = evaluationRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return FraudEvaluationResponse.from(existing.get());
        }

        Instant evaluatedAt = request.timestamp() != null ? request.timestamp() : Instant.now();
        CustomerType customerType = request.customerType() != null ? request.customerType() : CustomerType.NATURAL;
        String ip = trimToNull(request.ipAddress());
        String country = trimToNull(request.country());
        String city = trimToNull(request.city());

        // Stage 1: Hard Pre-Checks (short-circuit on blocklist or circuit breaker)
        PreCheckResult preCheck = hardPreCheckService.check(request.fromAccountId(), ip, evaluatedAt);
        int riskScore;
        FraudDecision decision;
        String reasons;

        UserRiskProfile profile = profileRepository.findById(request.customerId()).orElse(null);

        if (preCheck.blocked()) {
            riskScore = 100;
            decision = FraudDecision.BLOCK;
            reasons = preCheck.ruleCode() + ": " + preCheck.reason();
        } else {
            // Stage 2: Load read-only context, then run pure FraudRuleEngine
            EvaluationContext ctx = loadContext(request, profile, ip, country, city, evaluatedAt);
            List<FraudRule> enabledRules = ruleRepository.findByCustomerTypeAndEnabledTrueOrderByCodeAsc(customerType);
            FraudRuleEngine.RuleEvaluationResult result = ruleEngine.evaluate(request, ctx, enabledRules);
            riskScore = result.riskScore();
            decision = result.decision();
            reasons = result.reasons().isEmpty() ? null : String.join("; ", result.reasons());
        }

        FraudEvaluation saved = evaluationRepository.save(FraudEvaluation.builder()
                .idempotencyKey(idempotencyKey)
                .customerId(request.customerId())
                .customerType(customerType)
                .userCreatedAt(request.userCreatedAt())
                .fromAccountId(request.fromAccountId())
                .toAccountId(request.toAccountId())
                .amount(request.amount())
                .currency(request.currency().trim().toUpperCase())
                .transactionType(request.transactionType())
                .ipAddress(ip)
                .country(country)
                .city(city)
                .lat(request.lat())
                .lon(request.lon())
                .riskScore(riskScore)
                .decision(decision)
                .reasons(reasons)
                .evaluatedAt(evaluatedAt)
                .build());

        if (decision == FraudDecision.FLAG || decision == FraudDecision.BLOCK) {
            alertRepository.save(FraudAlert.builder()
                    .evaluation(saved)
                    .status(AlertStatus.OPEN)
                    .build());
        } else if (request.transactionType() == TransactionType.TRANSFER) {
            // Anti-poisoning: only update baseline from clean ALLOW transfers
            updateBaseline(profile, request, ip, country, city, evaluatedAt);
        }

        return FraudEvaluationResponse.from(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public FraudEvaluationResponse getById(Long id) {
        FraudEvaluation evaluation = evaluationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Fraud evaluation not found"));
        return FraudEvaluationResponse.from(evaluation);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FraudEvaluationResponse> getByAccount(Long accountId) {
        return evaluationRepository.findByFromAccountIdOrderByEvaluatedAtDesc(accountId).stream()
                .map(FraudEvaluationResponse::from)
                .toList();
    }

    private EvaluationContext loadContext(
            EvaluateTransferRequest request,
            UserRiskProfile profile,
            String ip,
            String country,
            String city,
            Instant evaluatedAt
    ) {
        Long fromId = request.fromAccountId();
        Long customerId = request.customerId();

        long count1m = evaluationRepository.countByFromAccountIdAndTransactionTypeAndEvaluatedAtAfter(
                fromId, TransactionType.TRANSFER, evaluatedAt.minusSeconds(60));
        long count1h = evaluationRepository.countByFromAccountIdAndTransactionTypeAndEvaluatedAtAfter(
                fromId, TransactionType.TRANSFER, evaluatedAt.minusSeconds(3600));
        BigDecimal sum24h = evaluationRepository.sumAmountSinceExcludingDecision(
                fromId, TransactionType.TRANSFER, FraudDecision.BLOCK, evaluatedAt.minusSeconds(86400));
        long newRecipients24h = evaluationRepository.countDistinctNewRecipientsSince(
                fromId, TransactionType.TRANSFER, FraudDecision.BLOCK, evaluatedAt.minusSeconds(86400));
        boolean knownRecipient = evaluationRepository.existsByFromAccountIdAndToAccountIdAndTransactionTypeAndDecisionNot(
                fromId, request.toAccountId(), TransactionType.TRANSFER, FraudDecision.BLOCK);

        boolean knownIp = ip != null && evaluationRepository.existsByCustomerIdAndIpAddressAndDecision(
                customerId, ip, FraudDecision.ALLOW);
        boolean knownCountry = country != null && evaluationRepository.existsByCustomerIdAndCountryAndDecision(
                customerId, country, FraudDecision.ALLOW);
        boolean knownCity = country != null && city != null
                && evaluationRepository.existsByCustomerIdAndCountryAndCityAndDecision(
                        customerId, country, city, FraudDecision.ALLOW);

        return new EvaluationContext(
                count1m,
                count1h,
                sum24h,
                newRecipients24h,
                knownRecipient,
                profile != null ? profile.getTxCount() : 0,
                profile != null ? profile.getAvgAmount() : BigDecimal.ZERO,
                knownIp,
                knownCountry,
                knownCity,
                profile != null ? profile.getLastLat() : null,
                profile != null ? profile.getLastLon() : null,
                profile != null ? profile.getLastSeenAt() : null,
                evaluatedAt
        );
    }

    private void updateBaseline(
            UserRiskProfile existing,
            EvaluateTransferRequest request,
            String ip,
            String country,
            String city,
            Instant evaluatedAt
    ) {
        UserRiskProfile profile = existing != null
                ? existing
                : UserRiskProfile.builder().customerId(request.customerId()).build();

        int prevCount = profile.getTxCount();
        BigDecimal prevTotal = profile.getAvgAmount().multiply(BigDecimal.valueOf(prevCount));
        int newCount = prevCount + 1;
        BigDecimal newAvg = prevTotal.add(request.amount())
                .divide(BigDecimal.valueOf(newCount), 2, RoundingMode.HALF_UP);

        profile.setTxCount(newCount);
        profile.setAvgAmount(newAvg);
        if (ip != null) {
            profile.setLastIp(ip);
        }
        if (country != null) {
            profile.setLastCountry(country);
        }
        if (city != null) {
            profile.setLastCity(city);
        }
        if (request.lat() != null && request.lon() != null) {
            profile.setLastLat(request.lat());
            profile.setLastLon(request.lon());
        }
        profile.setLastSeenAt(evaluatedAt);
        profileRepository.save(profile);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
