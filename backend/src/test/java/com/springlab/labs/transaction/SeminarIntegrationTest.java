package com.springlab.labs.transaction;

import java.io.ByteArrayInputStream;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;

@ActiveProfiles("seminar")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:springlab-seminar-test;DB_CLOSE_DELAY=-1",
        "springlab.seminar.local-http=true",
        "springlab.seminar.origin=http://127.0.0.1:5173",
        "springlab.seminar.participation-code=SampleEventCode",
        "springlab.seminar.max-sandboxes=2",
        "springlab.seminar.max-concurrent=2",
        "springlab.seminar.max-body-bytes=1024",
        "springlab.seminar.requests-per-minute=90",
        "springlab.seminar.session-requests-per-minute=25"
})
class SeminarIntegrationTest {
    private static final String SESSION = "/api/v1/session";
    private static final String TX = "/api/v1/labs/transaction/";
    private static final String JPA = "/api/v1/labs/jpa/";
    private static final String REST = "/api/v1/labs/rest/orders";
    private static final String ORIGIN = "http://127.0.0.1:5173";
    private static final String ORDER = """
            {"productId":1,"customerName":"Demo","quantity":1}
            """;

    @LocalServerPort private int port;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private SeminarSessions sessions;
    @Autowired private AdjustableClock clock;
    @MockitoSpyBean private AccountStore accounts;
    @MockitoSpyBean private AtomicTransferService atomic;

    private final JsonMapper json = JsonMapper.builder().build();

    @BeforeEach
    void freshMinuteAndRegistry() {
        clock.advance(Duration.ofHours(5));
        sessions.reclaimExpired();
        assertThat(owners()).isEmpty();
    }

    @Test
    void visitorsHaveIndependentAccountsAndCannotSelectAnotherOwner() throws Exception {
        try (Visitor a = connected(); Visitor b = connected()) {
            assertThat(owners()).isEmpty();
            assertBalances(a.get(TX + "accounts"), 1_000_000, 1_000_000);
            assertBalances(b.get(TX + "accounts"), 1_000_000, 1_000_000);
            assertThat(owners()).hasSize(2).doesNotContain("LOCAL_DEMO");
            assertThat(a.run("INDEPENDENT", true).json().path("outcome").asString()).isEqualTo("PARTIAL_COMMIT");
            assertBalances(b.get(TX + "accounts"), 1_000_000, 1_000_000);
            for (String owner : owners()) {
                assertBalances(b.send(TX + "accounts?sandboxId=" + owner, "GET",
                        HttpRequest.BodyPublishers.noBody(), "X-Sandbox-Id", owner), 1_000_000, 1_000_000);
            }
            assertBalances(a.get(TX + "accounts"), 500_000, 1_000_000);
            assertThat(b.run("ATOMIC", false).json().path("outcome").asString()).isEqualTo("COMMITTED");
            assertBalances(a.post(TX + "reset", ""), 1_000_000, 1_000_000);
            assertBalances(b.get(TX + "accounts"), 500_000, 1_500_000);
            assertThat(jdbc.queryForList("select count(*) from lab_account group by sandbox_id", Integer.class))
                    .containsExactlyInAnyOrder(2, 2);
            String owner = owners().getFirst();
            assertThatThrownBy(() -> jdbc.update("insert into lab_account (sandbox_id,id,label,balance) values (?,1,'A',1)", owner))
                    .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        }
    }

    @Test
    void bothSandboxesPreserveAllFourTransactionCases() throws Exception {
        try (Visitor a = connected(); Visitor b = connected()) {
            for (Visitor visitor : List.of(a, b)) {
                for (String mode : List.of("INDEPENDENT", "ATOMIC")) {
                    for (boolean fault : List.of(false, true)) {
                        assertBalances(visitor.post(TX + "reset", ""), 1_000_000, 1_000_000);
                        var response = visitor.run(mode, fault);
                        assertThat(response.status()).isEqualTo(200);
                        boolean rolledBack = fault && mode.equals("ATOMIC");
                        assertThat(response.json().path("outcome").asString())
                                .isEqualTo(!fault ? "COMMITTED" : rolledBack ? "ROLLED_BACK" : "PARTIAL_COMMIT");
                        assertSnapshot(response.json().path("after"), rolledBack ? 1_000_000 : 500_000,
                                fault ? 1_000_000 : 1_500_000);
                        assertThat(visitor.get(TX + "accounts").json()).isEqualTo(response.json().path("after"));
                    }
                }
            }
        }
    }

