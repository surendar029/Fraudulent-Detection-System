package com.bankflow.fraud.service.impl;

import com.bankflow.fraud.dto.FraudAlertResponse;
import com.bankflow.fraud.dto.UpdateAlertRequest;
import com.bankflow.fraud.exception.ResourceNotFoundException;
import com.bankflow.fraud.model.FraudAlert;
import com.bankflow.fraud.model.enums.AlertStatus;
import com.bankflow.fraud.repository.FraudAlertRepository;
import com.bankflow.fraud.service.FraudAlertService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class FraudAlertServiceImpl implements FraudAlertService {

    private final FraudAlertRepository alertRepository;

    public FraudAlertServiceImpl(FraudAlertRepository alertRepository) {
        this.alertRepository = alertRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FraudAlertResponse> listAlerts(AlertStatus status) {
        List<FraudAlert> alerts = status != null
                ? alertRepository.findByStatusOrderByCreatedAtDesc(status)
                : alertRepository.findAllByOrderByCreatedAtDesc();
        return alerts.stream().map(FraudAlertResponse::from).toList();
    }

    @Override
    @Transactional
    public FraudAlertResponse updateAlert(Long alertId, UpdateAlertRequest request) {
        FraudAlert alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("Fraud alert not found"));

        alert.setStatus(request.status());
        if (request.reviewerNote() != null) {
            alert.setReviewerNote(request.reviewerNote().trim());
        }
        if (request.status() == AlertStatus.CONFIRMED_FRAUD || request.status() == AlertStatus.FALSE_POSITIVE) {
            alert.setResolvedAt(Instant.now());
        } else {
            alert.setResolvedAt(null);
        }
        return FraudAlertResponse.from(alertRepository.save(alert));
    }
}
