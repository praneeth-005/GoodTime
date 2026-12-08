package com.goodtime.backend.repository;

import com.goodtime.backend.domain.GoogleAccount;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GoogleAccountRepository extends JpaRepository<GoogleAccount, UUID> {
    Optional<GoogleAccount> findByGoogleSub(String googleSub);
}
