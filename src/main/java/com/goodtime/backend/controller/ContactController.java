package com.goodtime.backend.controller;

import static com.goodtime.backend.config.VisitorFilter.ATTRIBUTE;

import com.goodtime.backend.domain.Visitor;
import com.goodtime.backend.dto.ContactDtos;
import com.goodtime.backend.service.ContactService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/contact")
public class ContactController {
    private final ContactService contacts;

    public ContactController(ContactService contacts) { this.contacts = contacts; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ContactDtos.Response create(@RequestAttribute(ATTRIBUTE) Visitor visitor, @Valid @RequestBody ContactDtos.Request request) {
        return contacts.create(visitor, request);
    }
}
