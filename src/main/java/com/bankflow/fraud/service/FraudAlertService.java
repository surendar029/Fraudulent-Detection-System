package com.bankflow.fraud.service;

import com.bankflow.fraud.dto.FraudAlertResponse;
import com.bankflow.fraud.dto.UpdateAlertRequest;
import com.bankflow.fraud.model.enums.AlertStatus;

import java.util.List;

public interface FraudAlertService {

    List<FraudAlertResponse> listAlerts(AlertStatus status);

    FraudAlertResponse updateAlert(Long alertId, UpdateAlertRequest request);
}
