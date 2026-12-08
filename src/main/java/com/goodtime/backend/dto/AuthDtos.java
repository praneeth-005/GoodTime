package com.goodtime.backend.dto;

import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {}

    public record GoogleSignInRequest(
            @Size(max = 4096) String accessToken,
            @Size(max = 4096) String credential,
            Boolean keepSignedIn) {}

    public record UserSummary(String email, String name, String avatarUrl) {}

    public record SessionResponse(
            boolean authenticated,
            boolean googleEnabled,
            String googleClientId,
            UserSummary user) {}
}
