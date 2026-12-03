# SpringLab implementation status

2026-12-01 · **Phases 0–5 complete. Phase 6 remains open for the network-disconnected rehearsal.**

## Milestones

- [x] Read `AGENTS.md`, `README.md`, and all five specifications under `docs/`.
- [x] Inventory the repository and inspect Windows, Java, Maven, Node/npm, Git, and browser availability.
- [x] Check candidate dependency metadata and record assumptions, risks, and acceptance mapping in [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md) and [DECISIONS.md](DECISIONS.md).
- [x] Scaffold Maven Wrapper and frontend lockfile. Resolve dependencies, start both services, verify health and seed.
- [x] Implement and verify the Transaction Disaster backend (AC04–AC07).
- [x] Implement and verify the JPA Performance Race backend (AC08–AC09).
- [x] Implement and verify the Request Journey backend (AC01–AC03).
- [x] Integrate Dashboard and the three lab UIs (AC00, AC10).
- [x] Verify clean builds, live browser integration and loopback exposure (AC11, AC15). Update README with verified commands and rehearse the three core experiments.
- [ ] Finish the network-disconnected rehearsal for AC12. Restart and cached-dependency startup passed.

P1 (Bean Explorer, Security Arena, enhanced health) and P2 (AI Backend Doctor) are deferred. The three P0 labs are integrated locally. Full P0 delivery rehearsal remains open.

## Observed environment and commands

- **Repository.** `Get-Location`, `rg --files --hidden -g '!.git/**'`, and `git status --short --branch` showed `D:\WorkSpace\SpringLab`, only `AGENTS.md`, `README.md`, and the five specification files, with a clean `master` at the start. There was no project wrapper or package manifest.
- **OS and shell.** `[System.Runtime.InteropServices.RuntimeInformation]::OSDescription` returned `Microsoft Windows 10.0.26300`. The Windows registry reported display version `26H2`, build `26300.10075`, and product string `Windows 10 Home Single Language`. Maven reported `windows 11` and `amd64`. Use the build and architecture as the machine identifiers across those naming differences. `$PSVersionTable.PSVersion.ToString()` reported PowerShell 7.6.9. Windows PowerShell was also used for direct executable checks.
- **Java.** `where.exe java` and `where.exe javac` found Oracle `javapath` shims. `JAVA_HOME` was empty in the inspection shell. Direct `java.exe -version` and `javac.exe -version` under `C:/Program Files/Java/jdk-21.0.12.1/bin/` verified Oracle JDK 21.0.12.1 LTS and its compiler. A direct launch under `C:/Program Files/Java/jdk-25.0.4.1/bin/` also verified Java 25.0.4.1 LTS. Use the explicit JDK 21 path for the project.
- **Maven.** `where.exe mvn` reported no matching command. `Get-ChildItem -LiteralPath "$env:USERPROFILE/.m2/wrapper/dists/apache-maven-3.9.16" -Filter mvn.cmd -Recurse -File` found the local distribution. After setting `JAVA_HOME` for that shell to the JDK 21 path, running the located `mvn.cmd -v` exited 0 with Apache Maven 3.9.16 and Java 21.0.12.1. The default local repository listed Spring Boot parent 4.1.1 only, so do not assume Boot 3.5.16 is cached there.
- **Frontend and Git.** Direct `node.exe --version` and `npm.cmd --version` under `C:/Program Files/nodejs/` returned `v24.21.0` and `11.19.0`. `git.exe --version` under `C:/Program Files/Git/cmd/` returned `2.55.0.windows.5`. The version checks exited 0. On Windows use `npm.cmd` for the documented commands.
- **Supporting tools and ports.** `curl.exe --version` reported 8.23.0 and `rg --version` reported 15.2.0. Edge `msedge.exe` was found under `C:/Program Files (x86)/Microsoft/Edge/Application/` and its file version was 158.0.4370.45. The browser was not launched. `netstat -ano -p tcp` filtered for ports 5173/8080 showed no matching listeners at inspection time. Check again at startup.
- **Registry access.** The initial restricted `curl.exe -fsS --max-time 4 https://registry.npmjs.org/react/latest` returned curl exit 6, a DNS failure. The follow-up outside that restriction returned npm metadata for all ten proposed packages and HTTP 200 for `curl.exe -fsSI` on `spring-boot-starter-parent-3.5.16.pom` in Maven Central. The follow-up exited 0. This verifies metadata access via that route. Dependency downloads from normal build commands still need verification.

## Phase 0 version decisions and checks

Use JDK 21.0.12.1, Maven 3.9.16 via Wrapper 3.3.4, Spring Boot 3.5.16 (managed Hibernate ORM 6.6.53.Final and H2 2.3.232), Node 24.21.0, and npm 11.19.0. Proposed frontend pins are React/React DOM 19.3.1, Vite 8.4.0 and React plugin 6.3.0, TypeScript 7.0.2, Tailwind and its Vite plugin 4.3.5, React Router DOM 7.18.7, React types 19.3.3, and React DOM types 19.3.0. See [DECISIONS.md](DECISIONS.md) for compatibility details.

- **First scaffold gate.** Generate the project wrapper, run it on Java 21, resolve the full Maven and npm dependency sets, and start both services. No globally installed Maven is required given the verified local distribution for bootstrap. A restricted shell may require registry access for initial setup.
- **Build and runtime evidence.** No application build, test, server start, browser smoke, transaction run, SQL measurement, or offline rehearsal was performed in Phase 0. There are no test counts or observed lab outcomes to report.
- **Feasibility.** One night is a reasonable estimate if the first scaffold gate fits in 30 minutes. Track actual elapsed time against the plan and keep at least 45 minutes for rehearsal.

## Phase 1 delivery · 2026-12-01

**Verification gate passed.** Spring Boot and Vite both ran on loopback. Phase 1 includes the shared infrastructure, the overview health UI, and catalog availability. Transaction, JPA, and REST lab behavior remains pending, along with P1 and P2.

### Commands and results

