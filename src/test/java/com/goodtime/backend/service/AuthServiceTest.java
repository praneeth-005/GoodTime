package com.goodtime.backend.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.goodtime.backend.domain.GoogleAccount;
import com.goodtime.backend.domain.Visitor;
import com.goodtime.backend.dto.AuthDtos;
import com.goodtime.backend.repository.GoogleAccountRepository;
import com.goodtime.backend.repository.UserProfileRepository;
import com.goodtime.backend.repository.VisitorRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuthServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-08T03:00:00Z");

    @Test
    void signsInWithGoogleAndReusesLinkedVisitorAcrossSessions() {
        var accounts = mock(GoogleAccountRepository.class);
        var visitors = mock(VisitorRepository.class);
        var visitorService = mock(VisitorService.class);
        var verifier = mock(GoogleTokenVerifier.class);
        var service = new AuthService(accounts, visitors, mock(UserProfileRepository.class), visitorService, verifier,
                Clock.fixed(NOW, ZoneOffset.UTC), new GuestProfiles(Clock.fixed(NOW, ZoneOffset.UTC)), "test-client.apps.googleusercontent.com");

        var current = new Visitor("tok1", NOW);
        var existingAccount = new GoogleAccount("sub-123", "user@example.com", "Ananya", "https://pic", NOW);
        when(verifier.verifyAccessToken("acc-tok", "test-client.apps.googleusercontent.com"))
                .thenReturn(new GoogleTokenVerifier.VerifiedUser("sub-123", "user@example.com", "Ananya", "https://pic"));
        when(accounts.findByGoogleSub("sub-123")).thenReturn(Optional.of(existingAccount));
        when(visitors.lockById(current.id())).thenReturn(Optional.of(current));

        var canonicalVisitor = new Visitor("canonical-tok", NOW.minusSeconds(3600));
        canonicalVisitor.linkGoogleAccount(existingAccount.id());
        when(visitors.lockById(canonicalVisitor.id())).thenReturn(Optional.of(canonicalVisitor));
        when(visitors.findFirstByGoogleAccountIdOrderByCreatedAtAsc(existingAccount.id()))
                .thenReturn(Optional.of(canonicalVisitor));

        var result = service.signInWithGoogle(current, new AuthDtos.GoogleSignInRequest("acc-tok", null, true));

        assertThat(result.visitor().token()).isEqualTo("canonical-tok");
        assertThat(result.session().authenticated()).isTrue();
        assertThat(result.session().user().email()).isEqualTo("user@example.com");
        assertThat(result.keepSignedIn()).isTrue();
    }

    @Test
    void rejectsGoogleSignInWhenClientIdIsMissing() {
        var service = new AuthService(mock(GoogleAccountRepository.class), mock(VisitorRepository.class),
                mock(UserProfileRepository.class), mock(VisitorService.class), mock(GoogleTokenVerifier.class),
                Clock.fixed(NOW, ZoneOffset.UTC), new GuestProfiles(Clock.fixed(NOW, ZoneOffset.UTC)), "");

        assertThatThrownBy(() -> service.signInWithGoogle(new Visitor("tok", NOW),
                new AuthDtos.GoogleSignInRequest("acc", null, true)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("GOOGLE_CLIENT_ID");
    }

    @Test
    void logoutRotatesToFreshAnonymousVisitor() {
        var accounts = mock(GoogleAccountRepository.class);
        var visitors = mock(VisitorRepository.class);
        var visitorService = mock(VisitorService.class);
        var fresh = new Visitor("fresh-tok", NOW);
        when(visitorService.session(null)).thenReturn(fresh);

        var service = new AuthService(accounts, visitors, mock(UserProfileRepository.class), visitorService, mock(GoogleTokenVerifier.class),
                Clock.fixed(NOW, ZoneOffset.UTC), new GuestProfiles(Clock.fixed(NOW, ZoneOffset.UTC)), "test-client");

        var result = service.logout();

        assertThat(result.visitor().token()).isEqualTo("fresh-tok");
        assertThat(result.session().authenticated()).isFalse();
        assertThat(result.session().googleEnabled()).isTrue();
        assertThat(UUID.fromString(result.visitor().id().toString())).isEqualTo(fresh.id());
    }
}
