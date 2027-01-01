package com.bankflow.fraud.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "ip_blocklist")
public class IpBlocklist {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Exact IP (e.g. 203.0.113.10) or CIDR range (e.g. 198.51.100.0/24). */
    @Column(name = "ip_range", nullable = false, length = 50)
    private String ipRange;

    /** Advisory source such as CERT_IN, I4C, CYBER_POLICE, or INTERNAL. */
    @Column(nullable = false, length = 50)
    private String source;

    @Column(name = "reference_id", length = 100)
    private String referenceId;

    @Column(nullable = false, length = 255)
    private String reason;

    @Builder.Default
    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}
