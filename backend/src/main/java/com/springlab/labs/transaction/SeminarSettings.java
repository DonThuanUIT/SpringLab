package com.springlab.labs.transaction;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.Set;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@Profile("seminar")
class SeminarSettings {
    private static final Set<String> LOOPBACK = Set.of("127.0.0.1", "localhost", "::1", "[::1]");

    final String origin;
    final boolean localHttp;
    final String participationCode;
    final int maxSessions;
    final int maxConcurrent;
    final int globalRate;
    final int sessionRate;
    final int bodyLimit;
    final Duration idle;
    final Duration lifetime;

    SeminarSettings(Environment environment) {
        localHttp = environment.getProperty("springlab.seminar.local-http", Boolean.class, false);
        origin = environment.getRequiredProperty("springlab.seminar.origin");
        participationCode = environment.getProperty("springlab.seminar.participation-code", "");
        maxSessions = number(environment, "max-sandboxes", 50, 1000);
        maxConcurrent = number(environment, "max-concurrent", 8, 64);
        globalRate = number(environment, "requests-per-minute", 900, 100_000);
        sessionRate = number(environment, "session-requests-per-minute", 120, 10_000);
        bodyLimit = number(environment, "max-body-bytes", 16_384, 65_536);
        idle = Duration.ofSeconds(number(environment, "idle-seconds", 1800, 86_400));
        lifetime = Duration.ofSeconds(number(environment, "lifetime-seconds", 14_400, 86_400));
        URI uri = URI.create(origin);
        Integer port = environment.getRequiredProperty("server.port", Integer.class);
        String bind = environment.getRequiredProperty("server.address");
        boolean validOrigin = uri.getHost() != null && uri.getRawUserInfo() == null
                && uri.getRawPath().isEmpty() && uri.getRawQuery() == null && uri.getRawFragment() == null
                && uri.getPort() != 0 && uri.getPort() <= 65535;
        boolean validScheme = localHttp
                ? "http".equals(uri.getScheme()) && uri.getHost() != null && LOOPBACK.contains(uri.getHost())
                    && LOOPBACK.contains(bind)
                : "https".equals(uri.getScheme());
        if (environment.matchesProfiles("demo") || !validOrigin || !validScheme || port < 0 || port > 65535
                || (!localHttp && port == 0) || idle.compareTo(lifetime) > 0
                || (!participationCode.isEmpty() && !participationCode.matches("[!-~]{8,128}"))) {
            throw new IllegalStateException("Invalid seminar profile configuration");
        }
    }

    String cookieName() {
        return localHttp ? "SpringLabLocal" : "__Host-SpringLab";
    }

    @Bean
    Clock seminarClock() {
        return Clock.systemUTC();
    }

    private static int number(Environment environment, String key, int fallback, int upper) {
        int value = environment.getProperty("springlab.seminar." + key, Integer.class, fallback);
        if (value < 1 || value > upper) {
            throw new IllegalStateException("Invalid seminar limit: " + key);
        }
        return value;
    }
}
