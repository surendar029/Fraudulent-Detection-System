package com.bankflow.fraud.model;

import com.bankflow.fraud.model.enums.CustomerType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
        name = "fraud_rules",
        uniqueConstraints = @UniqueConstraint(name = "uk_fraud_rules_code_type", columnNames = {"code", "customer_type"})
)
public class FraudRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String code;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "customer_type", nullable = false, length = 20)
    private CustomerType customerType = CustomerType.NATURAL;

    @Column(nullable = false)
    private boolean enabled;

    @Column(name = "threshold_value", nullable = false, precision = 19, scale = 2)
    private BigDecimal thresholdValue;

    @Column(name = "window_seconds", nullable = false)
    private int windowSeconds;

    @Column(name = "risk_score", nullable = false)
    private int riskScore;

    @Column(nullable = false, length = 255)
    private String description;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    void touch() {
        this.updatedAt = Instant.now();
    }
}
