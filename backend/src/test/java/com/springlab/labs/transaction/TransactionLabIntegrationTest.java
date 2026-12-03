package com.springlab.labs.transaction;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;

@ActiveProfiles("demo")
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:springlab-transaction-test;DB_CLOSE_DELAY=-1")
class TransactionLabIntegrationTest {
    private static final String PATH = "/api/v1/labs/transaction";

    @Autowired
    private TestRestTemplate http;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoSpyBean
    private AccountStore store;

    @BeforeEach
    void resetThroughHttp() {
        assertSnapshot(reset(), 1_000_000, 1_000_000);
    }

    @ParameterizedTest(name = "{0}, fail={1}: {2}")
    @MethodSource("transferCases")
    void returnsObservedOutcomeAndEvidence(String mode, boolean fail, String outcome, long debit, long credit,
                                          List<String> events) {
        ResponseEntity<JsonNode> response = run(mode, fail);
        JsonNode result = ok(response);

        assertThat(result.path("requestId").asText()).isEqualTo(response.getHeaders().getFirst("X-Request-Id"));
        assertThat(result.path("mode").asText()).isEqualTo(mode);
        assertThat(result.path("failAfterDebit").asBoolean()).isEqualTo(fail);
        assertThat(result.path("amount").asLong()).isEqualTo(500_000);
        assertThat(result.path("outcome").asText()).isEqualTo(outcome);
        assertSnapshot(result.path("before"), 1_000_000, 1_000_000);
        assertSnapshot(result.path("after"), debit, credit);
        assertThat(result.path("events")).extracting(event -> event.path("stage").asText())
                .containsExactlyElementsOf(events);
        assertThat(result.path("events")).allSatisfy(event -> assertThat(event.path("description").asText()).isNotBlank());

        assertCommittedBalances(debit, credit);
        assertSnapshot(ok(http.getForEntity(PATH + "/accounts", JsonNode.class)), debit, credit);
        System.out.printf("Observed %s failAfterDebit=%s outcome=%s after=%s events=%s%n",
                mode, fail, result.path("outcome").asText(), result.path("after"), result.path("events"));
    }

    static Stream<Arguments> transferCases() {
        return Stream.of(
                Arguments.of("INDEPENDENT", true, "PARTIAL_COMMIT", 500_000L, 1_000_000L,
                        List.of("DEBIT_FLUSHED", "DEBIT_COMMITTED", "INJECTED_FAILURE")),
                Arguments.of("ATOMIC", true, "ROLLED_BACK", 1_000_000L, 1_000_000L,
                        List.of("DEBIT_FLUSHED", "INJECTED_FAILURE", "ROLLBACK_COMPLETED")),
                Arguments.of("INDEPENDENT", false, "COMMITTED", 500_000L, 1_500_000L,
                        List.of("DEBIT_FLUSHED", "DEBIT_COMMITTED", "CREDIT_FLUSHED", "CREDIT_COMMITTED", "COMMIT_COMPLETED")),
                Arguments.of("ATOMIC", false, "COMMITTED", 500_000L, 1_500_000L,
                        List.of("DEBIT_FLUSHED", "CREDIT_FLUSHED", "COMMIT_COMPLETED"))
        );
    }

