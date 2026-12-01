package com.springlab.labs.transaction;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Profile("seminar")
class SeminarSessions {
    private final ConcurrentHashMap<String, Session> sessions = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final SeminarSettings settings;
    private final AccountStore accounts;
    private final Clock clock;

    SeminarSessions(SeminarSettings settings, AccountStore accounts, Clock clock) {
        this.settings = settings;
        this.accounts = accounts;
        this.clock = clock;
    }

    Session find(String id) {
        return id == null ? null : sessions.get(id);
    }

    synchronized Session create() {
        if (sessions.size() >= settings.maxSessions) {
            return null;
        }
        Session session;
        do {
            session = new Session(token(), token(), clock.instant());
        } while (sessions.putIfAbsent(session.id, session) != null);
        return session;
    }

    boolean expired(Session session) {
        Instant now = clock.instant();
        return !now.isBefore(session.created.plus(settings.lifetime))
                || !now.isBefore(session.lastUse.plus(settings.idle));
    }

    void touch(Session session) {
        session.lastUse = clock.instant();
    }

    void initialize(Session session) {
        if (!session.initialized) {
            accounts.initialize(session.scope);
            session.initialized = true;
        }
    }

    @Scheduled(fixedDelay = 30_000)
    void reclaimExpired() {
        for (Session session : sessions.values()) {
            var lock = session.scope.lock();
            if (!lock.tryLock()) {
                continue;
            }
            try {
                if (expired(session)) {
                    if (session.initialized) {
                        accounts.delete(session.scope);
                    }
                    sessions.remove(session.id, session);
                }
            } finally {
                lock.unlock();
            }
        }
    }

    private String token() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static final class Session {
        final String id;
        final String csrf;
        final SandboxScope scope = SandboxScope.anonymous();
        final Instant created;
        volatile Instant lastUse;
        boolean initialized;
        final MinuteLimit rate = new MinuteLimit();

        Session(String id, String csrf, Instant created) {
            this.id = id;
            this.csrf = csrf;
            this.created = created;
            this.lastUse = created;
        }
    }

    static final class MinuteLimit {
        private long minute = Long.MIN_VALUE;
        private int used;

        synchronized boolean allow(Clock clock, int limit) {
            long current = Math.floorDiv(clock.instant().getEpochSecond(), 60);
            if (current > minute) {
                minute = current;
                used = 0;
            }
            if (used >= limit) {
                return false;
            }
            used++;
            return true;
        }
    }
}
