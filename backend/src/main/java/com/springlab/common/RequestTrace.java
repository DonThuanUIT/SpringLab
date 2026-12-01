package com.springlab.common;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.WebRequest;

public final class RequestTrace {
    public static final String ATTRIBUTE = "com.springlab.common.RequestTrace";

    private final long started = System.nanoTime();
    private final List<Event> events = new ArrayList<>();

    public void add(Stage stage) {
        events.add(new Event(stage, (System.nanoTime() - started) / 1_000_000.0));
    }

    public List<Event> snapshot() {
        return List.copyOf(events);
    }

    static Optional<RequestTrace> selected(WebRequest request) {
        return Optional.ofNullable((RequestTrace) request.getAttribute(ATTRIBUTE, RequestAttributes.SCOPE_REQUEST))
                .filter(trace -> trace.events.stream().anyMatch(event -> event.stage() == Stage.HANDLER_SELECTED));
    }

    public record Event(Stage stage, double elapsedMs) {
    }

    public enum Stage {
        FILTER_ENTER,
        HANDLER_SELECTED,
        CONTROLLER_ENTER,
        SERVICE_ENTER,
        VALIDATION_REJECTED,
        BODY_PARSE_REJECTED
    }
}
