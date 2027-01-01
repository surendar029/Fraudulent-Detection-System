package com.bankflow.fraud.repository;

import com.bankflow.fraud.model.FraudEvaluation;
import com.bankflow.fraud.model.enums.FraudDecision;
import com.bankflow.fraud.model.enums.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface FraudEvaluationRepository extends JpaRepository<FraudEvaluation, Long> {

    Optional<FraudEvaluation> findByIdempotencyKey(String idempotencyKey);

    List<FraudEvaluation> findByFromAccountIdOrderByEvaluatedAtDesc(Long fromAccountId);

    /** Per-customer transaction-scoped advisory lock (auto-released on commit/rollback). */
    @Query(value = "SELECT pg_advisory_xact_lock(:customerId)", nativeQuery = true)
    void lockCustomer(@Param("customerId") Long customerId);

    long countByFromAccountIdAndDecisionAndEvaluatedAtAfter(
            Long fromAccountId,
            FraudDecision decision,
            Instant since
    );

    long countByFromAccountIdAndTransactionTypeAndEvaluatedAtAfter(
            Long fromAccountId,
            TransactionType transactionType,
            Instant since
    );

    @Query("""
            SELECT COALESCE(SUM(e.amount), 0)
            FROM FraudEvaluation e
            WHERE e.fromAccountId = :fromAccountId
              AND e.transactionType = :transactionType
              AND e.decision <> :excludedDecision
              AND e.evaluatedAt >= :since
            """)
    BigDecimal sumAmountSinceExcludingDecision(
            @Param("fromAccountId") Long fromAccountId,
            @Param("transactionType") TransactionType transactionType,
            @Param("excludedDecision") FraudDecision excludedDecision,
            @Param("since") Instant since
    );

    boolean existsByFromAccountIdAndToAccountIdAndTransactionTypeAndDecisionNot(
            Long fromAccountId,
            Long toAccountId,
            TransactionType transactionType,
            FraudDecision excludedDecision
    );

    @Query("""
            SELECT COUNT(DISTINCT e.toAccountId)
            FROM FraudEvaluation e
            WHERE e.fromAccountId = :fromAccountId
              AND e.transactionType = :transactionType
              AND e.decision <> :excludedDecision
              AND e.evaluatedAt >= :since
              AND NOT EXISTS (
                  SELECT 1 FROM FraudEvaluation prev
                  WHERE prev.fromAccountId = :fromAccountId
                    AND prev.toAccountId = e.toAccountId
                    AND prev.transactionType = :transactionType
                    AND prev.decision <> :excludedDecision
                    AND prev.evaluatedAt < :since
              )
            """)
    long countDistinctNewRecipientsSince(
            @Param("fromAccountId") Long fromAccountId,
            @Param("transactionType") TransactionType transactionType,
            @Param("excludedDecision") FraudDecision excludedDecision,
            @Param("since") Instant since
    );

    boolean existsByCustomerIdAndIpAddressAndDecision(
            Long customerId,
            String ipAddress,
            FraudDecision decision
    );

    boolean existsByCustomerIdAndCountryAndDecision(
            Long customerId,
            String country,
            FraudDecision decision
    );

    boolean existsByCustomerIdAndCountryAndCityAndDecision(
            Long customerId,
            String country,
            String city,
            FraudDecision decision
    );
}
