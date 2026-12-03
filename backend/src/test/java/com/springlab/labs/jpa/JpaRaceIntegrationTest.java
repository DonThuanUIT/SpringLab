package com.springlab.labs.jpa;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;

import tools.jackson.databind.JsonNode;
import com.springlab.labs.jpa.JpaQueryService.DepartmentData;
import com.springlab.labs.jpa.JpaQueryService.EmployeeData;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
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
import org.springframework.orm.jpa.EntityManagerHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;

@ActiveProfiles("demo")
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:springlab-jpa-test;DB_CLOSE_DELAY=-1")
class JpaRaceIntegrationTest {
    private static final String PATH = "/api/v1/labs/jpa";

    @Autowired
    private TestRestTemplate http;

    @Autowired
    private SqlCapture capture;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @MockitoSpyBean
    private JpaQueryService queries;

    @Test
    void datasetEndpointReadsCountsFromTheSeed() {
        assertDataset();
    }

    @ParameterizedTest
    @ValueSource(ints = {10, 50, 100})
    void measuresBothStrategiesOnRealData(int size) {
        JsonNode result = assertComparison(compare(size), size);
        var expected = IntStream.rangeClosed(1, size)
                .mapToObj(departmentId -> new DepartmentData(departmentId, "Department " + departmentId,
                        IntStream.rangeClosed((departmentId - 1) * 10 + 1, departmentId * 10)
                                .mapToObj(employeeId -> new EmployeeData(employeeId, "Employee " + employeeId))
                                .toList()))
                .toList();
        assertThat(queries.naive(size)).isEqualTo(expected);
        assertThat(queries.joinFetch(size)).isEqualTo(expected);

        System.out.printf(Locale.ROOT,
                "Observed JPA departments=%d employees=%d naive=%d SELECTs %.3f ms optimized=%d SELECTs %.3f ms sameResult=%s%n",
                result.path("departmentCount").asInt(), result.path("employeeCount").asInt(),
                result.path("naive").path("selectCount").asInt(), result.path("naive").path("durationMs").asDouble(),
                result.path("optimized").path("selectCount").asInt(), result.path("optimized").path("durationMs").asDouble(),
                result.path("sameResult").asBoolean());
    }

    @Test
    void comparesContentEvenWhenDepartmentAndEmployeeCountsMatch() {
        doAnswer(invocation -> {
            @SuppressWarnings("unchecked")
            var actual = (List<DepartmentData>) invocation.callRealMethod();
            var altered = new ArrayList<>(actual);
            DepartmentData first = actual.getFirst();
            var employees = new ArrayList<>(first.employees());
            EmployeeData original = employees.getFirst();
            employees.set(0, new EmployeeData(original.id(), "Changed employee name"));
            altered.set(0, new DepartmentData(first.id(), first.name(), List.copyOf(employees)));
            return List.copyOf(altered);
        }).when(queries).joinFetch(10);

        JsonNode result = body(compare(10), HttpStatus.OK);
        assertThat(result.path("departmentCount").asInt()).isEqualTo(10);
        assertThat(result.path("employeeCount").asInt()).isEqualTo(100);
        assertThat(result.path("sameResult").isBoolean()).isTrue();
        assertThat(result.path("sameResult").asBoolean()).isFalse();
        assertStrategy(result.path("naive"), "NAIVE", 11);
        assertStrategy(result.path("optimized"), "JOIN_FETCH", 1);
    }

    @Test
    void repeatedComparisonsStartWithEmptyCapturesAndLeaveDatasetIntact() {
        JsonNode first = assertComparison(compare(10), 10);
        assertDataset();
        JsonNode larger = assertComparison(compare(100), 100);
        JsonNode repeated = assertComparison(compare(10), 10);

        assertThat(first.path("requestId").asText()).isNotEqualTo(larger.path("requestId").asText());
        assertThat(first.path("requestId").asText()).isNotEqualTo(repeated.path("requestId").asText());
        assertThat(repeated.path("naive").path("sqlStatements")).isEqualTo(first.path("naive").path("sqlStatements"));
        assertDataset();
    }

