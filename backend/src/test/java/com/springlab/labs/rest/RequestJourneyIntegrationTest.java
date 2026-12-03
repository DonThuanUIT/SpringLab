package com.springlab.labs.rest;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import tools.jackson.core.json.JsonWriteFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectWriter;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;

@ActiveProfiles("demo")
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:springlab-rest-test;DB_CLOSE_DELAY=-1")
class RequestJourneyIntegrationTest {
    private static final String PATH = "/api/v1/labs/rest/orders";
    private static final String VALID = "{\"productId\":1,\"quantity\":2,\"customerName\":\"Demo\"}";
    private static final String NEGATIVE = "{\"productId\":1,\"quantity\":-5,\"customerName\":\"Demo\"}";
    private static final String MALFORMED = "{\"productId\":1,\"quantity\":";
    private static final ObjectWriter EVIDENCE = JsonMapper.builder().enable(JsonWriteFeature.ESCAPE_NON_ASCII)
            .build().writer();

    @Autowired
    private TestRestTemplate http;

    @MockitoSpyBean
    private RequestJourneyService service;

    @Test
    void acceptsValidOrderWithObservedEventsAndBackendRequestId() throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Request-Id", "caller-supplied");
        ResponseEntity<JsonNode> response = http.postForEntity(PATH, new HttpEntity<>(VALID, headers), JsonNode.class);

