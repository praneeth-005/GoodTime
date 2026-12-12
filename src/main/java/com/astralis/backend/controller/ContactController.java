package com.astralis.backend.controller;

import static com.astralis.backend.config.VisitorFilter.ATTRIBUTE;

import com.astralis.backend.domain.Visitor;
import com.astralis.backend.dto.ContactDtos;
import com.astralis.backend.service.ContactService;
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
