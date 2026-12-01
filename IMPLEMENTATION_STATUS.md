# SpringLab implementation status

2026-12-01 · **Phases 0, 1, and 2 complete. Transaction backend ready for review.**

## Milestones

- [x] Read `AGENTS.md`, `README.md`, and all five specifications under `docs/`.
- [x] Inventory the repository and inspect Windows, Java, Maven, Node/npm, Git, and browser availability.
- [x] Check candidate dependency metadata and record assumptions, risks, and acceptance mapping in [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md) and [DECISIONS.md](DECISIONS.md).
- [x] Scaffold Maven Wrapper and frontend lockfile. Resolve dependencies, start both services, verify health and seed.
- [x] Implement and verify the Transaction Disaster backend (AC04–AC07).
- [ ] Implement and verify JPA Performance Race (AC08–AC09).
- [ ] Implement and verify Request Journey (AC01–AC03).
- [ ] Integrate Dashboard and the three lab UIs (AC00, AC10).
- [ ] Run P0 builds, live browser smoke, restart and exposure checks (AC11, AC12, AC15). Update README with verified commands and rehearse the five-minute demo.

P1 (Bean Explorer, Security Arena, enhanced health) and P2 (AI Backend Doctor) are deferred. The overview health UI and local infrastructure are running foundations. Full P0 acceptance remains open.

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
