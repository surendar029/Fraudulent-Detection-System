package com.bankflow.fraud.repository;

import com.bankflow.fraud.model.FraudAlert;
import com.bankflow.fraud.model.enums.AlertStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FraudAlertRepository extends JpaRepository<FraudAlert, Long> {

    List<FraudAlert> findAllByOrderByCreatedAtDesc();

    List<FraudAlert> findByStatusOrderByCreatedAtDesc(AlertStatus status);
}
