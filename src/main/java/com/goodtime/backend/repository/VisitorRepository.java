package com.goodtime.backend.repository;

import com.goodtime.backend.domain.Visitor;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface VisitorRepository extends JpaRepository<Visitor, UUID> {
    Optional<Visitor> findByToken(String token);
    Optional<Visitor> findFirstByGoogleAccountIdOrderByCreatedAtAsc(UUID googleAccountId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Visitor v where v.id = :id")
    Optional<Visitor> lockById(@Param("id") UUID id);

    @Modifying
    @Query("update Visitor v set v.lastSeenAt = :now where v.id = :id and v.lastSeenAt < :threshold")
    int touch(@Param("id") UUID id, @Param("now") Instant now, @Param("threshold") Instant threshold);
}
