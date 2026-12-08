package com.goodtime.backend.service;

import com.goodtime.backend.domain.GoogleAccount;
import com.goodtime.backend.domain.Visitor;
import com.goodtime.backend.dto.AuthDtos;
import com.goodtime.backend.repository.GoogleAccountRepository;
import com.goodtime.backend.repository.VisitorRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    public record SignInResult(Visitor visitor, AuthDtos.SessionResponse session, boolean keepSignedIn) {}

    private final GoogleAccountRepository accounts;
    private final VisitorRepository visitors;
    private final VisitorService visitorService;
    private final GoogleTokenVerifier verifier;
    private final Clock clock;
    private final String googleClientId;

    public AuthService(GoogleAccountRepository accounts, VisitorRepository visitors, VisitorService visitorService,
                       GoogleTokenVerifier verifier, Clock clock,
                       @Value("${goodtime.google-client-id:}") String googleClientId) {
        this.accounts = accounts;
        this.visitors = visitors;
        this.visitorService = visitorService;
        this.verifier = verifier;
        this.clock = clock;
        this.googleClientId = googleClientId == null ? "" : googleClientId.strip();
    }

    @Transactional(readOnly = true)
    public AuthDtos.SessionResponse session(Visitor visitor) {
        AuthDtos.UserSummary user = null;
        if (visitor.googleAccountId() != null) {
            user = accounts.findById(visitor.googleAccountId())
                    .map(account -> new AuthDtos.UserSummary(account.email(), account.displayName(), account.avatarUrl()))
                    .orElse(null);
        }
        boolean enabled = !googleClientId.isEmpty();
        return new AuthDtos.SessionResponse(user != null, enabled, enabled ? googleClientId : null, user);
    }

    @Transactional
    public SignInResult signInWithGoogle(Visitor current, AuthDtos.GoogleSignInRequest request) {
        if (googleClientId.isEmpty()) {
            throw new IllegalArgumentException("Google SSO is not configured yet on the server (set GOOGLE_CLIENT_ID).");
        }
        String accessToken = request == null ? null : request.accessToken();
        String credential = request == null ? null : request.credential();
        GoogleTokenVerifier.VerifiedUser verified;
        if (accessToken != null && !accessToken.isBlank()) {
            verified = verifier.verifyAccessToken(accessToken.strip(), googleClientId);
        } else if (credential != null && !credential.isBlank()) {
            verified = verifier.verifyIdToken(credential.strip(), googleClientId);
        } else {
            throw new IllegalArgumentException("Provide a Google sign-in token.");
        }

        Instant now = clock.instant();
        GoogleAccount account = accounts.findByGoogleSub(verified.sub())
                .map(existing -> {
                    existing.touchLogin(verified.email(), verified.name(), verified.avatarUrl(), now);
                    return existing;
                })
                .orElseGet(() -> accounts.save(new GoogleAccount(
                        verified.sub(), verified.email(), verified.name(), verified.avatarUrl(), now)));

        Visitor lockedCurrent = visitors.lockById(current.id()).orElse(current);
        Optional<Visitor> existingLinked = visitors.findFirstByGoogleAccountIdOrderByCreatedAtAsc(account.id());
        Visitor target;
        if (existingLinked.isPresent()) {
            target = existingLinked.get();
        } else {
            lockedCurrent.linkGoogleAccount(account.id());
            target = visitors.save(lockedCurrent);
        }

        boolean keepSignedIn = request == null || !Boolean.FALSE.equals(request.keepSignedIn());
        var user = new AuthDtos.UserSummary(account.email(), account.displayName(), account.avatarUrl());
        return new SignInResult(target, new AuthDtos.SessionResponse(true, true, googleClientId, user), keepSignedIn);
    }

    @Transactional
    public SignInResult logout() {
        Visitor fresh = visitorService.session(null);
        return new SignInResult(fresh, session(fresh), false);
    }
}
