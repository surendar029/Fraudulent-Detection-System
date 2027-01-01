package com.bankflow.fraud.repository;

import com.bankflow.fraud.model.IpBlocklist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface IpBlocklistRepository extends JpaRepository<IpBlocklist, Long> {

    List<IpBlocklist> findAllByOrderByCreatedAtDesc();

    @Query(value = """
            SELECT *
            FROM ip_blocklist b
            WHERE b.active = TRUE
              AND (b.expires_at IS NULL OR b.expires_at > :now)
              AND CAST(:ipAddress AS inet) <<= CAST(b.ip_range AS inet)
            ORDER BY b.created_at DESC
            LIMIT 1
            """, nativeQuery = true)
    Optional<IpBlocklist> findActiveMatch(
            @Param("ipAddress") String ipAddress,
            @Param("now") Instant now
    );
}
