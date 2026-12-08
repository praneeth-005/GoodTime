package com.goodtime.backend.controller;

import static com.goodtime.backend.config.VisitorFilter.ATTRIBUTE;

import com.goodtime.backend.config.VisitorFilter;
import com.goodtime.backend.domain.Visitor;
import com.goodtime.backend.dto.AuthDtos;
import com.goodtime.backend.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService auth;
    private final boolean secure;

    public AuthController(AuthService auth, @Value("${goodtime.secure-cookie}") boolean secure) {
        this.auth = auth;
        this.secure = secure;
    }

    @GetMapping("/session")
    AuthDtos.SessionResponse session(@RequestAttribute(ATTRIBUTE) Visitor visitor) {
        return auth.session(visitor);
    }

    @PostMapping("/google")
    AuthDtos.SessionResponse google(@RequestAttribute(ATTRIBUTE) Visitor visitor,
                                    @Valid @RequestBody AuthDtos.GoogleSignInRequest body,
                                    HttpServletRequest request,
                                    HttpServletResponse response) {
        AuthService.SignInResult result = auth.signInWithGoogle(visitor, body);
        writeCookie(result.visitor(), result.keepSignedIn() ? Duration.ofDays(365) : null, request, response);
        return result.session();
    }

    @PostMapping("/logout")
    AuthDtos.SessionResponse logout(HttpServletRequest request, HttpServletResponse response) {
        AuthService.SignInResult result = auth.logout();
        writeCookie(result.visitor(), Duration.ofDays(365), request, response);
        return result.session();
    }

    private void writeCookie(Visitor visitor, Duration maxAge, HttpServletRequest request, HttpServletResponse response) {
        response.setHeader(VisitorFilter.HEADER, visitor.token());
        response.setHeader(HttpHeaders.SET_COOKIE,
                VisitorFilter.sessionCookie(visitor.token(), maxAge, secure || request.isSecure()));
    }
}