    @Test
    void resetIsRepeatableAndOnlyTouchesTransactionAccounts() {
        ok(run("INDEPENDENT", true));
        assertSnapshot(reset(), 1_000_000, 1_000_000);
        assertSnapshot(reset(), 1_000_000, 1_000_000);
        assertCommittedBalances(1_000_000, 1_000_000);
        assertThat(jdbc.queryForObject("select count(*) from lab_department", Long.class)).isEqualTo(100L);
        assertThat(jdbc.queryForObject("select count(*) from lab_employee", Long.class)).isEqualTo(1_000L);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ATOMIC", "INDEPENDENT"})
    void insufficientFundsDoesNotWriteInEitherMode(String mode) {
        ok(run("ATOMIC", false));
        ok(run("ATOMIC", false));
        assertCommittedBalances(0, 2_000_000);

        JsonNode problem = problem(run(mode, false), HttpStatus.CONFLICT);
        assertThat(problem.path("type").asText()).isEqualTo("urn:springlab:problem:transaction-insufficient-funds");
        assertCommittedBalances(0, 2_000_000);
    }

    @Test
    void competingRequestsAreRejectedWhileARealDebitIsFlushed() throws Exception {
        CountDownLatch debitFlushed = new CountDownLatch(1);
        CountDownLatch releaseDebit = new CountDownLatch(1);
        doAnswer(invocation -> {
            invocation.callRealMethod();
            debitFlushed.countDown();
            if (!releaseDebit.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Test did not release the held debit");
            }
            return null;
        }).when(store).flush();

        try (var executor = Executors.newSingleThreadExecutor()) {
            var active = executor.submit(() -> run("INDEPENDENT", true));
            try {
                assertThat(debitFlushed.await(5, TimeUnit.SECONDS)).isTrue();
                assertCommittedBalances(1_000_000, 1_000_000);
                assertBusy(http.postForEntity(PATH + "/reset", null, JsonNode.class));
                assertBusy(http.getForEntity(PATH + "/accounts", JsonNode.class));
                assertBusy(run("ATOMIC", false));
            } finally {
                releaseDebit.countDown();
            }
            JsonNode after = ok(active.get(5, TimeUnit.SECONDS)).path("after");
            assertSnapshot(after, 500_000, 1_000_000);
            assertCommittedBalances(500_000, 1_000_000);
        }

        assertSnapshot(reset(), 1_000_000, 1_000_000);
    }

    @Test
    void invalidRequiredFieldsHaveFieldErrors() {
        JsonNode missing = problem(postJson("{}"), HttpStatus.BAD_REQUEST);
        assertThat(missing.path("errors").has("mode")).isTrue();
        assertThat(missing.path("errors").has("failAfterDebit")).isTrue();
        JsonNode nulls = problem(postJson("{\"mode\":null,\"failAfterDebit\":null}"), HttpStatus.BAD_REQUEST);
        assertThat(nulls.path("errors").has("mode")).isTrue();
        assertThat(nulls.path("errors").has("failAfterDebit")).isTrue();
        assertCommittedBalances(1_000_000, 1_000_000);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"mode\":\"OTHER\",\"failAfterDebit\":true}",
            "{\"mode\":0,\"failAfterDebit\":true}",
            "{\"mode\":\"ATOMIC\",\"failAfterDebit\":\"true\"}",
            "{\"mode\":\"ATOMIC\",\"failAfterDebit\":1}",
            "{\"mode\":\"ATOMIC\",\"failAfterDebit\":1.5}",
            "{\"mode\":\"ATOMIC\",\"failAfterDebit\":",
            "{\"mode\":\"ATOMIC\",\"failAfterDebit\":false} {}"
    })
    void invalidJsonIsRejectedWithoutWrites(String input) {
        problem(postJson(input), HttpStatus.BAD_REQUEST);
        assertCommittedBalances(1_000_000, 1_000_000);
    }

    @Test
    void preservesMethodAndMediaTypeErrors() {
        problem(http.getForEntity(PATH + "/run", JsonNode.class), HttpStatus.METHOD_NOT_ALLOWED);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.TEXT_PLAIN);
        problem(http.postForEntity(PATH + "/run", new HttpEntity<>("invalid", headers), JsonNode.class),
                HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    @Test
    void unexpectedFailureIsGenericAndUnlocksAfterRollback() {
        doAnswer(invocation -> {
            invocation.callRealMethod();
            throw new IllegalStateException("Internal failure detail");
        }).when(store).flush();

        JsonNode error = problem(run("ATOMIC", false), HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(error.toString()).doesNotContain("Internal failure detail", "IllegalStateException");
        assertCommittedBalances(1_000_000, 1_000_000);
        assertSnapshot(ok(http.getForEntity(PATH + "/accounts", JsonNode.class)), 1_000_000, 1_000_000);
    }

    private JsonNode reset() {
        return ok(http.postForEntity(PATH + "/reset", null, JsonNode.class));
    }

    private ResponseEntity<JsonNode> run(String mode, boolean fail) {
        return http.postForEntity(PATH + "/run", Map.of("mode", mode, "failAfterDebit", fail), JsonNode.class);
    }

    private ResponseEntity<JsonNode> postJson(String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return http.postForEntity(PATH + "/run", new HttpEntity<>(body, headers), JsonNode.class);
    }

    private void assertCommittedBalances(long debit, long credit) {
        assertThat(jdbc.queryForList("select balance from lab_account order by id", Long.class))
                .containsExactly(debit, credit);
    }

    private static void assertSnapshot(JsonNode snapshot, long debit, long credit) {
        assertThat(snapshot.path("total").asLong()).isEqualTo(debit + credit);
        JsonNode accounts = snapshot.path("accounts");
        assertThat(accounts.size()).isEqualTo(2);
        assertAccount(accounts.get(0), 1, "A", debit);
        assertAccount(accounts.get(1), 2, "B", credit);
    }

    private static void assertAccount(JsonNode account, long id, String label, long balance) {
        assertThat(account.path("id").asLong()).isEqualTo(id);
        assertThat(account.path("label").asText()).isEqualTo(label);
        assertThat(account.path("balance").asLong()).isEqualTo(balance);
    }

    private static JsonNode ok(ResponseEntity<JsonNode> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getFirst("X-Request-Id")).isNotBlank();
        return response.getBody();
    }

    private static void assertBusy(ResponseEntity<JsonNode> response) {
        assertThat(problem(response, HttpStatus.CONFLICT).path("type").asText())
                .isEqualTo("urn:springlab:problem:transaction-busy");
    }

    private static JsonNode problem(ResponseEntity<JsonNode> response, HttpStatus status) {
        assertThat(response.getStatusCode()).isEqualTo(status);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        JsonNode body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.path("status").asInt()).isEqualTo(status.value());
        assertThat(body.path("requestId").asText()).isEqualTo(response.getHeaders().getFirst("X-Request-Id")).isNotBlank();
        assertThat(body.has("trace")).isFalse();
        return body;
    }
}
