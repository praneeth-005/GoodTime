package com.astralis.backend.repository;

import com.astralis.backend.domain.GoogleAccount;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.time.Instant;

public interface GoogleAccountRepository extends JpaRepository<GoogleAccount, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<GoogleAccount> findByGoogleSub(String googleSub);

    @Modifying
    @Query(value = """
            INSERT INTO google_accounts (id, google_sub, email, display_name, avatar_url, created_at, last_login_at)
            VALUES (:id, :subject, :email, :name, :avatar, :now, :now)
            ON CONFLICT DO NOTHING
            """, nativeQuery = true)
    void insertIfAbsent(@Param("id") UUID id, @Param("subject") String subject, @Param("email") String email,
                        @Param("name") String name, @Param("avatar") String avatar, @Param("now") Instant now);
}
