package com.goodtime.backend.config;

import com.goodtime.backend.domain.Visitor;
import com.goodtime.backend.service.VisitorService;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.time.Duration;
import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class VisitorFilter extends OncePerRequestFilter {
    public static final String HEADER = "X-Visitor-Id";
    public static final String ATTRIBUTE = "goodtimeVisitor";
    private static final String COOKIE = "gt_visitor_id";
    private final VisitorService sessions;
    private final RequestLimits limits;
    private final boolean secure;

    public VisitorFilter(VisitorService sessions, RequestLimits limits, @Value("${goodtime.secure-cookie}") boolean secure) {
        this.sessions = sessions;
        this.limits = limits;
        this.secure = secure;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return !path.startsWith("/api/v1/") || "OPTIONS".equals(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var policy = limits.policy(request);
        if (policy != null && !limits.allow(policy, request.getRemoteAddr(), false)) {
            limits.reject(response);
            return;
        }
        String cookie = request.getCookies() == null ? null : Arrays.stream(request.getCookies())
                .filter(item -> COOKIE.equals(item.getName())).map(Cookie::getValue).findFirst().orElse(null);
        String header = request.getHeader(HEADER);
        Visitor visitor = header == null || header.isBlank() ? sessions.cookieSession(cookie) : sessions.session(header);
        if (policy != null && !limits.allow(policy, visitor.id().toString(), true)) {
            limits.reject(response);
            return;
        }
        request.setAttribute(ATTRIBUTE, visitor);
        response.setHeader(HttpHeaders.CACHE_CONTROL, "private, no-store");
        if (visitor.googleAccountId() == null) {
            if (!request.getRequestURI().equals(request.getContextPath() + "/api/v1/auth/google")) {
                response.setHeader(HEADER, visitor.token());
            }
            if (cookie != null && (header == null || header.isBlank())) {
                response.addHeader(HttpHeaders.SET_COOKIE, sessionCookie("", Duration.ZERO, secure || request.isSecure()));
            }
        }
        chain.doFilter(request, response);
    }

    public static String sessionCookie(String token, Duration maxAge, boolean isSecure) {
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(COOKIE, token)
                .httpOnly(true).secure(isSecure).sameSite("Lax").path("/api/v1");
        if (maxAge != null) builder.maxAge(maxAge);
        return builder.build().toString();
    }
}
