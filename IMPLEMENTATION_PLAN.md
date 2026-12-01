# SpringLab implementation plan

Phase 0 review · 2026-12-01

## Scope and feasibility

P0 covers Dashboard (M00), Request Journey (M02), Transaction Disaster (M03), and JPA Performance Race (M04). A single engineer can reasonably target one eight-hour session if the wrapper, dependency downloads, and both local servers work in the first 30 minutes. The estimate is 6 hours 15 minutes to a release candidate, leaving 1 hour 45 minutes for fixes and rehearsal. Reserve at least 45 minutes for rehearsal. The critical path runs through Maven/npm setup, transaction correctness, deterministic JPA counts, and browser integration. If setup slips, reduce layout polish and optional UI affordances while preserving the acceptance gates. P1 and P2 are outside this implementation plan.

## Scaffold and directory structure

Preserve the existing repository. Create a single Spring Boot Maven project in `backend/` and a single React SPA in `frontend/`; the browser calls the backend through Vite. Generate the official Maven Wrapper with Unix and Windows launchers, pin the distribution and checksum, and commit the wrapper files. Create a minimal React/TypeScript scaffold with exact direct package pins and commit `package-lock.json`. Validate from a clean install with `npm ci`. Add targeted ignores for build output and local tooling as part of the scaffold.

```text
SpringLab/
  AGENTS.md, README.md, docs/
  IMPLEMENTATION_PLAN.md, IMPLEMENTATION_STATUS.md, DECISIONS.md
  backend/
    pom.xml, mvnw, mvnw.cmd, .mvn/wrapper/
    src/main/java/com/springlab/
      SpringLabApplication.java
      common/                 request IDs, problem details, trace utilities
      config/                 demo setup and SQL inspector registration
      labs/{catalog,rest,transaction,jpa}/
    src/main/resources/{application.yml,application-demo.yml}
    src/test/java/com/springlab/   feature integration tests
  frontend/
    package.json, package-lock.json, vite.config.ts, tsconfig.json
    src/{components,layouts,pages,labs,services,types}/
```

Use Java 21, the Spring Boot 3.5.16 parent, Spring MVC, Bean Validation, Data JPA, H2, Actuator, and Boot Starter Test. Use the Boot-managed Hibernate and H2 versions. Target Maven 3.9.16 with Wrapper 3.3.4. Use Node 24 LTS and npm, React, Vite, TypeScript, Tailwind's Vite integration, and browser-history routing. Build the query count chart with CSS. See [DECISIONS.md](DECISIONS.md) for the version choices and scaffold gates.

## Implementation phases and module dependencies

1. **0:00–0:30 · Scaffold, health, seed.** Prove the exact dependency pins resolve, the wrapper runs on Java 21, the frontend installs and builds, and both servers bind to `127.0.0.1` on ports 8080 and 5173. Proxy `/api` and `/actuator/health` to the backend. Require the `demo` profile for labs and seeding. Initialize the H2 schema and commit deterministic seeds for two 1M VND accounts and 100 departments with 10 employees each. Test health, profile gating, and seed shape. Set health-only exposure, disable the H2 console and Open Session in View, and suppress exception details.
2. **0:30–1:45 · Transaction backend.** Depends on committed account seeds and the common request ID and error plumbing. A nontransactional orchestrator owns the shared `tryLock` for accounts, reset, and run. Use separate proxied debit and credit methods with `REQUIRES_NEW` and a separate atomic transfer method. Flush each write, let the exact unchecked injected failure cross the atomic proxy, and record transaction completion after proxy return or the expected rollback. Read snapshots through a separate read-only bean and verify the outcome against fresh balances. Test the complete four-case matrix plus validation, insufficient funds, repeatable reset, and lock contention before continuing.
3. **1:45–3:00 · JPA backend.** Depends on the shared demo profile, H2 wiring, and department/employee seed. It has no dependency on the transaction lab's accounts or lock. Run the lazy traversal and `LEFT JOIN FETCH` through separate fresh read-only `REQUIRES_NEW` invocations. Compare ordered canonical DTOs. Bind the real `StatementInspector` capture to each synchronous invocation and clear it in `finally`. Record all observed SELECTs and bound the SQL sample to 120 entries and 2,000 characters per statement. Measure elapsed milliseconds with `System.nanoTime()` around the proxied invocation, including transaction and DTO mapping. Verify the exact query counts at each size, equality, truncation behavior where applicable, and capture isolation.
4. **3:00–3:45 · REST backend.** Depends on MVC, validation, and common problem handling. Record actual filter, handler, controller, service, and rejection events at their execution points. Validate the DTO before controller entry. Return recorded stages, real status, and problem details. Keep the exercise in memory and test valid, invalid, and malformed payloads plus standard HTTP errors.
5. **3:45–5:15 · Dashboard and lab UI.** Depends on the verified backend endpoints. Build the shared dark Vietnamese interface, real health and catalog, direct routes for P0, and disabled Coming soon entries for P1/P2. Use relative `fetch` calls and page-local state. Render real response status, problem details, snapshots, SQL, and traces. Disable actions while pending, handle non-JSON or unreachable responses, and discard stale responses on navigation. Keep source excerpts tied to the implemented methods. Check keyboard controls, status announcements, 1280×720 and 1440×900 layouts, refresh, and a basic narrow layout.
6. **5:15–6:15 · Full P0 verification and delivery.** Run the full backend suite, clean frontend install and build, and real browser smoke. Verify restart, loopback listeners, restricted exposure, and offline operation after setup. Update README with verified startup, reset, and test commands and the five-minute demo. Record actual test results and observed evidence in the status file.
7. **6:15–8:00 · Fixes and rehearsal.** Fix defects against the gates. Rehearse health, valid and invalid REST, the two injected transaction failure modes with resets, and JPA at 10 and 100 departments. Keep at least 45 minutes for rehearsal. A missing browser run or failing gate leaves P0 open.

