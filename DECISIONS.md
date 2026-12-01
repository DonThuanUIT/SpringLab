# SpringLab Phase 0 decisions

2026-12-01 · Proposed implementation choices for review. The requirements in `AGENTS.md` and `docs/` govern P0.

## D01 · Dependencies and version pins

- **Java and Maven.** Compile for Java 21 and run on the installed Oracle JDK 21.0.12.1. Generate Maven Wrapper 3.3.4 (`only-script`) using the verified local Maven 3.9.16 executable. Pin the wrapper to Maven 3.9.16 and the official distribution SHA-256 for repeatable bootstrap. Set `JAVA_HOME` explicitly in the backend shell. [Apache Maven Wrapper](https://maven.apache.org/tools/wrapper/) · [Maven 3.9.16 release notes](https://maven.apache.org/docs/3.9.16/release-notes.html)
- **Spring.** Use `spring-boot-starter-parent` and the Spring Boot Maven plugin at 3.5.16. This is the final open-source 3.5.x release, consistent with the seminar's Spring Boot 3.x requirement. Limit its use to the local educational demo. Declare the Web, Validation, Data JPA, Actuator, and Test starters and runtime H2. The parent manages Spring Framework 6.2, Hibernate ORM 6.6.53.Final, Hibernate Validator 8.0.3.Final, and H2 2.3.232. Use the Boot baseline without individual transitive version overrides. [Spring Boot 3.5.16 release](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/) · [System requirements](https://docs.spring.io/spring-boot/3.5/system-requirements.html) · [Managed versions](https://docs.spring.io/spring-boot/3.5/appendix/dependency-versions/coordinates.html)
- **Frontend runtime and build.** Start with Node 24.21.0 LTS and npm 11.19.0. Pin `react` and `react-dom` 19.3.1, `react-router-dom` 7.18.7, `vite` 8.4.0, `@vitejs/plugin-react` 6.3.0, `typescript` 7.0.2, `tailwindcss` and `@tailwindcss/vite` 4.3.5, `@types/react` 19.3.3, and `@types/react-dom` 19.3.0. React Router supplies browser-history routes and refresh through Vite's SPA fallback. Type-check before bundling. Use Tailwind via its Vite plugin and plain CSS for the query-count bars. [Node release lines](https://nodejs.org/en/about/previous-releases) · [Vite 8.4.0](https://github.com/vitejs/vite/releases/tag/v8.4.0) · [React plugin releases](https://github.com/vitejs/vite-plugin-react/releases) · [Tailwind Vite manifest](https://github.com/tailwindlabs/tailwindcss/blob/v4.3.5/packages/@tailwindcss-vite/package.json)
- **Verified compatibility and remaining gates.** npm registry metadata confirms Node 24 satisfies Vite and its React plugin's `^20.19.0 || >=22.12.0` range. The React plugin accepts Vite 8 and Tailwind's plugin includes Vite 8 in its peer range. React DOM requires `react ^19.3.1`, the Router supports React/React DOM 18 or newer, and the DOM types accept `@types/react ^19.3.0`. The Maven parent returned HTTP 200. The wrapper bootstrap, full Maven dependency resolution, npm native Windows package selection, and clean install and build remain scaffold gates. Record any pin adjustment and commit the generated lockfile with the scaffold.

## D02 · Runtime, seed, and catalog

Use two loopback processes with fixed default ports, Vite strict port mode, and a same-origin proxy for `/api` and `/actuator/health`. Run the demo with `demo` explicitly selected. Use one in-memory H2 database, Hibernate `create-drop` for the demo schema, and a transactional startup seed with fixed IDs. Implement the documented nonnegative balance constraint and employee department index in the entity mapping. Reset updates only the seeded account rows. Use DB-derived dataset counts and counts per department, and verify the seed on restart. Keep the health endpoint available independently of lab profile activation.

Treat the API catalog as the source of lab availability. A P0 route is advertised as available at delivery when the API and UI both work. Show planned modules as disabled Coming soon entries. Use regular history routes for the three P0 labs and omit the optional version badge. Match the specification's Vietnamese UI and use system font fallbacks for offline operation.

## D03 · Transaction evidence and AC07

Use one JVM lock for run, reset, and snapshot, and return 409 with a stable busy problem when any operation cannot take it. Keep before and after reads on fresh read-only transactions. Use the exact injected runtime exception for the intended experiment. A matched state and the observed proxy boundary determine the outcome. Unexpected exceptions return a generic 500 and the UI prompts for a fresh snapshot or reset.

`docs/05` lists lock contention under required AC07 but describes the concurrency test as optional when reproduction is unreliable. Preserve the acceptance gate by making it reproducible. Use bounded coordination in test code to hold a real run after it owns the lock and submit a competing reset. Record AC07 as open if this evidence is missing.

## D04 · HTTP contract details

Issue the backend-generated `X-Request-Id` on every application-handled response, including health and MVC error responses. Use the header for simple snapshot/catalog result shapes and include the same `requestId` in bodies that specify it. An error generated by Vite or a failed network request may lack the header and problem body. The UI displays the available transport evidence.

Use optional `errors` and `trace` fields only when relevant. Preserve the 404/405/415 statuses, represent expected injected transaction failures as HTTP 200 experiment outcomes, and use 409 for contention or insufficient funds. Specify strict JSON scalar coercion for numeric and Boolean lab inputs so that strings and fractional values cannot silently become valid integers or Booleans. DTO constraint failures retain field errors. Exercises in Request Journey are validated and accepted in memory.

## D05 · JPA evidence and source excerpts

Follow the canonical DTO comparison, fresh contexts, disabled cache/batching, and bounded thread-local inspector design in `docs/03`. An inspector tied to a session factory is shared across sessions, so scope capture to the synchronous worker thread and clear it in `finally`. Keep timing secondary to SELECT counts and label the ORM boundary. Render an explicit warning if DTO comparison fails. [Hibernate 6.6 StatementInspector](https://docs.hibernate.org/orm/6.6/javadocs/org/hibernate/resource/jdbc/spi/StatementInspector.html)

Use checked-in snippets with file and method labels. Update them alongside backend changes and verify against source during delivery. Keep the excerpts limited to the mechanism each lab demonstrates so production packaging and source browsing are unnecessary.

## D06 · Specification review notes

- **Health scope.** `docs/01` gives P0 the live dashboard and places enhanced health in P1. `docs/03` requires the real Actuator endpoint for P0. Use baseline health in P0 and leave enhanced presentation or metrics for later. Disable other Actuator endpoints and HTTP discovery links to satisfy a literal health-only check. [Actuator endpoint controls](https://docs.spring.io/spring-boot/3.5/reference/actuator/endpoints.html)
- **Architecture references.** README's Spring Framework 6.2 reference URL returned 404 during discovery, and its Hibernate link is for 6.4 while Boot manages 6.6. Use the version-matched API references for implementation. [Spring Framework 6.2.19 Transactional API](https://docs.spring.io/spring-framework/docs/6.2.19/javadoc-api/org/springframework/transaction/annotation/Transactional.html) · [Hibernate 6.6 StatementInspector](https://docs.hibernate.org/orm/6.6/javadocs/org/hibernate/resource/jdbc/spi/StatementInspector.html)
- **Malformed input UI.** `docs/03` makes a malformed JSON preset optional and AC03 requires the backend behavior. An editable JSON textarea provides a simple path to demonstrate it and inspect the raw request. Keep valid, negative-quantity, and missing-name presets.
- **Startup and packaging.** The Vite development server is the seminar host. Production hosting and a production SPA fallback are conditional in the product requirements. The P0 build still must type-check and bundle successfully. Offline rehearsal starts after dependency installation and wrapper warm-up.
- **Time and priority.** `docs/05` budgets a P1 slot after P0 stability. Reserve that time for P0 defects and rehearsal in this plan. The kickoff instructions defer implementation here because the active request is the Phase 0 review.

## D07 · Transaction sandbox boundary

The web boundary selects `SandboxScope.LOCAL_DEMO` for every transaction request. The same scope is used for lock selection, account lookup, reset, fresh reads, and the proxied write calls. `AccountStore` is the runtime account access point and resolves the local scope to the two existing seed IDs. The lock is held across the before read, write proxy calls, and after read. The two strategies receive the scope without needing to know how the caller was identified.

Expected injected failures are experiment outcomes. The orchestrator catches only the exact injected exception and checks fresh committed state before returning an outcome. Flush events occur inside the service methods. Commit and rollback completion events are recorded after the corresponding proxy boundary. D02 continues to govern availability in the overview until the transaction UI is integrated.

## D08 · Seminar hosting is a separate decision

Evaluate the wizard's native two-service option first. Establish Java 21 and Maven support, quotas, private ingress, same-origin routing and resource measurements before choosing hosted settings. Retain the local loopback profile and use it for the offline demo. A hosted profile, combined JAR, and container remain design options in [docs/06-seminar-deployment.md](docs/06-seminar-deployment.md). Hosted sessions, access controls and deployment require later verification.

## D09 · Anonymous educational playground

Visitors open SpringLab and run experiments directly. The product has no enrollment, personal registration, personal login, user profiles, password management, or persistent personal data. A future public rollout uses anonymous, server-managed sessions and isolated sandboxes for temporary experiment state. Security Arena identities are experimental credentials for that lab only. Keep `LOCAL_DEMO` for local operation. Full hosted isolation remains a deployment prerequisite. See the [seminar deployment proposal](docs/06-seminar-deployment.md#anonymous-access-and-visitor-data).

## D10 · JPA measurement and validation

Both strategies use separate read-only `REQUIRES_NEW` calls. The comparison checks all ordered department and employee IDs and names. Dataset metadata comes from grouped H2 counts. The SQL inspector records Hibernate SELECTs inside each measured call, keeps at most 120 statements and 2,000 characters per stored statement, and clears the thread-local capture in `finally`. The uncapped SELECT count and elapsed milliseconds describe one local execution at the ORM boundary. The elapsed measurement includes the proxy transaction and DTO mapping. Accept only JSON integers 10, 50, and 100. The catalog remains **Coming soon** until the JPA UI is integrated.

## D11 · Request Journey trace boundary

Store the trace on the servlet request. The demo filter starts a monotonic clock on POST and removes the attribute in `finally`. Only a selected Request Journey MVC handler can publish those events, so routing failures and other labs keep their existing response shape. The response uses the UUID generated by the shared request-ID filter.

`HANDLER_SELECTED` records MVC interceptor entry before argument binding. `VALIDATION_REJECTED` records the observed Bean Validation exception. `BODY_PARSE_REJECTED` records Spring's message-read exception for unreadable or missing bodies, including rejected JSON scalar conversions. Controller and service entry record events inside their method bodies. Serialize a snapshot of the recorded events. Each `elapsedMs` measures from the trace filter's start to that event. The trace ends before response serialization and does not describe inferred servlet or database milestones.

Request Journey echoes accepted values in memory. The demo mapper accepts actual JSON integers for numeric fields and actual JSON strings for names. [Spring MVC interceptor API](https://docs.spring.io/spring-framework/docs/6.2.19/javadoc-api/org/springframework/web/servlet/HandlerInterceptor.html)

## D12 · Frontend evidence and navigation

Use one shared fetch helper that retains the observed HTTP status, headers and raw body. Each page owns its experiment state and aborts its browser request on unmount. A client abort does not undo a transaction that the backend already accepted. Clear an earlier transaction result as soon as a new action starts. If a mutation fails, require a fresh snapshot or reset before another run.

The real catalog controls experiment links. Direct React routes remain available to explain the lab and show connection errors when the backend is unreachable. The Vite proxy remains the local path to the backend. Checked-in excerpts are imported as text and verified against their labeled Java methods.


## D13 · Phase 7.1 security patch baseline

On the dedicated security branch, use Spring Boot's family-level version properties for embedded Tomcat 10.1.62, Jackson BOM 2.21.7 and Log4j 2.25.5. Spring Boot 3.5.16 remains the parent. Bound JSON parser work on the demo ObjectMapper before validation and preserve its existing parse-rejection response. See the [security assessment](docs/07-security-audit.md) for the resolved artifacts, vendor advisories, remaining risks and regression evidence.

The approved local fallback remains on main. Recommend evaluating a supported Boot 4.1 maintenance release after explicit migration approval. Enterprise Boot 3.5 is an alternative if the owner has artifact access and ongoing support. Public hosting requires separate approval, patched toolchains, verified ingress controls and anonymous session isolation.

## D14 · Supported Boot 4.1 baseline on the migration branch

Use Spring Boot 4.1.3, Framework 7.0.11, Servlet 6.1, Hibernate 7.4.15.Final, H2 2.4.240 and native Jackson 3. Keep coordinated Tomcat 11.0.29 and Jackson BOM 3.1.9 patches. Use the Boot-managed Log4j 2.25.5 family. The demo health endpoint now includes readiness during seeding. Preserve the two Boot 3 refs and the original P0 specifications. See the [migration report](docs/08-spring-boot-migration.md) for the owner-authorized scope and verification.

## D15 · Anonymous seminar sessions

Keep `demo` and the default profile semantics. Explicit `seminar` activation requires one trusted origin. Use 256-bit opaque cookie IDs and separate synchronizer tokens, with a bounded single-JVM registry and no personal accounts. Lazily initialize two rows per owner in H2 using a composite primary key. Keep one lock per sandbox through initialization, transactions and expiration cleanup. Use global and per-session fixed-window limits and reject capacity before creating more state. Store an optional event code in deployment secret configuration. The loopback HTTP option uses a distinct development cookie. See [Phase 7.2](docs/09-anonymous-sandbox.md) for verified behavior and remaining hosted prerequisites.

## D16 · Single-JAR production candidate

Use an opt-in `-Pbundle-ui` build and `seminar,bundled` runtime profiles for the verified same-origin candidate. Build the Vite assets from the lockfile first. Spring serves the four known browser routes and fingerprinted static assets. Leave API failures to the backend. Keep the accepted Spring Boot 4.1.3 dependency graph and use patched Java 21 and Node 24 build/runtime tools. Require Linux ZIP extraction and checksum tools for the existing wrapper. Keep one backend JVM until the in-memory ownership model changes. The native Vibe Host flow is conditional on private API routing and a production static server. Keep the candidate local until runtime, routing, quota, certificate and auto-deploy settings are verified and deployment is authorized. [Runbook](docs/10-vibe-host-deployment.md)

## D17 · Self-hosted seminar ingress

Pause Vibe Host after its backend-only Nixpacks selections. Keep the verified application and Docker build intact. Use one packaged JVM on loopback behind an owner-approved Cloudflare Tunnel. Prefer an access-controlled Named Tunnel with an authenticated readiness probe. Quick Tunnel requires explicit public-test approval. Keep local rehearsal independent of the connector. Neither tunnel mode weakens the seminar profile or forwards trust to request headers. [Deployment runbook](docs/11-cloudflare-tunnel-deployment.md)
