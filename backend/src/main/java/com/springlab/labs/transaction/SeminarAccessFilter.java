package com.springlab.labs.transaction;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.regex.Pattern;

import com.springlab.common.RequestIdFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

@Component
@Profile("seminar")
@Order(Ordered.HIGHEST_PRECEDENCE + 5)
class SeminarAccessFilter extends OncePerRequestFilter {
    static final String SANDBOX = SeminarAccessFilter.class.getName() + ".sandbox";
    private static final String SESSION = "/api/v1/session";
    private static final String TRANSACTION = "/api/v1/labs/transaction/";
    private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9_-]{43}");

    private final SeminarSettings settings;
    private final SeminarSessions sessions;
    private final Clock clock;
    private final JsonMapper json;
    private final ApplicationAvailability availability;
    private final Semaphore concurrent;
    private final SeminarSessions.MinuteLimit global = new SeminarSessions.MinuteLimit();

    SeminarAccessFilter(SeminarSettings settings, @Lazy SeminarSessions sessions, Clock clock, JsonMapper json,
                        ApplicationAvailability availability) {
        this.settings = settings;
        this.sessions = sessions;
        this.clock = clock;
        this.json = json;
        this.availability = availability;
        concurrent = new Semaphore(settings.maxConcurrent);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getServletPath().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        if (!global.allow(clock, settings.globalRate)) {
            limited(request, response);
            return;
        }
        if (!concurrent.tryAcquire()) {
            problem(request, response, 503, "seminar-busy", "Seminar is busy. Try again shortly.");
            return;
        }
        try {
            handle(request, response, chain);
        } finally {
            concurrent.release();
        }
    }

    private void handle(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (availability.getReadinessState() != ReadinessState.ACCEPTING_TRAFFIC) {
            problem(request, response, 503, "seminar-starting", "Seminar is starting. Try again shortly.");
            return;
        }
        String path = request.getServletPath();
        String method = request.getMethod();
        boolean mutating = !method.equals("GET") && !method.equals("HEAD");
        if (mutating && !settings.origin.equals(header(request, HttpHeaders.ORIGIN))) {
            problem(request, response, 403, "origin", "The request origin is not allowed.");
            return;
        }
        if (!mutating && (path.equals(SESSION) || path.equals("/api/v1/labs"))) {
            chain.doFilter(request, response);
            return;
        }

        SeminarSessions.Session session = sessions.find(cookie(request));
        if (path.equals(SESSION) && method.equals("POST")) {
            connect(request, response, session);
            return;
        }
        if (session == null || sessions.expired(session)) {
            expired(request, response);
            return;
        }
        if (mutating && !matches(session.csrf, header(request, "X-SpringLab-CSRF"))) {
            problem(request, response, 403, "csrf", "The session token is invalid. Reconnect before trying again.");
            return;
        }
        if (!session.rate.allow(clock, settings.sessionRate)) {
            limited(request, response);
            return;
        }

        HttpServletRequest bounded = mutating ? bounded(request, response) : request;
        if (bounded == null) {
            return;
        }
        if (!path.startsWith(TRANSACTION)) {
            sessions.touch(session);
            chain.doFilter(bounded, response);
            return;
        }

        // The same lock protects lazy creation, the entire experiment, and expiry cleanup.
        var lock = session.scope.lock();
        if (!lock.tryLock()) {
            problem(request, response, 409, "transaction-busy", "Một thao tác khác đang chạy. Hãy thử lại.");
            return;
        }
        try {
            if (sessions.find(session.id) != session || sessions.expired(session)) {
                expired(request, response);
                return;
            }
            sessions.touch(session);
            sessions.initialize(session);
            bounded.setAttribute(SANDBOX, session.scope);
            chain.doFilter(bounded, response);
        } finally {
            bounded.removeAttribute(SANDBOX);
            lock.unlock();
        }
    }

    private void connect(HttpServletRequest request, HttpServletResponse response, SeminarSessions.Session session)
            throws IOException {
        // Bootstrap does not yet have a synchronizer token. Require the configured Origin and a non-form header.
        if (!"connect".equals(header(request, "X-SpringLab-Session"))) {
            problem(request, response, 403, "csrf", "Use the seminar connect action.");
            return;
        }
        HttpServletRequest bounded = bounded(request, response);
        if (bounded == null) {
            return;
        }
        if (session != null) {
            var lock = session.scope.lock();
            if (!lock.tryLock()) {
                problem(request, response, 409, "transaction-busy", "Một thao tác khác đang chạy. Hãy thử lại.");
                return;
            }
            try {
                if (sessions.find(session.id) == session && !sessions.expired(session)) {
                    if (!session.rate.allow(clock, settings.sessionRate)) {
                        limited(request, response);
                        return;
                    }
                    sessions.touch(session);
                    connected(response, session);
                    return;
                }
            } finally {
                lock.unlock();
            }
        }
        if (!settings.participationCode.isEmpty()
                && !matches(settings.participationCode, header(request, "X-SpringLab-Code"))) {
            problem(request, response, 403, "participation-code", "A valid seminar participation code is required.");
            return;
        }
        sessions.reclaimExpired();
        var created = sessions.create();
        if (created == null) {
            problem(request, response, 503, "seminar-capacity", "Seminar is at capacity. Try again later.");
            return;
        }
        connected(response, created);
    }

    private HttpServletRequest bounded(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (request.getContentLengthLong() <= settings.bodyLimit) {
            byte[] bytes = request.getInputStream().readNBytes(settings.bodyLimit + 1);
            if (bytes.length <= settings.bodyLimit) {
                return new SeminarBodyRequest(request, bytes);
            }
        }
        problem(request, response, 413, "body-limit", "Request body exceeds the seminar limit.");
        return null;
    }

    private void connected(HttpServletResponse response, SeminarSessions.Session session) throws IOException {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(settings.cookieName(), session.id)
                .path("/").httpOnly(true).secure(!settings.localHttp).sameSite("Strict").build().toString());
        response.setContentType("application/json");
        json.writeValue(response.getOutputStream(), Map.of("mode", "seminar", "csrfToken", session.csrf));
    }

    private String cookie(HttpServletRequest request) {
        String id = null;
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (!settings.cookieName().equals(cookie.getName())) {
                    continue;
                }
                if (id != null || cookie.getValue() == null || !TOKEN.matcher(cookie.getValue()).matches()) {
                    return null;
                }
                id = cookie.getValue();
            }
        }
        return id;
    }

    private void expired(HttpServletRequest request, HttpServletResponse response) throws IOException {
        problem(request, response, 401, "session-required", "The seminar session is missing or expired. Reconnect.");
    }

    private void limited(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(60 - Math.floorMod(clock.instant().getEpochSecond(), 60)));
        problem(request, response, 429, "seminar-rate", "Too many seminar requests. Try again later.");
    }

    private void problem(HttpServletRequest request, HttpServletResponse response, int status, String type, String detail)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/problem+json");
        json.writeValue(response.getOutputStream(), Map.of("status", status, "type", "urn:springlab:problem:" + type,
                "detail", detail, "requestId", request.getAttribute(RequestIdFilter.HEADER)));
    }

    private static String header(HttpServletRequest request, String name) {
        var values = Collections.list(request.getHeaders(name));
        return values.size() == 1 ? values.getFirst() : null;
    }

    private static boolean matches(String expected, String supplied) {
        return supplied != null && supplied.length() == expected.length()
                && MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8));
    }
}