## Testing strategy and P0 acceptance mapping

Use `@SpringBootTest` with MockMvc, demo profile, and isolated real H2 databases for the backend acceptance tests. Avoid a test-managed transaction around the transaction and JPA cases. Run focused suites after each backend slice, then rerun the full suite. Use a running backend and Vite instance for the final smoke. Record commands, exit status, test totals, browser steps, and observed snapshots and SELECT counts. Counts and balances below are acceptance expectations.

- **AC00 · Dashboard health.** Open through Vite with the backend stopped, then start it and retry. Observe unavailable followed by actual Actuator UP. Verify `/api/v1/labs` advertises the implemented modules.
- **AC01 · Valid REST.** Assert HTTP 200 and the actual ordered filter, handler, controller, and service stages, with request ID and elapsed milliseconds.
- **AC02 · Invalid REST.** Exercise negative quantity and blank name. Assert HTTP 400, field errors, and absence of controller/service events. Cover null required fields and boundary values during REST verification.
- **AC03 · Malformed REST.** Assert HTTP 400 with parse rejection and no leaked stack trace. Verify 404, 405, 415, response content type, and request IDs as adjacent API contract checks.
- **AC04 · Independent failure.** Reset to A/B at 1M VND each, run with injection, and assert committed A/B 500k/1M, total 1.5M, `PARTIAL_COMMIT`, and the observed commit/injection events.
- **AC05 · Atomic failure.** Reset and repeat the injection in atomic mode. Assert fresh committed A/B 1M/1M, total 2M, `ROLLED_BACK`, and the flush/failure/rollback events.
- **AC06 · Both successful modes.** Reset before each mode. Assert A/B 500k/1.5M, total 2M, `COMMITTED`, and matching events.
- **AC07 · Insufficient funds and locking.** Exhaust A through real lab operations, assert HTTP 409 and unchanged fresh state. Use a bounded latch to hold a real run inside the locked section while a separate reset competes. Assert 409 and verify final DB state after release. Also verify GET snapshot follows the chosen lock policy.
- **AC08 · JPA comparison.** Assert canonical DTO equality and 11/51/101 observed SELECTs at 10/50/100 departments versus 1 for each fetch join. Confirm dataset shape and validate allowed request sizes. Do not assert latency rankings.
- **AC09 · JPA isolation.** Repeat comparisons at different sizes; verify each SQL capture starts clean and excludes unrelated work. Exercise cleanup on exception and independence across threads in focused capture tests.
- **AC10 · Real frontend evidence.** Exercise all three lab UIs through the proxy. Confirm REST errors and trace, fresh before/after balances and reset, SQL and timings. Stop the backend and verify the UI surfaces the failure. Refresh each direct lab route and confirm loading, pending, and error behavior.
- **AC11 · Builds and UI smoke.** Run `backend/mvnw.cmd test`, `npm.cmd ci`, and `npm.cmd run build` from the appropriate directories on Windows. Perform the live browser smoke described above. Document browser availability and evidence.
- **AC12 · Restart and startup.** Follow the final README from a stopped state, change balances, restart the backend process, and verify the account baseline and dataset seed. Rehearse once offline after installation using cached dependencies and installed packages.
- **AC15 · Local exposure.** Check listener addresses for both ports and confirm health works with details hidden. Check that other Actuator endpoints, discovery links, and the H2 console are unavailable. Start without `demo` and confirm lab endpoints are unavailable.

AC13 and AC14 belong to P1. AC16 belongs to P2.

## Risks and mitigations

- **Toolchain and downloads.** Select the installed JDK 21 explicitly, reuse the matching Maven distribution where possible, and resolve dependencies before lab work. Check npm peer dependencies and native Windows build packages with the clean frontend build. Diagnose cache or registry failures before treating the timeline as viable.
- **Transactional false positives.** A test-managed transaction, stale persistence context, or self-invocation can conceal the difference between flush and commit. Test through real proxies with a fresh snapshot and assert events as well as balances.
- **Quantity coercion and MVC stage accuracy.** Verify how the chosen Jackson version handles fractional numbers, numeric strings, and invalid tokens. Keep integer/Boolean input rules and trace placement consistent with the HTTP contract.
- **N+1 drift or misleading timings.** Disable OSIV, batching, and caches as specified. Capture on the invoking thread, sort DTOs deterministically and compare values. Label timings as local invocation elapsed time and SELECT counts as ORM observations.
- **Demo presentation and state.** Keep formatting and the count chart simple, use system font fallbacks, and reset before each transaction example. Check snippet correspondence, projector readability, direct routes, and visible network errors in rehearsal.
