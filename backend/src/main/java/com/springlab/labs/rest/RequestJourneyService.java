package com.springlab.labs.rest;

import com.springlab.common.RequestTrace;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import static com.springlab.common.RequestTrace.Stage.SERVICE_ENTER;

@Service
@Profile("demo | seminar")
class RequestJourneyService {
    private static final Logger log = LoggerFactory.getLogger(RequestJourneyService.class);

    OrderResponse accept(String requestId, OrderRequest request, RequestTrace trace) {
        trace.add(SERVICE_ENTER);
        var evidence = trace.snapshot();
        log.info("requestId={} lab=rest outcome=accepted elapsedToServiceMs={}",
                requestId, evidence.getLast().elapsedMs());
        return new OrderResponse(requestId, true, request.productId(), request.quantity(), request.customerName(), evidence);
    }
}
