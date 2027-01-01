package com.bankflow.fraud.repository;

import com.bankflow.fraud.model.FraudRule;
import com.bankflow.fraud.model.enums.CustomerType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FraudRuleRepository extends JpaRepository<FraudRule, Long> {

    List<FraudRule> findByCustomerTypeAndEnabledTrueOrderByCodeAsc(CustomerType customerType);

    List<FraudRule> findAllByOrderByCustomerTypeAscCodeAsc();

    Optional<FraudRule> findByCodeAndCustomerType(String code, CustomerType customerType);
}
