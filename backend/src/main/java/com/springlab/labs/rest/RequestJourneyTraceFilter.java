package com.springlab.labs.rest;

import java.io.IOException;

import com.springlab.common.RequestTrace;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import static com.springlab.common.RequestTrace.Stage.FILTER_ENTER;

@Component
@Profile("demo | seminar")
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
class RequestJourneyTraceFilter extends OncePerRequestFilter {
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !HttpMethod.POST.matches(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        // Start before MVC routing. Only a selected Request Journey handler can publish these events.
        RequestTrace trace = new RequestTrace();
        trace.add(FILTER_ENTER);
        request.setAttribute(RequestTrace.ATTRIBUTE, trace);
        try {
            chain.doFilter(request, response);
        } finally {
            request.removeAttribute(RequestTrace.ATTRIBUTE);
        }
    }
}