    @Test
    void overlappingHttpRequestsKeepTheirOwnSqlSamples() throws Exception {
        CountDownLatch bothCaptured = new CountDownLatch(2);
        CountDownLatch release = new CountDownLatch(1);
        doAnswer(invocation -> {
            Object result = invocation.callRealMethod();
            bothCaptured.countDown();
            if (!release.await(12, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Test did not release the overlapping requests");
            }
            return result;
        }).when(queries).naive(anyInt());

        try (var executor = Executors.newFixedThreadPool(2)) {
            var small = executor.submit(() -> compare(10));
            var large = executor.submit(() -> compare(100));
            try {
                assertThat(bothCaptured.await(8, TimeUnit.SECONDS)).isTrue();
                assertDataset();
            } finally {
                release.countDown();
            }

            JsonNode smallResult = assertComparison(small.get(8, TimeUnit.SECONDS), 10);
            JsonNode largeResult = assertComparison(large.get(8, TimeUnit.SECONDS), 100);
            assertThat(smallResult.path("requestId").asText()).isNotEqualTo(largeResult.path("requestId").asText());
        }
    }

    @Test
    void failedCaptureClearsThreadStateBeforeTheNextRealQuery() {
        IllegalStateException fault = new IllegalStateException("deliberate test failure");
        assertThatThrownBy(() -> capture.measure(() -> {
            assertThat(queries.naive(10)).hasSize(10);
            throw fault;
        })).isSameAs(fault);

        assertThat(queries.naive(50)).hasSize(50);
        var recovered = capture.measure(() -> queries.joinFetch(100));
        assertThat(recovered.result()).hasSize(100);
        assertThat(recovered.selectCount()).isOne();
        assertThat(recovered.sqlStatements()).singleElement().asString().containsIgnoringCase(" join ");
        assertThat(recovered.sqlTruncated()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"departmentCount\":null}", "{\"departmentCount\":0}",
            "{\"departmentCount\":11}", "{\"departmentCount\":101}"})
    void rejectsMissingOrUnsupportedSizesWithFieldErrors(String input) {
        JsonNode problem = assertBadRequest(input);
        assertThat(problem.path("errors").path("departmentCount").isArray()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"departmentCount\":\"10\"}", "{\"departmentCount\":10.0}",
            "{\"departmentCount\":50.5}", "{\"departmentCount\":true}", "{\"departmentCount\":"})
    void rejectsCoercedOrMalformedInput(String input) {
        assertBadRequest(input);
    }

    @Test
    void bothStrategyCallsUseDistinctReadOnlyPersistenceContexts() {
        AtomicReference<PersistenceContext> naiveContext = new AtomicReference<>();
        AtomicReference<PersistenceContext> optimizedContext = new AtomicReference<>();
        doAnswer(invocation -> {
            naiveContext.set(readOnlyContext());
            return invocation.callRealMethod();
        }).when(queries).naive(10);
        doAnswer(invocation -> {
            optimizedContext.set(readOnlyContext());
            return invocation.callRealMethod();
        }).when(queries).joinFetch(10);

        assertComparison(compare(10), 10);
        assertThat(naiveContext.get()).isNotNull();
        assertThat(optimizedContext.get()).isNotNull();
        assertThat(optimizedContext.get().holder()).isNotSameAs(naiveContext.get().holder());
        assertThat(optimizedContext.get().entityManager()).isNotSameAs(naiveContext.get().entityManager());
    }

    private PersistenceContext readOnlyContext() {
        assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isTrue();
        assertThat(TransactionSynchronizationManager.isCurrentTransactionReadOnly()).isTrue();
        EntityManagerHolder holder = (EntityManagerHolder)
                TransactionSynchronizationManager.getResource(entityManagerFactory);
        assertThat(holder).isNotNull();
        // Spring Framework 7 releases the EntityManager from the holder during cleanup.
        return new PersistenceContext(holder, holder.getEntityManager());
    }

    private record PersistenceContext(EntityManagerHolder holder, EntityManager entityManager) {
    }

    private void assertDataset() {
        JsonNode dataset = body(http.getForEntity(PATH + "/dataset", JsonNode.class), HttpStatus.OK);
        assertThat(dataset.size()).isEqualTo(3);
        assertThat(dataset.path("departmentCount").asInt()).isEqualTo(100);
        assertThat(dataset.path("employeesPerDepartment").asInt()).isEqualTo(10);
        assertThat(dataset.path("employeeCount").asInt()).isEqualTo(1000);
    }

    private ResponseEntity<JsonNode> compare(int size) {
        return http.postForEntity(PATH + "/compare", Map.of("departmentCount", size), JsonNode.class);
    }

    private JsonNode assertBadRequest(String input) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<JsonNode> response = http.postForEntity(PATH + "/compare",
                new HttpEntity<>(input, headers), JsonNode.class);
        JsonNode problem = body(response, HttpStatus.BAD_REQUEST);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(problem.path("status").asInt()).isEqualTo(400);
        assertThat(problem.path("requestId").asText()).isEqualTo(response.getHeaders().getFirst("X-Request-Id"));
        return problem;
    }

