package com.bankflow.fraud.service.impl;

import com.bankflow.fraud.dto.PreCheckResult;
import com.bankflow.fraud.model.IpBlocklist;
import com.bankflow.fraud.model.enums.FraudDecision;
import com.bankflow.fraud.repository.FraudEvaluationRepository;
import com.bankflow.fraud.repository.IpBlocklistRepository;
import com.bankflow.fraud.service.HardPreCheckService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class HardPreCheckServiceImpl implements HardPreCheckService {

    private static final Pattern IP_PATTERN = Pattern.compile(
            "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$"
                    + "|^[0-9a-fA-F:]+$"
    );

    private final IpBlocklistRepository ipBlocklistRepository;
    private final FraudEvaluationRepository evaluationRepository;
    private final long windowMinutes;
    private final long maxFlags;
    private final long maxBlocks;

    public HardPreCheckServiceImpl(
            IpBlocklistRepository ipBlocklistRepository,
            FraudEvaluationRepository evaluationRepository,
            @Value("${fraud.circuit-breaker.window-minutes:60}") long windowMinutes,
            @Value("${fraud.circuit-breaker.max-flags:3}") long maxFlags,
            @Value("${fraud.circuit-breaker.max-blocks:2}") long maxBlocks
    ) {
        this.ipBlocklistRepository = ipBlocklistRepository;
        this.evaluationRepository = evaluationRepository;
        this.windowMinutes = windowMinutes;
        this.maxFlags = maxFlags;
        this.maxBlocks = maxBlocks;
    }

    @Override
    @Transactional(readOnly = true)
    public PreCheckResult check(Long fromAccountId, String ipAddress, Instant evaluatedAt) {
        Instant now = evaluatedAt != null ? evaluatedAt : Instant.now();

        // 1. Government / internal IP blocklist (exact IP or CIDR)
        PreCheckResult ipCheck = checkIpBlocklist(ipAddress, now);
        if (ipCheck.blocked()) {
            return ipCheck;
        }

        // 2. Account circuit breaker (auto-freeze cooldown on repeated FLAG/BLOCK)
        PreCheckResult breakerCheck = checkCircuitBreaker(fromAccountId, now);
        if (breakerCheck.blocked()) {
            return breakerCheck;
        }

        return PreCheckResult.pass();
    }

    private PreCheckResult checkIpBlocklist(String ipAddress, Instant now) {
        if (ipAddress == null || ipAddress.isBlank()) {
            return PreCheckResult.pass();
        }
        String trimmedIp = ipAddress.trim();
        if (!IP_PATTERN.matcher(trimmedIp).matches()) {
            return PreCheckResult.pass();
        }

        Optional<IpBlocklist> match = ipBlocklistRepository.findActiveMatch(trimmedIp, now);
        if (match.isEmpty()) {
            return PreCheckResult.pass();
        }

        IpBlocklist entry = match.get();
        String ref = (entry.getReferenceId() != null && !entry.getReferenceId().isBlank())
                ? " (" + entry.getReferenceId() + ")"
                : "";
        return PreCheckResult.block(
                "IP_BLOCKLIST",
                "IP " + trimmedIp + " blocked by " + entry.getSource() + ref + ": " + entry.getReason()
        );
    }

    private PreCheckResult checkCircuitBreaker(Long fromAccountId, Instant now) {
        Instant since = now.minusSeconds(windowMinutes * 60);

        long recentBlocks = evaluationRepository.countByFromAccountIdAndDecisionAndEvaluatedAtAfter(
                fromAccountId, FraudDecision.BLOCK, since
        );
        if (recentBlocks >= maxBlocks) {
            return PreCheckResult.block(
                    "CIRCUIT_BREAKER",
                    "Account paused: " + recentBlocks + " blocked attempts in the last " + windowMinutes + " minutes"
            );
        }

        long recentFlags = evaluationRepository.countByFromAccountIdAndDecisionAndEvaluatedAtAfter(
                fromAccountId, FraudDecision.FLAG, since
        );
        if (recentFlags >= maxFlags) {
            return PreCheckResult.block(
                    "CIRCUIT_BREAKER",
                    "Account paused: " + recentFlags + " flagged attempts in the last " + windowMinutes + " minutes"
            );
        }

        return PreCheckResult.pass();
    }
}
