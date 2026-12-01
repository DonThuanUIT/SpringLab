# SpringLab seminar deployment proposal

2026-12-01 · Phase 3 review

The preferred hosting candidate is Vibe Host's native two-service flow. The verified loopback setup remains the offline seminar fallback. The local setup now includes the transaction and JPA APIs. Hosted packaging, configuration, and public access are proposals for a later review.

## What is confirmed

- The operator reported that the Vibe Host wizard recognized `DonThuanUIT/SpringLab` on `main` as a monorepo with a Java backend and a Vite frontend. The wizard proposes creating and automatically connecting two services using standard resource allocations.
- The preparation screen did not expose runtime versions, build or start commands, or per-service resources. The operator previously reported an account total of 2 CPU cores and 4 GB RAM, with about 0.9 cores, 2.7 GB RAM, and two slots available at the time. These figures are planning inputs and may change. Two services would use both reported slots if each consumes one.
- The vendor documents GitHub imports, managed builds and containers, deployment logs, and HTTPS. This confirms the general platform workflow. It does not establish Java 21 support or private routing for this project. [Mắt Bão Vibe Host v2 guide](https://wiki.matbao.net/huong-dan-su-dung-trien-khai-website-nhanh-de-dang-nen-tang-deploy-website-tu-dong-tren-nen-tang-vibe-host-v2/) · [Vibe Host product information](https://www.matbao.net/hosting/vibe-hosting)
- The operator confirmed no deployment was initiated. `springlab.n1.tinhgon.xyz` is a proposed hostname. DNS, TLS, application availability, and private ingress for the project remain unverified.

## Deployment options

### Native Vibe Host with Java and Vite services

First verify Java 21 in the build and runtime, Maven Wrapper execution, dependency downloads, Node 24, project roots, how Vite's `dist/` is served, and how the platform sets the listening port and performs health checks. Verify that the backend can stay private, that frontend ingress can forward both API and health paths, and that an access-controlled rehearsal can run without publishing the application. Confirm quotas and allocations for build and runtime separately. Measure build resource peaks, JVM warm-up and steady-state memory, and a small concurrent rehearsal before estimating capacity.

Use a future, explicitly activated `seminar` Spring profile with the platform-provided port and an explicit ingress-compatible bind address. For example, `server.port=${PORT}` is appropriate only if the platform confirms the variable name and its value. Require those values at startup and verify proxy reachability, forwarding of HTTPS scheme, and health behavior. Keep local defaults at `127.0.0.1:8080`. The hosting profile should activate labs only after hosted sandboxing and access controls are wired. Phase 2 has no hosting profile or hosted override. [Spring Boot externalized configuration](https://docs.spring.io/spring-boot/3.5/reference/features/external-config.html)

Keep browser fetch URLs relative for the preferred same-origin path. Serve frontend assets and SPA route fallback on the proposed origin, route `/api/**` and the exact `/actuator/health` path to the private Java service, and preserve method, body, status, and response headers. API paths must reach the backend before SPA fallback. Vite's `server.proxy` applies to development and is absent from the static production output. Automatic service connection still requires an actual browser and HTTP smoke test from the deployed origin. [Vite server configuration](https://vite.dev/config/server-options.html#server-proxy)

If the provider only offers separate browser-visible origins, it would require explicit frontend API origin configuration and an exact origin allowlist on the backend. Credentialed requests need explicit credentials on the browser call and credentialed CORS on the backend. Allow only the methods and headers the app uses, handle preflight, and expose `X-Request-Id` to the frontend only if needed. Block arbitrary origins and wildcard credentialed routes. Two origins can still be same-site depending on scheme and registrable domain. For genuinely cross-site credentials, browser cookie policies may block session cookies even with `SameSite=None; Secure`. Prefer same-origin ingress.

### Single executable JAR

A future packaging step could build the Vite assets, bundle them as Spring Boot static resources, and run one executable JAR on Java 21. One port can serve the browser, API and health at the same origin, using one runtime slot if the platform supports Java artifacts. This requires a repeatable combined build and a browser-route fallback that excludes API and Actuator paths. The current Maven backend build does not bundle the frontend. Hosting compatibility, build quotas and static routing remain unverified.

### Single container

A future container could package the combined JAR and pin a Java 21 runtime in one image, with one service port. It would require a provider-supported custom image workflow, resource limits, access-controlled ingress, and deployment smoke tests. The provider's managed containers do not establish account support for custom images. Phase 2 includes no Dockerfile or container build.

### Local offline fallback

Use two local terminals and the exact commands in [IMPLEMENTATION_STATUS.md](../IMPLEMENTATION_STATUS.md#start-both-applications-on-windows). Warm the Maven Wrapper, Maven dependencies, and npm install before the seminar. Start the backend from the warm Maven cache, using Maven `-o` if disconnected, and start Vite from the already installed `node_modules`. Use loopback and the presenter laptop with projection. The local topology and live health path were verified in Phase 1. Rehearse a full offline run before the event. In-memory H2 resets on a JVM restart.

## Anonymous access and visitor data

SpringLab is an interactive educational playground. Visitors open the site and run experiments directly, without enrollment or an account. The product excludes personal registration, personal login, user profiles, password management, and persistent personal data.

A future public rollout requires anonymous, server-managed sessions and isolated sandboxes before mutable experiments are exposed. A session exists to scope temporary experiment state. It carries an opaque ID and expires along with its sandbox data. Security Arena identities, if that lab is added later, are fictional credentials for the security exercise only. They grant no site-level account or access to another visitor's sandbox. The local demo keeps using `LOCAL_DEMO`.

## Evolving the local sandbox to seminar sessions

1. **Ownership.** Today `SandboxScope.LOCAL_DEMO` is selected by the controller, passed into read/reset and both transaction strategies, and resolved by `AccountStore` to the two fixed H2 rows. For sessions, use an immutable server-issued scope key and a sandbox record with timestamps. Give account rows a sandbox owner and a unique `(sandbox_id, account_slot)` constraint. Initialize A and B in one transaction and scope every snapshot, update, and reset by sandbox plus slot. Keep IDs 1 and 2 as logical API labels within each sandbox. The independent and atomic proxy boundaries can stay as they are.
2. **Identity.** Resolve the scope from an opaque server-managed session at the web boundary. Issue a high-entropy ID and a host-only `HttpOnly` cookie over HTTPS with `Secure`, an appropriate path, and `SameSite=Lax` for the same-origin design. Verify cross-site cookie behavior explicitly if that deployment becomes necessary. Never accept a caller-supplied sandbox key as authorization. An invalid or expired hosted session must never fall back to the shared local scope.
3. **Lock and lifetime.** Key run/reset/snapshot locks by scope. Keep one backend JVM while the database and locks remain process-local. Expire idle sessions and enforce a maximum lifetime. Mark a scope expiring, prevent new runs, and delete its two account rows transactionally only once active work releases its lease. Remove the lock only after cleanup and all lock references are gone. Recheck expiration while acquiring a lease so a cleanup race cannot resurrect a deleted sandbox.
4. **Bounds.** Configure a maximum active sandbox count, bounded concurrent work and connection pools, a body size cap, and per-session and per-IP creation and mutation limits. Return a controlled refusal at capacity. Choose numeric limits after a private load test, including startup, burst and expiration behavior. Keep account data fictional and telemetry free of session cookies and secrets.
5. **Isolation checks.** Use two distinct HTTP session jars. Prove one user's snapshot and reset cannot observe or mutate the other's balances, and a caller-supplied ID cannot select another scope. Hold a flushed debit and show that the same scope returns busy while the other scope can finish. Verify cleanup and recreation, expiration during an active run, maximum session count, malformed cookie handling, and the four transaction outcomes per sandbox. Keep AC04–AC07 running for the loopback profile.

## Public access safeguards

Before any public rollout, require separate approval and an access-controlled rehearsal. Use HTTPS and an ingress access policy appropriate for seminar attendees, keep the backend address private where possible, and reject cross-site state changes using CSRF tokens on mutating requests with origin validation. Cookie flags and CORS alone do not provide CSRF protection. Keep health minimal and enforce rate limits, request and execution bounds, narrow endpoint exposure, and safe logging. Treat process restarts and redeploys as session loss with an explicit reconnect flow. Verify that linked GitHub changes cannot auto-publish the current local-only profile.
