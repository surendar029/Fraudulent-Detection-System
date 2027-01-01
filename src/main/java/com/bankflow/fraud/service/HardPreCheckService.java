package com.bankflow.fraud.service;

import com.bankflow.fraud.dto.PreCheckResult;

import java.time.Instant;

public interface HardPreCheckService {

    PreCheckResult check(Long fromAccountId, String ipAddress, Instant evaluatedAt);
}