    @Test
    void sameSandboxIsBusyDuringLazyInitializationAndAnotherSandboxProgresses() throws Exception {
        try (Visitor a = connected(); Visitor b = connected(); var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var entered = new CountDownLatch(1);
            var release = new CountDownLatch(1);
            var first = new AtomicBoolean(true);
            doAnswer(invocation -> {
                if (first.getAndSet(false)) {
                    entered.countDown();
                    assertThat(release.await(8, TimeUnit.SECONDS)).isTrue();
                }
                return invocation.callRealMethod();
            }).when(accounts).initialize(any());
            var pending = executor.submit(() -> a.get(TX + "accounts"));
            try {
                assertThat(entered.await(8, TimeUnit.SECONDS)).isTrue();
                assertProblem(a.get(TX + "accounts"), 409, "transaction-busy");
                assertBalances(b.get(TX + "accounts"), 1_000_000, 1_000_000);
            } finally {
                release.countDown();
            }
            assertBalances(pending.get(8, TimeUnit.SECONDS), 1_000_000, 1_000_000);
            assertThat(jdbc.queryForList("select count(*) from lab_account group by sandbox_id", Integer.class))
                    .containsExactlyInAnyOrder(2, 2);
        }
    }

    @Test
    void activeTransactionsKeepTheirScopesAndDistinctSandboxesCanRunConcurrently() throws Exception {
        try (Visitor a = connected(); Visitor b = connected(); Visitor excess = new Visitor();
             var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            assertBalances(a.get(TX + "accounts"), 1_000_000, 1_000_000);
            assertBalances(b.get(TX + "accounts"), 1_000_000, 1_000_000);
            var entered = new CountDownLatch(2);
            var firstEntered = new CountDownLatch(1);
            var release = new CountDownLatch(1);
            doAnswer(invocation -> {
                entered.countDown();
                firstEntered.countDown();
                assertThat(release.await(8, TimeUnit.SECONDS)).isTrue();
                return invocation.callRealMethod();
            }).when(atomic).transfer(any(), anyLong(), anyBoolean(), anyList());
            var one = executor.submit(() -> a.run("ATOMIC", true));
            Future<Reply> two;
            try {
                assertThat(firstEntered.await(8, TimeUnit.SECONDS)).isTrue();
                assertProblem(a.post(TX + "reset", ""), 409, "transaction-busy");
                two = executor.submit(() -> b.run("ATOMIC", true));
                assertThat(entered.await(8, TimeUnit.SECONDS)).isTrue();
                assertProblem(excess.get(SESSION), 503, "seminar-busy");
                clock.advance(Duration.ofHours(5));
                sessions.reclaimExpired();
                assertThat(owners()).hasSize(2);
            } finally {
                release.countDown();
            }
            assertThat(one.get(8, TimeUnit.SECONDS).json().path("outcome").asString()).isEqualTo("ROLLED_BACK");
            assertThat(two.get(8, TimeUnit.SECONDS).json().path("outcome").asString()).isEqualTo("ROLLED_BACK");
            sessions.reclaimExpired();
            assertThat(owners()).isEmpty();
            assertProblem(a.get(TX + "accounts"), 401, "session-required");
            assertProblem(b.get(TX + "accounts"), 401, "session-required");
            assertThat(excess.connect().status()).isEqualTo(200);
        }
    }

    @Test
    void idleAndAbsoluteExpiryRequireReconnectAndReclaimRowsAndSlots() throws Exception {
        try (Visitor a = connected(); Visitor b = connected(); Visitor excess = new Visitor()) {
            assertBalances(a.get(TX + "accounts"), 1_000_000, 1_000_000);
            a.run("INDEPENDENT", true);
            assertProblem(excess.connect(), 503, "seminar-capacity");
            String token = a.csrf;
            assertThat(a.connect().status()).isEqualTo(200);
            assertThat(a.csrf).isEqualTo(token);
            clock.advance(Duration.ofMinutes(30));
            assertProblem(a.get(TX + "accounts"), 401, "session-required");
            sessions.reclaimExpired();
            assertThat(owners()).isEmpty();
            assertThat(a.connect().status()).isEqualTo(200);
            assertThat(a.csrf).isNotEqualTo(token);
            assertBalances(a.get(TX + "accounts"), 1_000_000, 1_000_000);
            for (int interval = 0; interval < 9; interval++) {
                clock.advance(Duration.ofMinutes(25));
                assertThat(a.get(TX + "accounts").status()).isEqualTo(200);
            }
            clock.advance(Duration.ofMinutes(15));
            assertProblem(a.get(TX + "accounts"), 401, "session-required");
            sessions.reclaimExpired();
            assertThat(owners()).isEmpty();
            assertProblem(b.get(TX + "accounts"), 401, "session-required");
        }
    }

