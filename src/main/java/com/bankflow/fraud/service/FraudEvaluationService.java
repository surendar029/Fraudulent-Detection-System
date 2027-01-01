package com.bankflow.fraud.service;

import com.bankflow.fraud.dto.EvaluateTransferRequest;
import com.bankflow.fraud.dto.FraudEvaluationResponse;

import java.util.List;

public interface FraudEvaluationService {

    FraudEvaluationResponse evaluate(EvaluateTransferRequest request);

    FraudEvaluationResponse getById(Long id);

    List<FraudEvaluationResponse> getByAccount(Long accountId);
}
