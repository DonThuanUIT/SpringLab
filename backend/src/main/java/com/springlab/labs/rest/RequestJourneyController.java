package com.springlab.labs.rest;

import com.springlab.common.RequestIdFilter;
import com.springlab.common.RequestTrace;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static com.springlab.common.RequestTrace.Stage.CONTROLLER_ENTER;

@RestController
@Profile("demo | seminar")
@RequestMapping("/api/v1/labs/rest")
class RequestJourneyController {
    private final RequestJourneyService orders;

    RequestJourneyController(RequestJourneyService orders) {
        this.orders = orders;
    }

    @PostMapping(path = "/orders", consumes = MediaType.APPLICATION_JSON_VALUE)
    OrderResponse accept(@RequestAttribute(RequestIdFilter.HEADER) String requestId,
                         @RequestAttribute(RequestTrace.ATTRIBUTE) RequestTrace trace,
                         @Valid @RequestBody OrderRequest request) {
        trace.add(CONTROLLER_ENTER);
        return orders.accept(requestId, request, trace);
    }
}