    private static JsonNode assertComparison(ResponseEntity<JsonNode> response, int size) {
        JsonNode comparison = body(response, HttpStatus.OK);
        assertThat(comparison.path("requestId").asText()).isEqualTo(response.getHeaders().getFirst("X-Request-Id"));
        assertThat(comparison.path("departmentCount").asInt()).isEqualTo(size);
        assertThat(comparison.path("employeeCount").asInt()).isEqualTo(size * 10);
        assertThat(comparison.path("sameResult").asBoolean()).isTrue();
        assertThat(comparison.has("departments")).isFalse();

        JsonNode naive = comparison.path("naive");
        JsonNode optimized = comparison.path("optimized");
        assertStrategy(naive, "NAIVE", size + 1);
        assertStrategy(optimized, "JOIN_FETCH", 1);
        assertThat(naive.path("sqlStatements").get(0).asText()).containsIgnoringCase("lab_department");
        assertThat(naive.path("sqlStatements").get(1).asText()).containsIgnoringCase("lab_employee");
        assertThat(optimized.path("sqlStatements").get(0).asText()).containsIgnoringCase("left join");
        return comparison;
    }

    private static void assertStrategy(JsonNode result, String strategy, int selectCount) {
        assertThat(result.path("strategy").asText()).isEqualTo(strategy);
        assertThat(result.path("selectCount").asInt()).isEqualTo(selectCount);
        assertThat(result.path("durationMs").isNumber()).isTrue();
        assertThat(result.path("durationMs").asDouble()).isFinite().isNotNegative();
        assertThat(result.path("sqlTruncated").isBoolean()).isTrue();
        assertThat(result.path("sqlTruncated").asBoolean()).isFalse();
        JsonNode statements = result.path("sqlStatements");
        assertThat(statements).hasSize(selectCount).allSatisfy(statement -> {
            String sql = statement.asText();
            assertThat(sql.stripLeading()).startsWithIgnoringCase("select");
            assertThat(sql).doesNotContainIgnoringCase("lab_account");
            assertThat(sql.length()).isLessThanOrEqualTo(2_000);
        });
    }

    private static JsonNode body(ResponseEntity<JsonNode> response, HttpStatus expected) {
        assertThat(response.getStatusCode()).as("Response body: %s", response.getBody()).isEqualTo(expected);
        assertThat(response.getHeaders().getFirst("X-Request-Id")).isNotBlank();
        return response.getBody();
    }
}