- **Java and Java home.** Set `JAVA_HOME` to `C:/Program Files/Java/jdk-21.0.12.1` and prepended its `bin` to the shell path. `java.exe -version` and `javac.exe -version` from that directory reported 21.0.12.1 and exited 0. `node.exe --version` and `npm.cmd --version` reported 24.21.0 and 11.19.0.
- **Wrapper generation and execution.** Used local Maven 3.9.16 to run `-B -ntp org.apache.maven.plugins:maven-wrapper-plugin:3.3.4:wrapper -Dtype=only-script -Dmaven=3.9.16`. The goal succeeded. Downloaded the official ZIP and SHA-512, verified the ZIP against that checksum, and pinned its SHA-256 in wrapper properties. `.\mvnw.cmd -v` exited 0 both with the usual cache and with an empty wrapper cache under `backend/target/wrapper-fresh-cache`. It reported Maven 3.9.16 on Java 21.0.12.1.
- **Backend dependencies.** `.\mvnw.cmd -B -ntp dependency:resolve` exited 0. Resolved Spring Boot 3.5.16, Spring Framework 6.2.19, Hibernate ORM 6.6.53.Final, and H2 2.3.232.
- **Backend tests.** `.\mvnw.cmd -B -ntp test` exited 0 with five tests, zero failures, zero errors, and zero skipped. The tests use real HTTP servers and isolated H2 contexts. They verified health with a generated request ID and no details, demo-only catalog, health-only Actuator exposure, no H2 console, and no lab schema in the default profile. Mockito emitted a future-JDK agent warning under Java 21. It did not fail the build.
- **Database evidence.** After the demo seed committed, integration tests queried H2 and found accounts `1 / A / 1000000` and `2 / B / 1000000` VND, 100 departments with 10 employees each, and 1,000 employees total with deterministic ID ranges. The database rejected a negative balance and an invalid department foreign key. H2 metadata confirmed the employee department index.
- **Frontend installation and build.** `npm.cmd install --package-lock-only --strict-peer-deps` and `npm.cmd ci --strict-peer-deps` succeeded. The clean install added 45 packages and npm reported zero vulnerabilities. `npm.cmd run typecheck` and `npm.cmd run build` each exited 0. The approved direct dependency versions were used throughout.
- **Live services.** Spring Boot started with the explicit `demo` profile at `http://127.0.0.1:8080`, and Vite 8.4.0 started at `http://127.0.0.1:5173/`. `netstat -ano -p tcp` confirmed both listeners used only `127.0.0.1`. `curl.exe -fsSi --noproxy '*'` returned HTTP 200 and `{"status":"UP"}`, with an `X-Request-Id`, from both `/actuator/health` URLs. Through Vite, `/api/v1/labs` returned seven entries, with only the overview available. Direct requests to Actuator discovery, env, beans, configprops, metrics, and the H2 console returned 404.
- **Browser smoke.** At `http://127.0.0.1:5173/`, the page showed **Không kết nối được** while the backend was stopped. After starting the demo backend, clicking **Kiểm tra lại** updated the same page to **UP** and **HTTP 200**. Six pending labs displayed **Coming soon**. The smoke test servers were stopped afterward.

### Start both applications on Windows

From the repository root, use two PowerShell terminals. The backend JDK setting applies to its terminal only.

Backend:

```powershell
Set-Location 'D:/WorkSpace/SpringLab/backend'
$env:JAVA_HOME = 'C:/Program Files/Java/jdk-21.0.12.1'
$env:Path = "$env:JAVA_HOME/bin;$env:Path"
& "$env:JAVA_HOME/bin/java.exe" -version
.\mvnw.cmd -B -ntp spring-boot:run '-Dspring-boot.run.profiles=demo'
```

Frontend:

```powershell
Set-Location 'D:/WorkSpace/SpringLab/frontend'
npm.cmd ci --strict-peer-deps
npm.cmd run dev
```

