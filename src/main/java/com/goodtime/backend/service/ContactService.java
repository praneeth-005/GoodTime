package com.goodtime.backend.service;

import com.goodtime.backend.domain.*;
import com.goodtime.backend.dto.ContactDtos;
import com.goodtime.backend.repository.ContactRepository;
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
        var message = new ContactMessage(request.email().strip(), request.message().strip(), visitor.token(), clock.instant());
        return new ContactDtos.Response(messages.save(message).id());
    }
}
