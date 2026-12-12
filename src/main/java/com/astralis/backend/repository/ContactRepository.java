package com.astralis.backend.repository;

import com.astralis.backend.domain.ContactMessage;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContactRepository extends JpaRepository<ContactMessage, Long> {}
