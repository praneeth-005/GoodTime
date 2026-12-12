package com.astralis.backend.service;

import com.astralis.backend.domain.*;
import com.astralis.backend.dto.ContactDtos;
import com.astralis.backend.repository.ContactRepository;
import java.time.Clock;
import org.springframework.stereotype.Service;

@Service
public class ContactService {
    private final ContactRepository messages;
    private final Clock clock;

    public ContactService(ContactRepository messages, Clock clock) {
        this.messages = messages;
        this.clock = clock;
    }

    public ContactDtos.Response create(Visitor visitor, ContactDtos.Request request) {
        var message = new ContactMessage(request.email().strip(), request.message().strip(), visitor.id(), clock.instant());
        return new ContactDtos.Response(messages.save(message).id());
    }
}
