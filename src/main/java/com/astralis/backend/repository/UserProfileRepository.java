package com.astralis.backend.repository;

import com.astralis.backend.domain.UserProfile;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserProfileRepository extends JpaRepository<UserProfile, UUID> {
    List<UserProfile> findAllByVisitorIdOrderByCreatedAtAscIdAsc(UUID visitorId);
    Optional<UserProfile> findByIdAndVisitorId(UUID id, UUID visitorId);
}
