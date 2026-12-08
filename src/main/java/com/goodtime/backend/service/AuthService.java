package com.goodtime.backend.service;

import com.goodtime.backend.domain.Visitor;
import com.goodtime.backend.dto.AuthDtos;
import com.goodtime.backend.repository.GoogleAccountRepository;
import com.goodtime.backend.repository.UserProfileRepository;
import com.goodtime.backend.repository.VisitorRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class AuthService {
    public record SignInResult(Visitor visitor, AuthDtos.SessionResponse session, boolean keepSignedIn) {}

    private final GoogleAccountRepository accounts;
    private final VisitorRepository visitors;
    private final UserProfileRepository profiles;
    private final VisitorService visitorService;
    private final GoogleTokenVerifier verifier;
    private final Clock clock;
    private final String googleClientId;
    private final GuestProfiles guests;

    public AuthService(GoogleAccountRepository accounts, VisitorRepository visitors, UserProfileRepository profiles, VisitorService visitorService,
                       GoogleTokenVerifier verifier, Clock clock, GuestProfiles guests,
                       @Value("${goodtime.google-client-id:}") String googleClientId) {
        this.accounts = accounts;
        this.visitors = visitors;
        this.profiles = profiles;
        this.visitorService = visitorService;
        this.verifier = verifier;
        this.clock = clock;
        this.guests = guests;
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
        var account = accounts.findByGoogleSub(verified.sub()).orElseGet(() -> {
            accounts.insertIfAbsent(UUID.randomUUID(), verified.sub(), verified.email(), verified.name(), verified.avatarUrl(), now);
            return accounts.findByGoogleSub(verified.sub()).orElseThrow();
        });
        account.touchLogin(verified.email(), verified.name(), verified.avatarUrl(), now);

        Optional<Visitor> existingLinked = visitors.findFirstByGoogleAccountIdOrderByCreatedAtAsc(account.id());
        Visitor target;
        if (existingLinked.isPresent()) {
            target = existingLinked.get();
            if (current.googleAccountId() == null && !current.id().equals(target.id())) {
                var guest = visitors.lockById(current.id()).orElseThrow();
                if (guest.googleAccountId() == null) {
                    target = visitors.lockById(target.id()).orElseThrow();
                    mergeGuest(guest, target);
                }
            }
        } else {
            target = visitorService.session(null);
            var source = visitors.lockById(current.id()).orElseThrow();
            target.linkGoogleAccount(account.id());
            if (source.googleAccountId() == null) mergeGuest(source, target);
        }

        boolean keepSignedIn = request == null || !Boolean.FALSE.equals(request.keepSignedIn());
        var user = new AuthDtos.UserSummary(account.email(), account.displayName(), account.avatarUrl());
        return new SignInResult(target, new AuthDtos.SessionResponse(true, true, googleClientId, user), keepSignedIn);
    }

    private void mergeGuest(Visitor guest, Visitor target) {
        var temporary = guests.take(guest.id());
        if (!temporary.profiles().isEmpty()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) guests.restore(guest.id(), temporary);
                }
            });
        }
        var moving = profiles.findAllByVisitorIdOrderByCreatedAtAscIdAsc(guest.id());
        if (moving.isEmpty() && temporary.profiles().isEmpty()) return;
        var guestActive = temporary.active() == null ? guest.activeProfileId() : temporary.active();
        if (guest.activeProfileId() != null) {
            guest.activate(null);
            visitors.flush();
        }
        moving.forEach(profile -> profile.transferTo(target.id()));
        profiles.saveAll(temporary.profiles().stream().map(profile -> profile.copyFor(target.id())).toList());
        profiles.flush();
        if (target.activeProfileId() == null) {
            target.activate(guestActive == null ? moving.getFirst().id() : guestActive);
        }
    }

    @Transactional
    public SignInResult logout() {
        Visitor fresh = visitorService.session(null);
        return new SignInResult(fresh, session(fresh), false);
    }
}
