package com.goodtime.backend.service;

import com.goodtime.backend.config.ReferenceData;
import com.goodtime.backend.domain.*;
import com.goodtime.backend.dto.ProfileDtos;
import com.goodtime.backend.repository.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProfileService {
    private final UserProfileRepository profiles;
    private final VisitorRepository visitors;
    private final LocationService locations;
    private final ReferenceData reference;
    private final Clock clock;
    private final GuestProfiles guests;

    public ProfileService(UserProfileRepository profiles, VisitorRepository visitors, LocationService locations,
                          ReferenceData reference, Clock clock, GuestProfiles guests) {
        this.profiles = profiles;
        this.visitors = visitors;
        this.locations = locations;
        this.reference = reference;
        this.clock = clock;
        this.guests = guests;
    }

    @Transactional
    public ProfileDtos.ListResponse list(Visitor visitor) {
        if (visitor.googleAccountId() == null) {
            var snapshot = guests.get(visitor.id());
            return new ProfileDtos.ListResponse(snapshot.active(), snapshot.profiles().stream().map(this::response).toList());
        }
        UUID active = visitors.findById(visitor.id()).orElseThrow().activeProfileId();
        return new ProfileDtos.ListResponse(active, profiles.findAllByVisitorIdOrderByCreatedAtAscIdAsc(visitor.id())
                .stream().map(this::response).toList());
    }

    @Transactional
    public ProfileDtos.Response create(Visitor visitor, ProfileDtos.Request request) {
        Visitor owner = lock(visitor);
        var profile = new UserProfile(owner.id(), clock.instant());
        apply(profile, request, true);
        if (owner.googleAccountId() == null) {
            var snapshot = guests.get(owner.id());
            var list = new ArrayList<>(snapshot.profiles());
            list.add(profile);
            UUID active = snapshot.active() == null || Boolean.TRUE.equals(request.activate()) ? profile.id() : snapshot.active();
            var result = response(profile);
            guests.save(owner.id(), active, list);
            return result;
        }
        profile = profiles.saveAndFlush(profile);
        if (owner.activeProfileId() == null || Boolean.TRUE.equals(request.activate())) owner.activate(profile.id());
        return response(profile);
    }

    @Transactional
    public ProfileDtos.Response update(Visitor visitor, UUID id, ProfileDtos.Request request) {
        Visitor owner = lock(visitor);
        UserProfile profile = owned(owner, id);
        if (owner.googleAccountId() == null) {
            var updated = profile.copyFor(owner.id());
            apply(updated, request, false);
            var result = response(updated);
            var snapshot = guests.get(owner.id());
            guests.save(owner.id(), snapshot.active(), snapshot.profiles().stream()
                    .map(item -> item.id().equals(id) ? updated : item).toList());
            return result;
        }
        apply(profile, request, false);
        return response(profile);
    }

    @Transactional
    public ProfileDtos.Activation activate(Visitor visitor, UUID id) {
        Visitor owner = lock(visitor);
        if (owner.googleAccountId() == null) {
            var snapshot = guests.get(owner.id());
            guestProfile(snapshot, id);
            guests.save(owner.id(), id, snapshot.profiles());
            return new ProfileDtos.Activation(id);
        }
        owner.activate(owned(visitor, id).id());
        return new ProfileDtos.Activation(id);
    }

    @Transactional
    public void delete(Visitor visitor, UUID id) {
        Visitor owner = lock(visitor);
        if (owner.googleAccountId() == null) {
            var snapshot = guests.get(owner.id());
            guestProfile(snapshot, id);
            var remaining = snapshot.profiles().stream().filter(profile -> !profile.id().equals(id)).toList();
            UUID active = id.equals(snapshot.active()) ? remaining.stream().findFirst().map(UserProfile::id).orElse(null) : snapshot.active();
            guests.save(owner.id(), active, remaining);
            return;
        }
        UserProfile profile = owned(visitor, id);
        if (id.equals(owner.activeProfileId())) {
            UUID next = profiles.findAllByVisitorIdOrderByCreatedAtAscIdAsc(visitor.id()).stream()
                    .map(UserProfile::id).filter(candidate -> !candidate.equals(id)).findFirst().orElse(null);
            owner.activate(next);
            visitors.flush();
        }
        profiles.delete(profile);
    }

    @Transactional(readOnly = true)
    public UserProfile selected(Visitor visitor, UUID requested) {
        if (visitor.googleAccountId() == null) {
            var snapshot = guests.get(visitor.id());
            var id = requested == null ? snapshot.active() : requested;
            return id == null ? null : guestProfile(snapshot, id);
        }
        if (requested != null) return owned(visitor, requested);
        UUID active = visitors.findById(visitor.id()).orElseThrow().activeProfileId();
        return active == null ? null : profiles.findByIdAndVisitorId(active, visitor.id()).orElse(null);
    }

    private void apply(UserProfile profile, ProfileDtos.Request request, boolean creating) {
        if (request.dob() != null) PanchangService.validateDate(request.dob());
        String tradition = request.location() == null ? null : request.location().tradition();
        boolean override = tradition == null || tradition.isBlank() ? !creating && profile.traditionOverride()
                : !tradition.strip().equalsIgnoreCase("AUTO");
        var location = locations.resolve(request.location(), creating ? null : profile.place(),
                !creating && profile.locationFallback(), override);
        Place place = location.place();
        if (request.dob() != null && request.dob().isAfter(LocalDate.now(clock.withZone(place.zone())))) {
            throw new IllegalArgumentException("Birth date cannot be in the future.");
        }
        RuleSet baseline = creating ? RuleSet.DEFAULT : profile.rules();
        RuleSet rules = baseline.withOverrides(new RuleSet(request.rahuRule(), request.yamaRule(), request.gulikaRule()));
        boolean yoga = request.showYoga() == null ? creating || profile.showYoga() : request.showYoga();
        boolean karana = request.showKarana() == null ? creating || profile.showKarana() : request.showKarana();
        boolean gulika = request.showGulika() == null ? !creating && profile.showGulika() : request.showGulika();
        String lang = reference.language(request.languageCode() != null || creating ? request.languageCode() : profile.languageCode());
        profile.update(request.profileName().strip(), lang, request.dob(), Nakshatra.parse(request.birthNakshatra()),
                place, location.fallback(), override, yoga, karana, gulika, rules, clock.instant());
    }

    private UserProfile owned(Visitor visitor, UUID id) {
        if (visitor.googleAccountId() == null) return guestProfile(guests.get(visitor.id()), id);
        return profiles.findByIdAndVisitorId(id, visitor.id()).orElseThrow(() -> new MissingResourceException("Profile not found."));
    }

    private UserProfile guestProfile(GuestProfiles.Snapshot snapshot, UUID id) {
        return snapshot.profiles().stream().filter(profile -> profile.id().equals(id)).findFirst()
                .orElseThrow(() -> new MissingResourceException("Profile not found."));
    }

    private ProfileDtos.Response response(UserProfile profile) {
        var location = locations.resolve(null, profile.place(), profile.locationFallback(), profile.traditionOverride());
        return ProfileDtos.Response.from(profile, location.place());
    }

    private Visitor lock(Visitor visitor) {
        return visitors.lockById(visitor.id()).orElseThrow(() -> new MissingResourceException("Visitor not found."));
    }
}