    @Test
    void verifiesOriginCsrfOptionalCodeAndRejectsMalformedCookies() throws Exception {
        try (Visitor a = new Visitor(); Visitor other = new Visitor()) {
            assertThat(a.get(SESSION).json().path("mode").asString()).isEqualTo("seminar");
            assertThat(a.get("/actuator/health").status()).isEqualTo(200);
            assertThat(a.get("/actuator/env").status()).isEqualTo(404);
            assertThat(a.get("/h2-console/").status()).isEqualTo(404);
            assertProblem(a.get(TX + "accounts"), 401, "session-required");
            assertProblem(a.send(SESSION, "POST", HttpRequest.BodyPublishers.noBody(), "Origin", "https://other.invalid"), 403, "origin");
            assertProblem(a.send(SESSION, "POST", HttpRequest.BodyPublishers.noBody(), "Origin", ORIGIN), 403, "csrf");
            assertProblem(a.send(SESSION, "POST", HttpRequest.BodyPublishers.noBody(), "Origin", ORIGIN,
                    "X-SpringLab-Session", "connect"), 403, "participation-code");
            var connected = a.connect();
            assertThat(connected.status()).isEqualTo(200);
            assertThat(connected.headers().firstValue("Set-Cookie").orElseThrow())
                    .startsWith("SpringLabLocal=").contains("HttpOnly", "SameSite=Strict", "Path=/")
                    .doesNotContain("Secure", "Domain=");
            assertThat(a.csrf).matches("[A-Za-z0-9_-]{43}");
            assertProblem(a.send(TX + "reset", "POST", HttpRequest.BodyPublishers.noBody(), "Origin", ORIGIN), 403, "csrf");
            assertProblem(a.send(TX + "reset", "POST", HttpRequest.BodyPublishers.noBody(), "Origin", ORIGIN,
                    "X-SpringLab-CSRF", "wrong"), 403, "csrf");
            assertProblem(a.send(TX + "reset", "POST", HttpRequest.BodyPublishers.noBody(), "X-SpringLab-CSRF", a.csrf), 403, "origin");
            assertProblem(a.send(TX + "reset", "POST", HttpRequest.BodyPublishers.noBody(), "Origin", "null",
                    "X-SpringLab-CSRF", a.csrf), 403, "origin");
            assertProblem(other.send(TX + "accounts", "GET", HttpRequest.BodyPublishers.noBody(),
                    "Cookie", "SpringLabLocal=malformed"), 401, "session-required");
            assertProblem(other.send(TX + "accounts", "GET", HttpRequest.BodyPublishers.noBody(),
                    "Cookie", "SpringLabLocal=" + "j".repeat(43)), 401, "session-required");
            assertThat(owners()).isEmpty();
        }
    }

    @Test
    void rateLimitsPerVisitorAndGloballyWithoutTrustingForwardedAddresses() throws Exception {
        try (Visitor a = connected(); Visitor b = connected()) {
            for (int i = 0; i < 25; i++) {
                assertThat(a.get(TX + "accounts").status()).isEqualTo(200);
            }
            var limited = a.send(TX + "accounts", "GET", HttpRequest.BodyPublishers.noBody(),
                    "X-Forwarded-For", "192.0.2.88");
            assertProblem(limited, 429, "seminar-rate");
            assertThat(limited.headers().firstValue("Retry-After")).isPresent();
            assertThat(b.get(TX + "accounts").status()).isEqualTo(200);
            for (int i = 0; i < 61; i++) {
                assertThat(b.get(SESSION).status()).isEqualTo(200);
            }
            assertProblem(b.get(SESSION), 429, "seminar-rate");
            assertThat(b.get("/actuator/health").status()).isEqualTo(200);
        }
    }

    @Test
    void boundsKnownAndChunkedBodiesAndRetainsRestAndJpaBehavior() throws Exception {
        try (Visitor a = connected()) {
            assertProblem(a.post(REST, " ".repeat(1025)), 413, "body-limit");
            var chunked = HttpRequest.BodyPublishers.ofInputStream(() ->
                    new ByteArrayInputStream(" ".repeat(1200).getBytes(StandardCharsets.UTF_8)));
            assertProblem(a.send(REST, "POST", chunked, "Origin", ORIGIN, "X-SpringLab-CSRF", a.csrf,
                    "Content-Type", "application/json"), 413, "body-limit");
            assertThat(a.post(REST, ORDER).json().path("trace").valueStream().map(n -> n.path("stage").asString()))
                    .containsExactly("FILTER_ENTER", "HANDLER_SELECTED", "CONTROLLER_ENTER", "SERVICE_ENTER");
            assertThat(a.post(REST, ORDER.replace(":1}", ":-1}")).json().path("trace").valueStream()
                    .map(n -> n.path("stage").asString())).containsExactly("FILTER_ENTER", "HANDLER_SELECTED", "VALIDATION_REJECTED");
            for (int size : List.of(10, 50, 100)) {
                var compare = a.post(JPA + "compare", "{\"departmentCount\":" + size + "}");
                assertThat(compare.status()).isEqualTo(200);
                assertThat(compare.json().path("sameResult").asBoolean()).isTrue();
                assertThat(compare.json().path("naive").path("selectCount").asInt()).isEqualTo(size + 1);
                assertThat(compare.json().path("optimized").path("selectCount").asInt()).isEqualTo(1);
            }
            assertThat(owners()).isEmpty();
            assertThat(jdbc.queryForObject("select count(*) from lab_employee", Integer.class)).isEqualTo(1000);
        }
    }

