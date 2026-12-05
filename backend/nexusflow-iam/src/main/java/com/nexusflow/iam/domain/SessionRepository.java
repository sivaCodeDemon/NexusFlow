package com.nexusflow.iam.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SessionRepository extends JpaRepository<Session, UUID> {

    Optional<Session> findByTokenHashAndRevokedAtIsNull(String tokenHash);

    Optional<Session> findByRefreshHashAndRevokedAtIsNull(String refreshHash);

    List<Session> findByUserIdAndRevokedAtIsNull(UUID userId);

    void deleteByExpiresAtBefore(Instant cutoff);
}
