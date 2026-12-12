package com.astralis.backend.dto;

import jakarta.validation.constraints.*;

public final class ContactDtos {
    private ContactDtos() {}

    public record Request(@NotBlank @Email @Size(max = 255) String email,
                          @NotBlank @Size(max = 5000) String message) {}
    public record Response(Long id) {}
}