        JsonNode body = assertAccepted(response, 1, 2, "Demo");
        assertThat(body.path("requestId").asText()).isNotEqualTo("caller-supplied");
        showEvidence("valid", response);
    }

    @Test
    void negativeQuantityProducesRealValidationRejection() throws Exception {
        ResponseEntity<JsonNode> response = post(NEGATIVE);
        JsonNode problem = assertValidationProblem(response, "quantity");
        assertThat(problem.path("errors").path("quantity").get(0).asText()).isEqualTo("Phải từ 1 đến 100");
        showEvidence("negative-quantity", response);
    }

    @Test
    void malformedJsonProducesRealMessageReadRejection() throws Exception {
        ResponseEntity<JsonNode> response = post(MALFORMED);
        assertReadProblem(response);
        showEvidence("malformed", response);
    }

    @ParameterizedTest
    @MethodSource("oversizedBodies")
    void boundsJsonParsingBeforeInvokingTheController(String input) {
        assertReadProblem(post(input));
        assertAccepted(post(VALID), 1, 2, "Demo");
    }

    static Stream<String> oversizedBodies() {
        String orderWithExtraField = VALID.substring(0, VALID.length() - 1) + ",\"extra\":";
        return Stream.of(
                " ".repeat(32_768) + VALID,
                orderWithExtraField + "[".repeat(20) + "0" + "]".repeat(20) + "}",
                orderWithExtraField + "[" + "0,".repeat(512) + "0]}",
                order(1, 2, "X".repeat(2_048)));
    }

    @Test
    void acceptsProductAndQuantityBoundsAndEightyCharacterNames() {
        assertAccepted(post(order(1, 1, "A")), 1, 1, "A");
        String longestName = "X".repeat(80);
        assertAccepted(post(order(Long.MAX_VALUE, 100, longestName)), Long.MAX_VALUE, 100, longestName);
    }

    @ParameterizedTest(name = "rejects {1} case {index}")
    @MethodSource("invalidFields")
    void rejectsInvalidOrMissingFieldsBeforeInvokingTheController(String input, String field) {
        assertValidationProblem(post(input), field);
    }

    static Stream<Arguments> invalidFields() {
        return Stream.of(
                Arguments.of(order(0, 2, "Demo"), "productId"),
                Arguments.of(order(-1, 2, "Demo"), "productId"),
                Arguments.of(order(1, 0, "Demo"), "quantity"),
                Arguments.of(order(1, 101, "Demo"), "quantity"),
                Arguments.of(order(1, 2, ""), "customerName"),
                Arguments.of(order(1, 2, "   "), "customerName"),
                Arguments.of(order(1, 2, "X".repeat(81)), "customerName"),
                Arguments.of("{\"quantity\":2,\"customerName\":\"Demo\"}", "productId"),
                Arguments.of("{\"productId\":null,\"quantity\":2,\"customerName\":\"Demo\"}", "productId"),
                Arguments.of("{\"productId\":1,\"customerName\":\"Demo\"}", "quantity"),
                Arguments.of("{\"productId\":1,\"quantity\":null,\"customerName\":\"Demo\"}", "quantity"),
                Arguments.of("{\"productId\":1,\"quantity\":2}", "customerName"),
                Arguments.of("{\"productId\":1,\"quantity\":2,\"customerName\":null}", "customerName")
        );
    }

    @Test
    void reportsAllRequiredFieldErrors() {
        JsonNode problem = assertValidationProblem(post("{}"), "productId");
        Set<String> fields = new HashSet<>();
        fields.addAll(problem.path("errors").propertyNames());
        assertThat(fields).containsExactlyInAnyOrder("productId", "quantity", "customerName");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"productId\":1.0,\"quantity\":2,\"customerName\":\"Demo\"}",
            "{\"productId\":1,\"quantity\":2.5,\"customerName\":\"Demo\"}",
            "{\"productId\":\"1\",\"quantity\":2,\"customerName\":\"Demo\"}",
            "{\"productId\":1,\"quantity\":\"2\",\"customerName\":\"Demo\"}",
            "{\"productId\":1,\"quantity\":true,\"customerName\":\"Demo\"}",
            "{\"productId\":true,\"quantity\":2,\"customerName\":\"Demo\"}",
            "{\"productId\":9223372036854775808,\"quantity\":2,\"customerName\":\"Demo\"}",
            "{\"productId\":1,\"quantity\":2147483648,\"customerName\":\"Demo\"}",
            "{\"productId\":1,\"quantity\":2,\"customerName\":42}",
            "{\"productId\":1,\"quantity\":2,\"customerName\":2.5}",
            "{\"productId\":1,\"quantity\":2,\"customerName\":true}",
            "{\"productId\":1,\"quantity\":2,\"customerName\":{\"name\":\"Demo\"}}",
            "[{\"productId\":1,\"quantity\":2,\"customerName\":\"Demo\"}]",
            "{\"productId\":1,\"quantity\":2,\"customerName\":\"Demo\"} {}",
            ""
    })
    void rejectsInvalidJsonTypesAndUnusableBodies(String input) {
        assertReadProblem(post(input));
    }

    @Test
    void preservesRoutingStatusesAndNegotiationHeaders() throws Exception {
        ResponseEntity<JsonNode> missing = postTo("/api/v1/labs/rest/missing", VALID, MediaType.APPLICATION_JSON);
        assertRoutingProblem(missing, HttpStatus.NOT_FOUND);

        ResponseEntity<JsonNode> wrongMethod = http.getForEntity(PATH, JsonNode.class);
        assertRoutingProblem(wrongMethod, HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(wrongMethod.getHeaders().getAllow()).contains(HttpMethod.POST);

        ResponseEntity<JsonNode> wrongMedia = postTo(PATH, VALID, MediaType.TEXT_PLAIN);
        assertRoutingProblem(wrongMedia, HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertThat(wrongMedia.getHeaders().getAccept()).contains(MediaType.APPLICATION_JSON);

        showEvidence("unknown-path", missing);
        showEvidence("wrong-method", wrongMethod);
        showEvidence("wrong-media", wrongMedia);
    }

    @Test
    void isolatesConsecutiveRequestsIncludingRejections() {
        JsonNode first = assertAccepted(post(VALID), 1, 2, "Demo");
        JsonNode validationFailure = assertValidationProblem(post(NEGATIVE), "quantity");
        JsonNode parseFailure = assertReadProblem(post(MALFORMED));
        JsonNode last = assertAccepted(post(order(2, 3, "Other")), 2, 3, "Other");

        assertThat(Set.of(first.path("requestId").asText(), validationFailure.path("requestId").asText(),
                parseFailure.path("requestId").asText(), last.path("requestId").asText())).hasSize(4);
    }

    @Test
    void isolatesOverlappingRequestsAndAnInterleavedFailure() throws Exception {
        CountDownLatch bothAtService = new CountDownLatch(2);
        CountDownLatch release = new CountDownLatch(1);
        doAnswer(invocation -> {
            bothAtService.countDown();
            if (!release.await(12, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Test did not release both requests");
            }
            return invocation.callRealMethod();
        }).when(service).accept(anyString(), any(), any());

        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> post(order(10, 2, "First")));
            var second = executor.submit(() -> post(order(20, 3, "Second")));
            JsonNode rejection;
            try {
                assertThat(bothAtService.await(8, TimeUnit.SECONDS)).isTrue();
                rejection = assertValidationProblem(post(NEGATIVE), "quantity");
            } finally {
                release.countDown();
            }

            JsonNode firstBody = assertAccepted(first.get(8, TimeUnit.SECONDS), 10, 2, "First");
            JsonNode secondBody = assertAccepted(second.get(8, TimeUnit.SECONDS), 20, 3, "Second");
            assertThat(Set.of(firstBody.path("requestId").asText(), secondBody.path("requestId").asText(),
                    rejection.path("requestId").asText())).hasSize(3);
        }
    }

    @Test
    void unexpectedFailureReturnsGeneric500WithOnlyObservedEvents() {
        doThrow(new IllegalStateException("private error detail")).doCallRealMethod()
                .when(service).accept(anyString(), any(), any());

        JsonNode failed = assertProblem(post(VALID), HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(failed.toString()).doesNotContain("private error detail", "IllegalStateException");
        assertTrace(failed, "FILTER_ENTER", "HANDLER_SELECTED", "CONTROLLER_ENTER");
        JsonNode recovered = assertAccepted(post(VALID), 1, 2, "Demo");
        assertThat(failed.path("requestId").asText()).isNotEqualTo(recovered.path("requestId").asText());
    }

    private ResponseEntity<JsonNode> post(String json) {
        return postTo(PATH, json, MediaType.APPLICATION_JSON);
    }

    private ResponseEntity<JsonNode> postTo(String path, String json, MediaType mediaType) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(mediaType);
        return http.postForEntity(path, new HttpEntity<>(json, headers), JsonNode.class);
    }

    private static String order(long productId, int quantity, String customerName) {
        return "{\"productId\":%d,\"quantity\":%d,\"customerName\":\"%s\"}"
                .formatted(productId, quantity, customerName);
    }

    private static JsonNode assertAccepted(ResponseEntity<JsonNode> response, long productId, int quantity, String name) {
        JsonNode body = body(response, HttpStatus.OK);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThat(body.size()).isEqualTo(6);
        assertThat(body.path("accepted").asBoolean()).isTrue();
        assertThat(body.path("productId").asLong()).isEqualTo(productId);
        assertThat(body.path("quantity").asInt()).isEqualTo(quantity);
        assertThat(body.path("customerName").asText()).isEqualTo(name);
        assertTrace(body, "FILTER_ENTER", "HANDLER_SELECTED", "CONTROLLER_ENTER", "SERVICE_ENTER");
        return body;
    }

    private static JsonNode assertValidationProblem(ResponseEntity<JsonNode> response, String field) {
        JsonNode problem = assertProblem(response, HttpStatus.BAD_REQUEST);
        assertThat(problem.path("title").asText()).isEqualTo("Validation failed");
        assertThat(problem.path("instance").asText()).isEqualTo(PATH);
        assertThat(problem.path("errors").path(field)).isNotEmpty();
        assertTrace(problem, "FILTER_ENTER", "HANDLER_SELECTED", "VALIDATION_REJECTED");
        return problem;
    }

    private static JsonNode assertReadProblem(ResponseEntity<JsonNode> response) {
        JsonNode problem = assertProblem(response, HttpStatus.BAD_REQUEST);
        assertThat(problem.path("title").asText()).isEqualTo("Invalid request body");
        assertThat(problem.path("instance").asText()).isEqualTo(PATH);
        assertThat(problem.has("errors")).isFalse();
        assertThat(problem.toString()).doesNotContain("JsonParseException", "Unexpected end-of-input");
        assertTrace(problem, "FILTER_ENTER", "HANDLER_SELECTED", "BODY_PARSE_REJECTED");
        return problem;
    }

    private static void assertRoutingProblem(ResponseEntity<JsonNode> response, HttpStatus status) {
        JsonNode problem = assertProblem(response, status);
        assertThat(problem.has("trace")).isFalse();
    }

    private static JsonNode assertProblem(ResponseEntity<JsonNode> response, HttpStatus status) {
        JsonNode problem = body(response, status);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(problem.path("status").asInt()).isEqualTo(status.value());
        assertThat(problem.path("type").asText()).isEqualTo("about:blank");
        assertThat(problem.path("detail").asText()).isNotBlank();
        assertThat(problem.has("stackTrace")).isFalse();
        assertThat(problem.has("exception")).isFalse();
        return problem;
    }

    private static JsonNode body(ResponseEntity<JsonNode> response, HttpStatus status) {
        assertThat(response.getStatusCode()).as("Observed body: %s", response.getBody()).isEqualTo(status);
        String requestId = response.getHeaders().getFirst("X-Request-Id");
        assertThat(requestId).isNotBlank();
        assertThat(UUID.fromString(requestId).toString()).isEqualTo(requestId);
        JsonNode body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.path("requestId").asText()).isEqualTo(requestId);
        return body;
    }

    private static void assertTrace(JsonNode body, String... stages) {
        JsonNode events = body.path("trace");
        assertThat(events.isArray()).isTrue();
        assertThat(events).extracting(event -> event.path("stage").asText()).containsExactly(stages);

        double last = 0;
        for (JsonNode event : events) {
            assertThat(event.size()).isEqualTo(2);
            assertThat(event.path("elapsedMs").isNumber()).isTrue();
            double elapsed = event.path("elapsedMs").asDouble();
            assertThat(elapsed).isFinite().isGreaterThanOrEqualTo(last);
            last = elapsed;
        }
    }

    private static void showEvidence(String label, ResponseEntity<JsonNode> response) throws Exception {
        System.out.printf("REST_EVIDENCE %s status=%d requestId=%s allow=%s accept=%s body=%s%n",
                label, response.getStatusCode().value(), response.getHeaders().getFirst("X-Request-Id"),
                response.getHeaders().getAllow(), response.getHeaders().getAccept(),
                EVIDENCE.writeValueAsString(response.getBody()));
    }
}