    @Test
    void hostedConfigurationFailsClosed() {
        MockEnvironment environment = new MockEnvironment().withProperty("server.address", "127.0.0.1")
                .withProperty("server.port", "8080");
        assertThatThrownBy(() -> new SeminarSettings(environment)).isInstanceOf(IllegalStateException.class);
        environment.setProperty("springlab.seminar.origin", "http://example.invalid");
        assertThatThrownBy(() -> new SeminarSettings(environment)).isInstanceOf(IllegalStateException.class);
        environment.setProperty("springlab.seminar.origin", "https://example.invalid");
        assertThat(new SeminarSettings(environment).cookieName()).isEqualTo("__Host-SpringLab");
        environment.setActiveProfiles("demo", "seminar");
        assertThatThrownBy(() -> new SeminarSettings(environment)).isInstanceOf(IllegalStateException.class);
    }

    private List<String> owners() {
        return jdbc.queryForList("select distinct sandbox_id from lab_account order by sandbox_id", String.class);
    }

    private Visitor connected() throws Exception {
        Visitor visitor = new Visitor();
        assertThat(visitor.connect().status()).isEqualTo(200);
        return visitor;
    }

    private static void assertBalances(Reply reply, int debit, int credit) {
        assertThat(reply.status()).isEqualTo(200);
        assertSnapshot(reply.json(), debit, credit);
    }

    private static void assertSnapshot(JsonNode snapshot, int debit, int credit) {
        assertThat(snapshot.path("accounts").valueStream().map(n -> n.path("balance").asInt()))
                .containsExactly(debit, credit);
        assertThat(snapshot.path("accounts").valueStream().map(n -> n.path("label").asString())).containsExactly("A", "B");
        assertThat(snapshot.path("total").asInt()).isEqualTo(debit + credit);
    }

    private static void assertProblem(Reply reply, int status, String type) {
        assertThat(reply.status()).isEqualTo(status);
        assertThat(reply.json().path("type").asString()).isEqualTo("urn:springlab:problem:" + type);
        assertThat(reply.json().path("requestId").asString()).isEqualTo(reply.headers().firstValue("X-Request-Id").orElseThrow());
    }

    private record Reply(int status, JsonNode json, java.net.http.HttpHeaders headers) {
    }

    private final class Visitor implements AutoCloseable {
        private final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .cookieHandler(new CookieManager()).build();
        private String csrf;

        Reply connect() throws Exception {
            var reply = send(SESSION, "POST", HttpRequest.BodyPublishers.noBody(), "Origin", ORIGIN,
                    "X-SpringLab-Session", "connect", "X-SpringLab-Code", "SampleEventCode");
            if (reply.status() == 200) {
                csrf = reply.json().path("csrfToken").asString();
            }
            return reply;
        }

        Reply get(String route) throws Exception {
            return send(route, "GET", HttpRequest.BodyPublishers.noBody());
        }

        Reply run(String mode, boolean fail) throws Exception {
            return post(TX + "run", "{\"mode\":\"" + mode + "\",\"failAfterDebit\":" + fail + "}");
        }

        Reply post(String route, String body) throws Exception {
            return send(route, "POST", HttpRequest.BodyPublishers.ofString(body),
                    "Origin", ORIGIN, "X-SpringLab-CSRF", csrf, "Content-Type", "application/json");
        }

        Reply send(String route, String method, HttpRequest.BodyPublisher body, String... headers) throws Exception {
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + route))
                    .timeout(Duration.ofSeconds(10)).method(method, body);
            if (headers.length > 0) {
                request.headers(headers);
            }
            var response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
            return new Reply(response.statusCode(), response.body().isBlank() ? null : json.readTree(response.body()), response.headers());
        }

        @Override
        public void close() {
            client.close();
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedTime {
        @Bean @Primary
        AdjustableClock adjustableClock() {
            return new AdjustableClock();
        }
    }

    static final class AdjustableClock extends Clock {
        private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T08:00:00Z"));

        void advance(Duration duration) {
            now.updateAndGet(current -> current.plus(duration));
        }

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(instant(), zone); }
        @Override public Instant instant() { return now.get(); }
    }
}
