package com.goodtime.backend.repository;

import com.goodtime.backend.domain.ContactMessage;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContactRepository extends JpaRepository<ContactMessage, Long> {}