Open [SpringLab](http://127.0.0.1:5173/). Initial setup downloads dependencies. The local demo uses in-memory data and the two listeners above.

## Phase 2 delivery · 2026-12-01

**Transaction Disaster backend verified against AC04–AC07.** The demo profile serves `GET /api/v1/labs/transaction/accounts`, `POST /api/v1/labs/transaction/reset`, and `POST /api/v1/labs/transaction/run`. The overview still marks Transaction Disaster **Coming soon** until its UI is integrated under D02.

### Observed H2 outcomes

Each matrix case started with A and B at 1,000,000 VND after HTTP reset. Real HTTP responses and separate JDBC reads agreed:

- **AC04 · Independent, fault enabled.** `PARTIAL_COMMIT`. A 500,000, B 1,000,000, total 1,500,000 VND. Events were `DEBIT_FLUSHED → DEBIT_COMMITTED → INJECTED_FAILURE`.
- **AC05 · Atomic, fault enabled.** `ROLLED_BACK`. A and B 1,000,000 each, total 2,000,000 VND. Events were `DEBIT_FLUSHED → INJECTED_FAILURE → ROLLBACK_COMPLETED`.
- **AC06 · Both strategies, fault disabled.** `COMMITTED`. A 500,000, B 1,500,000, total 2,000,000 VND in each case. The independent result recorded separate debit and credit commits. The atomic result recorded both flushes and one commit completion.
- **AC07 · Funds and contention.** At A 0 and B 2,000,000, either mode returned HTTP 409 and left both balances unchanged. While a real debit was held after Hibernate flush, a separate JDBC read still saw the original committed balances. Competing reset, run and snapshot requests returned HTTP 409. After release, the held run produced the expected partial commit and reset restored both baselines.

### Commands and results

Ran from `backend/` with `JAVA_HOME=C:/Program Files/Java/jdk-21.0.12.1` and the Java 21 bin directory first on the path.

- `.\mvnw.cmd -B -ntp '-Dtest=TransactionLabIntegrationTest' test` exited **0**. **18 tests**, zero failures, zero errors, zero skipped.
- `.\mvnw.cmd -B -ntp test` exited **0**. **23 tests**, zero failures, zero errors, zero skipped, including the five Phase 1 infrastructure checks. The Phase 1 demo-only transaction-route expectation moved from unavailable to covered by the new tests. The default profile explicitly verifies all three transaction endpoints are absent.
- The tests exercised loopback HTTP and isolated in-memory H2 with direct committed-state assertions. They also covered repeated reset, invalid body types, missing input, correct media type and method errors, request ID correlation, and a generic response for an unexpected failure. The Mockito Java agent warning remains informational on Java 21.

### Scope and open checks

The controller selects one server-owned `LOCAL_DEMO` scope. Account access and lock selection both use it. Browser integration, actual server-managed sessions, and hosting behavior remain open. The [seminar deployment proposal](docs/06-seminar-deployment.md) records the native Vibe Host option and its verification prerequisites. The Phase 2 work uses the existing local profile and dependencies.

## Phase 3 delivery · 2026-12-01

**JPA Performance Race backend verified against AC08–AC09.** The demo profile serves `GET /api/v1/labs/jpa/dataset` and `POST /api/v1/labs/jpa/compare`. H2 reported 100 departments, 10 employees per department, and 1,000 employees total. The shared dataset remains read-only during experiments.

### Observed results

The final focused suite measured these local invocations. Complete canonical DTOs matched for all three sizes.

- **10 departments, 100 employees.** Naive 11 SELECTs in 335.595 ms. LEFT JOIN FETCH 1 SELECT in 29.233 ms.
- **50 departments, 500 employees.** Naive 51 SELECTs in 26.285 ms. LEFT JOIN FETCH 1 SELECT in 8.246 ms.
- **100 departments, 1,000 employees.** Naive 101 SELECTs in 30.937 ms. LEFT JOIN FETCH 1 SELECT in 6.533 ms.

The full suite reproduced the counts and content equality. Elapsed times measure the local proxied service calls, including transaction and DTO mapping. Timings vary with warm-up and other runtime conditions. SELECT counts come from Hibernate StatementInspector and do not represent physical database network round trips.

### Commands and evidence

Ran from `backend/` with `JAVA_HOME=C:/Program Files/Java/jdk-21.0.12.1`.

- `.\mvnw.cmd -B -ntp '-Dtest=JpaRaceIntegrationTest,SqlCaptureTest' test` exited **0**. **21 tests**, including 19 integration cases and two sample-bound cases. Zero failures, errors, or skips.
- `.\mvnw.cmd -B -ntp test` exited **0**. **44 tests**, including all 18 Transaction Disaster tests and all five infrastructure checks. Zero failures, errors, or skips. AC04–AC07 remain verified.
- The integration suite verified distinct active read-only persistence contexts, repeated runs, overlapping HTTP comparisons, cleanup after a failure on the same thread, invalid sizes and invalid JSON scalar types, and full field-by-field equality. Changing one employee name in a test while retaining row counts produced `sameResult=false`. Bounds tests exercised counts beyond 120 and SQL text beyond 2,000 characters while preserving the original statement.

### Scope and open checks

JPA remains **Coming soon** until the frontend route is integrated. REST Journey, browser verification for the JPA lab, and deployment remain pending. The [seminar deployment proposal](docs/06-seminar-deployment.md#anonymous-access-and-visitor-data) and D09 record direct anonymous access and temporary hosted sandbox sessions as a future rollout prerequisite. The transaction `LOCAL_DEMO` implementation continues to serve the local demo.

## Phase 4 delivery · 2026-12-01

**Request Journey backend verified against AC01–AC03.** With the `demo` profile, `POST /api/v1/labs/rest/orders` accepts the documented DTO in memory. There is no order persistence. The catalog keeps Request Journey **Coming soon** until Phase 5 integrates its page.

### Commands and verification

Ran from `backend/` with `JAVA_HOME=C:/Program Files/Java/jdk-21.0.12.1`.

- `.\mvnw.cmd -B -ntp '-Dtest=RequestJourneyIntegrationTest,RequestJourneyProfileTest' test` exited **0**. **38 tests**, zero failures, errors, or skipped.
- `.\mvnw.cmd -B -ntp test` exited **0**. **82 tests**, zero failures, errors, or skipped. All 44 previously passing backend tests still passed, including AC04–AC09.
- Real MVC tests verified DTO boundaries and required fields, unreadable bodies and scalar rejection, response UUID correlation, concurrent and sequential isolation, and demo profile gating. A deliberate service failure returned generic HTTP 500 with only the three stages observed before the service body. A subsequent valid request returned its own complete trace.
- Requests rejected before a Request Journey handler was selected returned problem bodies without a Request Journey trace. An unknown path returned HTTP 404, GET on the order path returned HTTP 405 with `Allow: POST`, and `text/plain` on the order path returned HTTP 415 with `Accept: application/json`.

### Phase 5 integration examples

The three bodies below came from focused test HTTP responses. Each response's `X-Request-Id` matched its body `requestId`. Use the bodies as contract examples during integration. The UI should render its own live response values.

**Accepted · HTTP 200 · application/json**

Request

```json
{"productId":1,"quantity":2,"customerName":"Demo"}
```

Response

```json
{"requestId":"faa9172e-a085-4f7f-9293-da30b52c3c31","accepted":true,"productId":1,"quantity":2,"customerName":"Demo","trace":[{"stage":"FILTER_ENTER","elapsedMs":6.0E-4},{"stage":"HANDLER_SELECTED","elapsedMs":0.4987},{"stage":"CONTROLLER_ENTER","elapsedMs":1.4121},{"stage":"SERVICE_ENTER","elapsedMs":2.2435}]}
```

**Negative quantity · HTTP 400 · application/problem+json**

Request

```json
{"productId":1,"quantity":-5,"customerName":"Demo"}
```

Response

```json
{"type":"about:blank","title":"Validation failed","status":400,"detail":"D\u1EEF li\u1EC7u kh\u00F4ng h\u1EE3p l\u1EC7","instance":"/api/v1/labs/rest/orders","errors":{"quantity":["Ph\u1EA3i t\u1EEB 1 \u0111\u1EBFn 100"]},"requestId":"7f86d013-cb61-4991-9e0c-c9d36159f721","trace":[{"stage":"FILTER_ENTER","elapsedMs":7.0E-4},{"stage":"HANDLER_SELECTED","elapsedMs":0.1804},{"stage":"VALIDATION_REJECTED","elapsedMs":1.0348}]}
```

**Malformed body · HTTP 400 · application/problem+json**

Request

```text
{"productId":1,"quantity":
```

Response

```json
{"type":"about:blank","title":"Invalid request body","status":400,"detail":"N\u1ED9i dung JSON kh\u00F4ng h\u1EE3p l\u1EC7","instance":"/api/v1/labs/rest/orders","requestId":"4d75f67b-0f44-4aad-a17d-c28c7023d9b5","trace":[{"stage":"FILTER_ENTER","elapsedMs":0.9648},{"stage":"HANDLER_SELECTED","elapsedMs":9.632},{"stage":"BODY_PARSE_REJECTED","elapsedMs":75.8333}]}
```

All events in the trace are directly observed. `elapsedMs` is cumulative since this request's trace filter started. MVC selects the handler before argument processing, so rejected bodies can have `HANDLER_SELECTED` even though neither the controller body nor the service ran. UI annotations about Tomcat, dispatch, or response serialization are explanations and should have no observed timing or success indicator.

Use live JPA results during Phase 5. The Phase 3 evidence above is retained. Measured latency varies with runtime conditions, and SELECT counts are observations at Hibernate's ORM boundary. Browser integration and deployment remain pending.

## Phase 5 delivery · 2026-12-01

**Frontend integration verified for AC00 and AC10.** Overview and the three P0 labs use relative URLs through the Vite development proxy. The demo catalog reports M00, M02, M03, and M04 available. Bean Explorer, Security Arena, and AI Backend Doctor remain disabled and labeled **Coming soon**.

### Commands and results

- From `backend/` with Java 21.0.12.1, `.\mvnw.cmd -B -ntp test` exited **0**. All **82 tests** passed, with zero failures, errors, or skipped. The existing catalog assertion now checks P0 availability and still checks that P1/P2 entries are unavailable.
- From `frontend/`, `npm.cmd run typecheck` and `npm.cmd run build` each exited **0**. The production build generated the static bundle in `frontend/dist/`.
- Started the real backend using `.\mvnw.cmd -B -ntp spring-boot:run '-Dspring-boot.run.profiles=demo'` and the frontend using `npm.cmd run dev`. Their listeners were `127.0.0.1:8080` and `127.0.0.1:5173`.

### Browser evidence

- **Overview and availability.** With Spring Boot stopped, the dashboard showed **Không kết nối được**, reported a catalog error and offered retry. A direct Request Journey submission surfaced the proxy's non-JSON error and showed no trace. After starting Spring Boot, **Kiểm tra lại** recovered real **Backend UP** and all three P0 experiment links. The three future labs remained **Coming soon**.
- **Request Journey.** Valid input returned HTTP 200 with filter, handler, controller, and service events in order. Negative quantity returned HTTP 400 with a `quantity` error. Blank name returned HTTP 400 with a `customerName` error. Both validation failures stopped at `VALIDATION_REJECTED`. Malformed JSON returned HTTP 400 and stopped at `BODY_PARSE_REJECTED`. Raw HTTP bodies and request IDs appeared in the UI.
- **Transaction Disaster.** Independent fault produced `PARTIAL_COMMIT` and total 1,500,000 VND. Atomic fault produced `ROLLED_BACK` and total 2,000,000 VND. A successful atomic transfer produced `COMMITTED`, A 500,000 and B 1,500,000 VND. Exhausting A returned HTTP 409 with an insufficient funds message and removed the prior verified balances from the panel. Reset restored A and B to 1,000,000 VND each.
- **JPA Performance Race.** The browser showed 100 departments, 10 employees per department, and 1,000 employees. At sizes 10, 50, and 100 it displayed 11, 51, and 101 naive SELECTs respectively, and one optimized SELECT each time. All canonical DTO comparisons matched. The browser showed the pending measurement state, and the optimized SQL panel expanded to show the actual LEFT JOIN statement. Phase 3 measurements remain above.
- **Routing and responsiveness.** Opened Overview and each lab directly at 390 × 844, 768 × 1024, 1280 × 720, and 1440 × 900. Refreshed each lab directly at 1280 × 720 and verified the route returned. The page had no horizontal overflow at any tested size. At 390 × 844 the expanded SQL panel had 1,355 px of content in its 306 px scroll area and the page stayed at 375 px excluding the scrollbar. Opened the mobile menu with the keyboard and verified it closed after navigation.
- **Source and screenshots.** Verified all six checked-in snippets are exact substrings of the corresponding Java methods. Opened source tabs in each lab through the browser. Captured the 1440 × 900 dashboard and the 390 × 844 JPA result in the browser. The browser provided inline captures.

Phase 5 finished at the local integration boundary. Full delivery rehearsal, public hosting and hosted session isolation remain outside this phase.

## Phase 6 verification · 2026-12-01

**13 of 14 P0 criteria verified. Phase 6 remains open.** AC12 restart and cached startup passed. A rehearsal with the machine disconnected from the network remains unverified. The available WSL environment listed only Docker Desktop and its daemon was unavailable. The host network stayed connected during verification. The two-terminal workflow is documented and the optional launcher scripts are deferred.

### P0 acceptance matrix

- **AC00 · Pass.** The same browser showed the backend unavailable when stopped and returned to **Backend UP** with the actual catalog after retry.
- **AC01 · Pass.** Valid REST returned HTTP 200 with filter, handler, controller and service events in order.
- **AC02 · Pass.** Negative quantity and blank name returned HTTP 400 and field errors. The trace ended at validation rejection.
- **AC03 · Pass.** Malformed JSON returned HTTP 400, an observed parse rejection and no stack trace or parser details.
- **AC04 · Pass.** Reset seeded 1,000,000 VND each. Independent failure produced A 500,000 and B 1,000,000 VND with `PARTIAL_COMMIT`.
- **AC05 · Pass.** Atomic failure produced `ROLLED_BACK` with fresh A and B balances of 1,000,000 VND each.
- **AC06 · Pass.** The suite verified both successful modes at A 500,000 and B 1,500,000 VND. The live browser ran a successful atomic transfer and a fresh GET confirmed the committed amounts.
- **AC07 · Pass.** The transaction suite verified HTTP 409 with unchanged balances for insufficient funds, and rejection of competing reset, run and snapshot requests during a held debit.
- **AC08 · Pass.** The browser and suite returned equal DTOs and 11, 51 and 101 naive SELECTs versus one optimized SELECT for 10, 50 and 100 departments.
- **AC09 · Pass.** Repeated, overlapping and failed-capture integration cases passed. After backend restart, the browser reproduced the same counts.
- **AC10 · Pass.** The browser displayed real status, trace, DB balances and captured SQL. Re-running JPA while the backend was stopped replaced the previous chart with an error.
- **AC11 · Pass.** Clean test/package, lockfile installation, frontend type-check and build passed. All three experiments ran in a real browser against the packaged backend.
- **AC12 · Open.** Restart restored the seed, documented startup commands worked, and the browser recovered after retry. The cached-dependency rehearsal passed. The network-disconnected rehearsal is still open.
- **AC15 · Pass.** Both application listeners were on 127.0.0.1. Actuator health gave only status. Actuator discovery, sensitive endpoints and the H2 console returned HTTP 404. A default-profile JAR exposed health and none of the lab endpoints.

### Build commands and output

- Backend used `JAVA_HOME=C:/Program Files/Java/jdk-21.0.12.1` and that JDK first on PATH. `java.exe -version`, `javac.exe -version`, and `.\mvnw.cmd -v` succeeded and reported Java 21.0.12.1 and Maven 3.9.16.
- `.\mvnw.cmd -o -B -ntp clean verify` exited **0**. All **82 tests** passed with zero failures, errors or skips. The Spring Boot repackager produced `backend/target/springlab-0.1.0.jar` (58,297,594 bytes), with `JarLauncher` and `SpringLabApplication` in its manifest. The packaged demo started with Java 21 using `java.exe -jar target/springlab-0.1.0.jar --spring.profiles.active=demo`.
- With Node 24.21.0 and npm 11.19.0, `npm.cmd ci --strict-peer-deps`, `npm.cmd run typecheck` and `npm.cmd run build` each exited **0**. Vite produced `frontend/dist/index.html`, `frontend/dist/assets/index--jAqu_9X.css` and `frontend/dist/assets/index-udVOGNpJ.js`. The build verifies the static bundle. Production API routing remains unverified.
- `.\mvnw.cmd -o -B -ntp dependency:list -DincludeScope=runtime -DoutputFile=target/phase6-runtime-deps.txt` exited **0**. `npm.cmd audit --json` exited **0** with zero reported vulnerabilities.
- After shutdown, restarted the backend with `.\mvnw.cmd -o -B -ntp spring-boot:run '-Dspring-boot.run.profiles=demo'`. Vite was already running from installed packages with `npm_config_offline=true` using `npm.cmd run dev`. These foreground commands reached readiness. Their Windows sessions returned 1 after the intentional Ctrl+C shutdown and batch confirmation.

### Restart, browser and exposure evidence

- The packaged backend ran as PID 15112. Before shutdown, a direct GET confirmed A 500,000 VND and B 1,500,000 VND after commit. The restarted backend ran as PID 24124. Before any reset, the browser read both accounts at 1,000,000 VND and total 2,000,000 VND. The seeded JPA dataset was 100 departments and 1,000 employees with 10 employees per department. All three core experiments ran after the cached restart.
- Opened the dashboard and every lab at 390 × 844, 768 × 1024, 1280 × 720 and 1440 × 900. Verified headings and actual controls, direct navigation, refresh on the three labs, mobile keyboard menu, and no page-wide horizontal overflow. The browser produced inline captures of the 1440 × 900 overview and 390 × 844 REST result. Standalone screenshot files were unavailable. Inspected the bundle for external font/CDN references and observed only local document asset URLs during rehearsal.
- `netstat -ano -p tcp` showed 127.0.0.1:8080 and 127.0.0.1:5173. Direct and proxied health both returned HTTP 200 with `{"status":"UP"}`. Discovery, env, beans, configprops, metrics, mappings, info, loggers and H2 console returned 404. The temporary packaged JAR on loopback port 8081 used the default profile and returned 404 for the catalog and all six current lab endpoints.
- A targeted search of tracked files found no common token signatures, private key files or email addresses. The assignment matches were Maven Wrapper environment-variable plumbing. This was a repository content check for common indicators.

### Security and deployment blockers

- The OSV batch query covered 72 packaged Maven runtime coordinates and returned 21 package/advisory matches. OSV metadata labeled 7 critical, 6 high and 8 moderate. Matches involved Tomcat 10.1.55, Spring Web MVC 6.2.19, Jackson core/databind 2.21.4 and Log4j API 2.24.3. These are dependency-version matches. Applicability to SpringLab configuration remains a public-release review item. The local raw reports are `backend/target/phase6-osv-matches.json` and `backend/target/phase6-osv-details.json`. [OSV query API](https://google.github.io/osv.dev/post-v1-querybatch/) · [Apache Tomcat security advisories](https://tomcat.apache.org/security-10.html)
- Spring Boot 3.5.16 was the final OSS release of 3.5.x. Public deployment requires an approved supported baseline and review of the relevant advisories. The pinned Phase 6 stack continues to be used for the loopback demo. [Spring Boot support announcement](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/)
- Public hosting still requires approval, hosted session isolation, Vibe Host capability and resource confirmation, and validation of production ingress, API routing and public safeguards. [Seminar deployment proposal](docs/06-seminar-deployment.md)

## Phase 6.1 · Syntax highlighting · 2026-12-01

The shared CodeBlock now renders Java excerpts, JSON success and problem responses, and captured Hibernate SQL with One Dark Pro. Source panels have filename and method labels, line numbers, keyboard-scrollable content and copy feedback. The editable raw JSON input still sends the text as entered. All six checked-in excerpts and the backend are unchanged.

- **Dependency review.** Pinned Shiki core, JavaScript engine, grammars and themes at 4.6.0. The registry and upstream release identified it as stable. The packages are MIT-licensed, require Node 20 or later, and ran with the project's Node 24.21.0. A pre-install OSV query found no matches for the five checked Shiki npm coordinates, including the upstream package. The post-install npm audit found zero reported vulnerabilities. [Shiki 4.6.0 release](https://github.com/shikijs/shiki/releases/tag/v4.6.0) · [Fine-grained bundle guide](https://shiki.style/guide/bundles)
- **Bundle.** Measured JavaScript files with `node:zlib` default gzip for both builds. The initial chunk changed from 284,904 B to 288,546 B raw and from 89,156 B to 90,477 B gzipped. All emitted JavaScript totaled 543,314 B raw and 162,680 B gzipped. The increase across the complete bundle was 73,524 B gzipped. The highlighter is lazy, with the JavaScript engine and One Dark Pro in a shared chunk and separate Java, JSON and SQL grammar chunks. No WASM or additional languages were emitted.
- **Browser.** Served the built frontend through local Vite preview with the real demo JAR. Java showed eight distinct token colors and line numbers. Verified source tab switching in all three labs. Live SQL highlighted and scrolled inside its 306 px panel on a 390 × 844 viewport. The page width stayed at 375 px excluding the scrollbar. Valid and malformed orders updated the JSON panel with highlighted 200 and 400 responses. Malformed input remained exactly as entered. HTML-like text and an inert script-like string stayed literal, with no HTML elements inserted in the code panel. The browser asset inventory showed all highlighting chunks on loopback.
- **Copy and fallback.** The browser announced copy success. Windows clipboard readback matched the original Java excerpt after platform CRLF normalization, with no line numbers or presentation markup. With the generated Java grammar temporarily unavailable, the panel retained all 421 characters and showed plain text. Restoring the chunk restored colors and retained the same source. Before-and-after desktop and mobile SQL captures are inline in the browser evidence. Standalone screenshot files were unavailable.
- **Commands.** `npm.cmd install --package-lock-only --save-exact --strict-peer-deps` with the four pinned Shiki packages, `npm.cmd ci --strict-peer-deps`, `npm.cmd audit --json`, `npm.cmd run typecheck`, and `npm.cmd run build` each exited **0**. `.\mvnw.cmd -o -B -ntp test` exited **0** with **82 tests**, zero failures, errors or skips. The temporary preview and demo processes were stopped after verification.

Phase 6 remains open for the network-disconnected part of AC12. The Phase 6 Maven advisory findings and public deployment blockers above remain on record.


## Phase 7.1 · Security assessment · 2026-12-01

- [x] Confirmed clean approved base `0863f2f`, preserved its local fallback and isolated changes on `codex/phase-7-1-security-audit`.
- [x] Recorded resolved Maven trees, packaged runtime inventory, test scope, npm lockfile inventory and two CycloneDX SBOMs. Audited with OSV, npm and vendor records. OSV returned 21 Maven advisories before remediation and two Spring MVC matches afterward. npm reported zero.
- [x] Upgraded the Tomcat, Jackson and Log4j dependency families and added demo JSON parser limits. Spring Boot 3.5.16 still needs a supported upgrade path for public use.
- [x] `mvnw.cmd -B clean verify` exited 0 with 86 tests, including all 82 existing cases. The four focused parser cases passed with exit 0. `npm.cmd ci`, `npm.cmd audit --json`, `npm.cmd run typecheck` and `npm.cmd run build` exited 0.
- [x] Loopback browser smoke verified live health, REST rejection and safe highlighting, transaction partial commit and rollback, and JPA SELECT evidence with matching DTOs.
- [ ] Keep AC12 open for physical network disconnection. Public deployment remains deferred pending the supported backend baseline, patched JDK/build toolchain, verified ingress and anonymous session isolation.

[Read the security assessment and reproduction commands](docs/07-security-audit.md).

## Phase 7.1.1 · Supported backend migration · 2026-12-01

- [x] Branched from the accepted audit commit `c6c9c63`. Main remains at `0863f2f`.
- [x] Migrated to Spring Boot 4.1.3 with native Jackson 3.1.9, Tomcat 11.0.29, Hibernate 7.4.15.Final and H2 2.4.240.
- [x] `mvnw.cmd -B -ntp clean verify` exited 0. All 86 tests passed. Live packaged startup, default gating, ready health, restart and deterministic seed checks passed.
- [x] `npm.cmd ci`, `npm.cmd audit --json`, `npm.cmd run typecheck` and `npm.cmd run build` exited 0. Production browser smoke passed all three labs and Java, JSON and SQL highlighting. All six excerpts match the sources.
- [x] OSV scanned 122 Maven coordinates including all 78 nested JARs and reported zero matches. npm reported zero. Vendor-only risks and local Java/Node patch gaps remain documented.
- [ ] Keep AC12 open for the network-disconnected rehearsal. Public deployment awaits verified platform controls and anonymous sandbox isolation.

[Read the migration report and exact verification commands](docs/08-spring-boot-migration.md).

## Phase 7.2 · Anonymous seminar sessions · 2026-12-01

- [x] Added an explicitly configured seminar profile and session isolation. Preserved existing demo, default gating, transaction semantics and the shared JPA dataset.
- [x] `mvnw.cmd -B -ntp clean verify` exited 0 with 95 tests, including all 86 existing cases. The focused `SeminarIntegrationTest` run exited 0 with nine cases. It verified real HTTP isolation, expiry, cleanup, capacity and security controls.
- [x] `npm.cmd ci --strict-peer-deps`, `npm.cmd audit --json`, `npm.cmd run typecheck`, and `npm.cmd run build` exited 0. Browser smoke covered all three labs, highlighting, 390 px layout and reconnect after restart without replay.
- [x] Packaged loopback rehearsal used two isolated cookie jars and measured a six-visitor burst. All 156 burst requests succeeded. Peak sampled JVM working set was 375.14 MiB. Hosted capacity remains unverified.
- [ ] Keep AC12 open until a physically disconnected rehearsal. Public deployment still requires an approved platform rehearsal and verified ingress and runtime controls.

[Read the Phase 7.2 operating and verification notes](docs/09-anonymous-sandbox.md).

## Phase 7.3 · Production candidate · 2026-12-01

- [x] Prepare and commit one-JAR, same-origin candidate on `codex/phase-7-3-production-readiness` from `7ac4725`. Exact candidate `cc078e2459a6df8ba128a23351b15b36011dd184`. Existing branch tips preserved.
- [x] Verify clean frontend and backend builds, Maven Wrapper Linux download/checksum and permissions, runtime dependencies, packaged browser smoke, and actual local TLS.
- [ ] Verify authenticated Vibe Host settings and GitHub App auto-deploy scopes. Project provisioning, private ingress rehearsal and hosted TLS require later authorization.
- [ ] Complete the physically network-disconnected rehearsal for AC12.

### Build and test commands

- Windows, `frontend/`: `npm.cmd ci --strict-peer-deps`, `npm.cmd audit --json`, `npm.cmd run typecheck`, and `npm.cmd run build`. Each exited 0. Clean install added 88 packages. Audit reported zero vulnerabilities. The lockfile stayed unchanged.
- Windows, `backend/`: `.\mvnw.cmd -version`, `.\mvnw.cmd -B -ntp -Pbundle-ui clean verify`, and `.\mvnw.cmd -B -ntp -Pbundle-ui dependency:tree '-DoutputType=json' '-DoutputFile=target/phase73-dependencies.json'`. Each exited 0. The clean verification ran 95 tests with zero failures, errors or skips.
- Linux: extracted a Git archive of the candidate backend into a disposable official Temurin Linux image, with the built frontend assets copied into the sibling directory. `git ls-tree HEAD backend/mvnw` showed mode `100755`. Shell checks verified executable archive permissions and no CR in the script or wrapper properties. With `unzip` and `sha256sum` present, `MVNW_VERBOSE=true ./mvnw -version` downloaded and verified Maven 3.9.16 and `./mvnw -B -ntp -Pbundle-ui clean verify` passed all 95 tests with zero failures, errors or skips. Overall exit 0. The early run without `unzip` failed the ZIP checksum because the wrapper selected a tarball. Another early run caught CRLF conversion of wrapper properties during a Windows Git export. The final archive passed after explicitly enforcing LF.
- Patched toolchains used Temurin 21.0.13.1+2, Node 24.23.0 (npm 11.21.3), Maven Wrapper 3.3.4 and Maven 3.9.16. Vendor ZIP checksums matched. An OSV exact-version inventory of the 78 JAR runtime coordinates and comparison of seven packaged frontend files with `frontend/dist` succeeded, with zero matches. Runtime inventory and checksums are recorded in [audit evidence](docs/10-runtime-audit.json).

### Packaged application and browser evidence

- Local browser command from the repository root, using the patched Java executable: `java -XX:ActiveProcessorCount=1 -Xms128m -Xmx384m -jar backend/target/springlab-0.1.0.jar --spring.profiles.active=seminar,bundled --server.address=127.0.0.1 --server.port=8183 --springlab.seminar.local-http=true --springlab.seminar.origin=http://127.0.0.1:8183`. The app served `http://127.0.0.1:8183/` and health returned 200 UP. Browser startup, catalog, REST deep-link refresh and admission worked. Valid and malformed REST returned 200 and 400 with observed trace stages. Independent partial commit yielded 500,000/1,000,000 VND. Atomic rollback restored the seeded baseline. The successful atomic transfer yielded 500,000/1,500,000 VND and reset yielded 1,000,000/1,000,000 VND. At 100 departments the browser showed 101 vs 1 SELECT and matching DTOs. Mobile layout and SQL/Java/JSON highlighting rendered from six same-origin assets. After restart the next experiment prompted explicit reconnect, and both account balances were seeded again.
- Actual local HTTPS at `https://localhost:8443` used the same packaged JAR, `seminar,bundled`, explicit HTTPS origin, loopback bind and a temporary JDK-generated localhost certificate trusted by the test client. A bounded Python HTTP check exited 0. It verified four exact SPA routes, six static assets, health 200 UP, non-HTML API errors, hidden Actuator siblings and H2 console, secure host-only cookie flags, exact Origin, CSRF and admission-code enforcement, oversized body rejection, two isolated visitor balances, all three experiments, and fresh state after explicit reconnect. Sampled cookie IDs, CSRF tokens and test secrets were absent from the captured app log. Missing origin and missing seminar profile each caused startup to exit 1 as expected. Default and demo startup and route gating passed.
- Eight local JPA requests from two HTTPS workers returned zero errors, with 10.375 s total and maximum returned response time 2.125 s. The browser JVM peaked near 284 MiB working set. These checks establish local operation only. Begin a private pilot with one JVM, approximately 1 vCPU and 1 GiB if confirmed, and at most two simultaneous expensive experiments. Establish hosted limits with staged measurements.

See the [deployment runbook](docs/10-vibe-host-deployment.md) for exact startup, account checks, pilot limits, release approval and rollback. The packaged candidate stays local. Hosted logistics and the offline gate remain open.

## Phase 8.1.1 · Vibe Host compatibility hotfix · 2026-12-01

- [x] Preserved `main`, `release`, and all approved fallback branch tips. Worked on `codex/phase-8-1-1-hosting-hotfix`, based on `555ad522`.
- [x] Reproduced the Maven Wrapper checksum error in a fresh Linux container without `unzip`. The wrapper fetched the official tarball and rejected its digest against the ZIP pin. Both freshly downloaded archives passed independently published Apache SHA-512 checks. Installing `unzip` made the unmodified wrapper verify the ZIP and run Maven 3.9.16. Provider's actual downloaded bytes, mirror and proxy settings remain unverified.
- [x] Added the root Dockerfile and a build-context allowlist. No application or dependency source changed. Build steps used digest-pinned Node 24.23.0 with npm 11.21.3, Temurin 21.0.13.1+2, and Maven Wrapper 3.3.4.
- [ ] Obtain provider confirmation of custom Dockerfile support at root, JDK and Node patch support for any fallback, one-service deployment, internal port, probe, masked runtime secrets, build limits, resource quotas, access-controlled TLS and deployment automation. No automatic push or deploy.
- [ ] Complete the physically network-disconnected rehearsal for AC12.

### Local verification

- Clean Git tar context on Docker Desktop Linux/amd64, executed with `docker build --platform linux/amd64 --no-cache --progress=plain -t springlab:phase-8-1-1 -`. Exit 0. `npm ci --strict-peer-deps`, `npm run typecheck`, `npm run build`, `./mvnw --version`, and `./mvnw -B -ntp -Pbundle-ui clean verify` completed. **95 backend tests passed** with zero failures, errors or skips.
- Image ID `sha256:fdb122224021c35b29600a36c2391a26ffed87d4b3750493bcd729144af8adce`. Docker inspect reported 533,438,148 bytes, and the image export was 157,208,576 bytes. Docker exec confirmed UID 10001, Temurin 21.0.13.1 and absence of Node, Maven, javac and the build directory. The executable artifact SHA-256 was `a034002583225072fb9c03522f01f0db4483879257f600a94f034221f5a973f1`. Its 78 runtime JARs matched the approved inventory. All seven packaged frontend files had byte-identical digests to Phase 7.3.
- An HTTPS client with a trusted temporary test certificate ran against `https://localhost:8443`, forwarded only from loopback to container port 8080. Exit 0. Real health returned HTTP 200 UP. Catalog, four browser routes, six static assets, and non-HTML errors matched the contract. Request Journey returned 200 and malformed JSON 400 with actual traces. Transaction Disaster showed partial commit, rollback, successful commit, reset and independent balances. JPA returned 11/51/101 versus 1 SELECT and matching canonical DTOs. The client verified secure host-only cookies, origin and CSRF enforcement, body limit, health-only exposure and absence of sampled secrets in logs. A real `docker restart` invalidated stale sessions and explicit reconnect reseeded the visitor. A separate start without the configured origin exited 1. The post-exercise memory sample was 292.6 MiB with a 1 GiB cap and one CPU allocation. No fresh visual browser smoke was recorded for the image.
- `npm audit --json` in the pinned Node build image exited 0 with no findings. A current OSV batch for the 78 identical Maven runtime coordinates returned no matches. Trivy 0.76.2 scanned the exported image offline with current OS and Java databases. Exit 0. It reported zero JAR findings and 57 medium plus 15 low Ubuntu 24.04 package findings, with zero high or critical findings and no listed fixed versions in that database. Review upstream image updates and repeat both audits before a hosted rollout. The existing vendor advisory review in the runbook still applies.

[Deployment runbook and owner gates](docs/10-vibe-host-deployment.md)

## Phase 8.2 · Self-hosted seminar preparation · 2026-12-01

- [x] Branch `codex/phase-8-2-cloudflare-tunnel` starts at `4d70572f153639220719e63aefafc43780e9dfe7`. `git ls-remote --heads origin` showed remote `release` at `d76a28710fff40c5a3f2af328a996e0e3ce2c7c1`, while the local release stayed at `555ad522`. Fetched only the observed commit object with `--no-tags --no-write-fetch-head`. Its merge parents were the approved release and hotfix. Both it and the hotfix have the same Git tree `fd78a69a82d760d9836f1f2efcdca3c499d39e3e`, and `git diff --exit-code 4d70572 d76a2871` exited 0 with no output.
- [x] Portable Temurin 21.0.13.1+2, Node 24.23.0, npm 11.21.3, PowerShell 7.6.9, Maven Wrapper 3.3.4 and Maven 3.9.16. Rechecked the Java and Node archive SHA-256 values against the approved archive checksums. Maven ZIP SHA-256 remained `5af3b743dd8b876b5c45da33b676251e5f1687712644abb4ee519ca56e1d89ce`. Windows 11 reported 8 cores, 12 logical processors, about 15.6 GiB RAM visible and 7.3 GiB available when checked. Port 8080 was available before launch.
- [x] `cloudflared.exe` was absent from PATH. The official portable Windows x64 release reported 2026.11.2 and matched its published SHA-256 `555b46c85582461d189cac30d14ad05480d612613801be9f110b8ce08c5b2113`. Only its version and offline Named ingress configuration validation were run. Both documented Cloudflare region names resolved and accepted outbound TCP/7844. No live connector, edge HTTPS, UDP transport or external access was verified.
- [x] In `frontend/`, `npm.cmd ci --strict-peer-deps`, `npm.cmd audit --json`, `npm.cmd run typecheck` and `npm.cmd run build` all exited 0. Audit returned zero vulnerabilities. In `backend/`, `.\mvnw.cmd --version` and `.\mvnw.cmd -B -ntp -Pbundle-ui clean verify` exited 0. **95 tests passed** with zero failures, errors or skips. The executable `backend/target/springlab-0.1.0.jar` was 56,755,858 bytes, SHA-256 `e001077d8ff5c19ac0418a02eb5a0f115d354f46988d715a2a541d177b8e46ce`. Its seven frontend files matched the new `dist/` and the approved baseline hashes.
- [x] `start-seminar.ps1 -Mode Local` reached HTTP 200 `{"status":"UP"}` with the JVM owning the sole `127.0.0.1:8080` listener. The browser opened a REST deep link, admitted a visitor, rendered success and malformed-JSON traces, ran the independent partial commit, measured JPA 101 vs 1 SELECT at 100 departments with equal DTOs, and reloaded the JPA route. Java and JSON panels showed 8 and 4 token colors in the browser, and SQL samples showed 4.
- [x] Local TLS was tested separately with the production cookie mode and a temporary certificate trusted only by the test client. It verified actual secure cookies, origin and CSRF enforcement, two independent balances, all transaction outcomes, JPA 11/51/101 vs 1 with equal DTOs, health-only access, oversized body rejection, safe logs, and explicit reconnect after restart. This was direct loopback HTTPS, with exit 0.
- [x] Verified launcher shutdown on both tested ports, no-op shutdown with no record, rejection of occupied ports and unapproved public Quick mode, rejection of an invalid Named origin, and protection against a stale PID record that referenced a real unrelated process. A short three-second idle run expired two independent visitors and required explicit reconnect. An early failed JVM launch cleaned up its state. The synthetic participation code was absent from the launcher logs. No generated URL, credential, certificate or runtime state was added to Git.
- [ ] Owner-approved Named/Quick live run, external-network verification, and load testing. Vibe Host is paused. No branch push, service installation, Cloudflare account change, or tunnel publication occurred.
- [ ] AC12 physical network disconnection. The offline launcher is prepared. This machine remained connected during the rehearsal.

[Cloudflare Tunnel runbook](docs/11-cloudflare-tunnel-deployment.md)

## Phase 8.2.1 · Optional participation code

- `start-seminar.ps1 -Mode Local` retains code protection. Add `-NoParticipationCode` to skip the launcher prompt and clear the Java child's inherited code. The existing backend and frontend already handle code-free admission under the seminar profile. No application rebuild was required.
- `.\mvnw.cmd -B -ntp test` on Java 21 exited 0 with 95 passed and no failures, errors, or skips. Loopback API checks passed in both admission modes for all three labs, separate balances, expiry and reconnect, exact Origin, CSRF, and body size. A code-free run with an explicit low rate limit returned 200, 200, then 429 with `Retry-After`. A separate local HTTPS fixture verified secure host-only cookies and the admission, Origin, CSRF and isolation checks. The loopback browser entered a lab with one click and completed a REST request without showing a code field.
- The code-free Quick Tunnel warning appeared before authorization. Declining confirmation left no launcher process record and started no tunnel. A shutdown test found that Windows could return a missing executable path immediately after launch. The launcher now records the resolved executable path, and shutdown still checks the running process path and start time. Reruns stopped the test processes successfully.

[Updated deployment instructions](docs/11-cloudflare-tunnel-deployment.md)
