package com.bankflow.fraud.repository;

import com.bankflow.fraud.model.UserRiskProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRiskProfileRepository extends JpaRepository<UserRiskProfile, Long> {
}
