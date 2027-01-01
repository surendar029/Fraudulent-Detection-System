package com.bankflow.fraud.service;

import com.bankflow.fraud.dto.FraudRuleResponse;
import com.bankflow.fraud.dto.UpdateRuleRequest;
import com.bankflow.fraud.model.enums.CustomerType;

import java.util.List;

public interface FraudRuleService {

    List<FraudRuleResponse> listRules();

    FraudRuleResponse updateRule(String code, CustomerType customerType, UpdateRuleRequest request);
}
