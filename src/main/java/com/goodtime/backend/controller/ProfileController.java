package com.goodtime.backend.controller;

import static com.goodtime.backend.config.VisitorFilter.ATTRIBUTE;

import com.goodtime.backend.domain.Visitor;
import com.goodtime.backend.dto.ProfileDtos;
import com.goodtime.backend.service.ProfileService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/profiles")
public class ProfileController {
    private final ProfileService profiles;

    public ProfileController(ProfileService profiles) { this.profiles = profiles; }

    @GetMapping
    ProfileDtos.ListResponse list(@RequestAttribute(ATTRIBUTE) Visitor visitor) { return profiles.list(visitor); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ProfileDtos.Response create(@RequestAttribute(ATTRIBUTE) Visitor visitor, @Valid @RequestBody ProfileDtos.Request body) {
        return profiles.create(visitor, body);
    }

    @PutMapping("/{id}")
    ProfileDtos.Response update(@RequestAttribute(ATTRIBUTE) Visitor visitor, @PathVariable UUID id,
                                @Valid @RequestBody ProfileDtos.Request body) { return profiles.update(visitor, id, body); }

    @PostMapping("/{id}/activate")
    ProfileDtos.Activation activate(@RequestAttribute(ATTRIBUTE) Visitor visitor, @PathVariable UUID id) {
        return profiles.activate(visitor, id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@RequestAttribute(ATTRIBUTE) Visitor visitor, @PathVariable UUID id) { profiles.delete(visitor, id); }
}
