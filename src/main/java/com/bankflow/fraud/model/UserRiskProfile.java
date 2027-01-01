package com.bankflow.fraud.model;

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
@Table(name = "user_risk_profiles")
public class UserRiskProfile {

    @Id
    @Column(name = "customer_id")
    private Long customerId;

    @Builder.Default
    @Column(name = "tx_count", nullable = false)
    private int txCount = 0;

    @Builder.Default
    @Column(name = "avg_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal avgAmount = BigDecimal.ZERO;

    @Column(name = "last_ip", length = 45)
    private String lastIp;

    @Column(name = "last_country", length = 100)
    private String lastCountry;

    @Column(name = "last_city", length = 100)
    private String lastCity;

    @Column(name = "last_lat")
    private Double lastLat;

    @Column(name = "last_lon")
    private Double lastLon;

    @Column(name = "last_seen_at")
    private Instant lastSeenAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    void touch() {
        this.updatedAt = Instant.now();
    }
}
