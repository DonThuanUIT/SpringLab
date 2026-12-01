package com.springlab.common;

import java.net.URI;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
@Profile("demo | seminar")
class ApiProblemAdvice extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiProblemAdvice.class);

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        RequestTrace.selected(request).ifPresent(trace -> trace.add(RequestTrace.Stage.VALIDATION_REJECTED));
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "Dữ liệu không hợp lệ");
        problem.setTitle("Validation failed");
        problem.setProperty("errors", exception.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.groupingBy(FieldError::getField,
                        Collectors.mapping(FieldError::getDefaultMessage, Collectors.toList()))));
        return handleExceptionInternal(exception, problem, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException exception,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        RequestTrace.selected(request).ifPresent(trace -> trace.add(RequestTrace.Stage.BODY_PARSE_REJECTED));
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "Nội dung JSON không hợp lệ");
        problem.setTitle("Invalid request body");
        return handleExceptionInternal(exception, problem, headers, status, request);
    }

    @ExceptionHandler(RuntimeException.class)
    ResponseEntity<Object> unexpected(RuntimeException exception, WebRequest request) {
        log.error("requestId={} unexpectedError={}", requestId(request), exception.getClass().getSimpleName());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "Không thể hoàn thành yêu cầu. Hãy thử lại.");
        return handleExceptionInternal(exception, problem, HttpHeaders.EMPTY,
                HttpStatus.INTERNAL_SERVER_ERROR, request);
    }

    @Override
    protected ResponseEntity<Object> createResponseEntity(Object body, HttpHeaders headers, HttpStatusCode status,
            WebRequest request) {
        if (body instanceof ProblemDetail problem) {
            // Spring Framework 7 omits the default type. Keep the documented response field.
            if (problem.getType() == null) {
                problem.setType(URI.create("about:blank"));
            }
            problem.setProperty("requestId", requestId(request));
            RequestTrace.selected(request).ifPresent(trace -> problem.setProperty("trace", trace.snapshot()));
        }
        return super.createResponseEntity(body, headers, status, request);
    }

    private static Object requestId(WebRequest request) {
        return request.getAttribute(RequestIdFilter.HEADER, RequestAttributes.SCOPE_REQUEST);
    }
}
