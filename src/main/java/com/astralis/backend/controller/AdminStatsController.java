package com.astralis.backend.controller;

import com.astralis.backend.repository.*;
import com.astralis.backend.service.PanchangService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public class AdminStatsController {
    record Stats(long visitors, long googleAccounts, long cachedPanchangDays, PanchangService.CacheStats panchangCache) {}

    private final VisitorRepository visitors;
    private final GoogleAccountRepository accounts;
    private final PanchangCacheRepository cache;
    private final PanchangService panchang;
    private final byte[] authorization;

    public AdminStatsController(VisitorRepository visitors, GoogleAccountRepository accounts, PanchangCacheRepository cache,
                                PanchangService panchang, @Value("${astralis.admin-stats-token:}") String token) {
        this.visitors = visitors;
        this.accounts = accounts;
        this.cache = cache;
        this.panchang = panchang;
        authorization = token.isBlank() ? null : ("Bearer " + token).getBytes(StandardCharsets.UTF_8);
    }

    @GetMapping("/api/admin/stats")
    ResponseEntity<Stats> stats(@RequestHeader(name = HttpHeaders.AUTHORIZATION, defaultValue = "") String supplied) {
        if (authorization == null) return ResponseEntity.notFound().build();
        if (!MessageDigest.isEqual(authorization, supplied.getBytes(StandardCharsets.UTF_8))) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                    .cacheControl(CacheControl.noStore()).build();
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new Stats(visitors.count(), accounts.count(), cache.count(), panchang.cacheStats()));
    }
}
