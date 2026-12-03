package com.springlab.labs.transaction;

import java.util.Map;

import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("demo | seminar")
class SessionModeController {
    private final Environment environment;

    SessionModeController(Environment environment) {
        this.environment = environment;
    }

    @GetMapping("/api/v1/session")
    ResponseEntity<Map<String, String>> mode() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Map.of("mode", environment.matchesProfiles("seminar") ? "seminar" : "local"));
    }
}
