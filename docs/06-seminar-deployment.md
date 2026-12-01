# SpringLab seminar deployment proposal

2026-12-01 · Phase 7.2 local verification

The preferred hosting candidate is Vibe Host's native two-service flow. The verified loopback setup remains the offline seminar fallback. The local setup includes all three labs and a verified loopback seminar profile. Hosted packaging, configuration, and public access require a separate review.

## What is confirmed

- The operator reported that the Vibe Host wizard recognized `DonThuanUIT/SpringLab` on `main` as a monorepo with a Java backend and a Vite frontend. The wizard proposes creating and automatically connecting two services using standard resource allocations.
- The preparation screen did not expose runtime versions, build or start commands, or per-service resources. The operator previously reported an account total of 2 CPU cores and 4 GB RAM, with about 0.9 cores, 2.7 GB RAM, and two slots available at the time. These figures are planning inputs and may change. Two services would use both reported slots if each consumes one.
- The vendor documents GitHub imports, managed builds and containers, deployment logs, and HTTPS. This confirms the general platform workflow. It does not establish Java 21 support or private routing for this project. [Mắt Bão Vibe Host v2 guide](https://wiki.matbao.net/huong-dan-su-dung-trien-khai-website-nhanh-de-dang-nen-tang-deploy-website-tu-dong-tren-nen-tang-vibe-host-v2/) · [Vibe Host product information](https://www.matbao.net/hosting/vibe-hosting)
- The operator confirmed no deployment was initiated. `springlab.n1.tinhgon.xyz` is a proposed hostname. DNS, TLS, application availability, and private ingress for the project remain unverified.

## Deployment options

### Native Vibe Host with Java and Vite services

First verify Java 21 in the build and runtime, Maven Wrapper execution, dependency downloads, Node 24, project roots, how Vite's `dist/` is served, and how the platform sets the listening port and performs health checks. Verify that the backend can stay private, that frontend ingress can forward both API and health paths, and that an access-controlled rehearsal can run without publishing the application. Confirm quotas and allocations for build and runtime separately. Measure build resource peaks, JVM warm-up and steady-state memory, and a small concurrent rehearsal before estimating capacity.

Use the explicitly activated `seminar` profile implemented in Phase 7.2. Configure `springlab.seminar.origin` for the exact HTTPS frontend origin and use Spring's standard `server.port` and `server.address` properties after confirming the platform's ingress rules. No platform-specific variable name is assumed. The packaged implementation was exercised on loopback only. [Profile and session verification](09-anonymous-sandbox.md)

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

Phase 7.2 implements anonymous, server-managed sessions and isolated sandboxes. Public rollout still requires platform and ingress verification. A session exists to scope temporary experiment state. It carries an opaque ID and expires along with its sandbox data. Security Arena identities, if that lab is added later, are fictional credentials for the security exercise only. They grant no site-level account or access to another visitor's sandbox. The local demo keeps using `LOCAL_DEMO`.

## Seminar sessions and deployment prerequisites

Phase 7.2 resolves a server-owned sandbox from an opaque cookie, initializes A/B on first transaction access and scopes snapshots, transfers and resets by owner. The sandbox and lock live in one JVM, with bounded capacity and periodic idle and maximum-lifetime cleanup. The frontend reconnects explicitly after losing a session. Initial defaults allow up to 50 active session slots and eight concurrent API requests. The local rehearsal used six simultaneous visitors. Vibe Host capacity remains unverified. [Lifecycle and measured local evidence](09-anonymous-sandbox.md)

An optional event participation code can be configured as a secret before startup. The app expects a same-origin HTTPS frontend and backend routing. Cookies are Secure, HttpOnly, host-only and SameSite=Strict in seminar HTTPS mode. Mutating calls also require an exact configured Origin and, after admission, a CSRF token. The application does not trust caller forwarding headers. Separate-origin hosting would require another reviewed design and deployment verification.

## Public access safeguards

Before any public rollout, require separate approval and an access-controlled rehearsal. Use HTTPS and an ingress access policy appropriate for seminar attendees, keep the backend address private where possible, and reject cross-site state changes using CSRF tokens on mutating requests with origin validation. Cookie flags and CORS alone do not provide CSRF protection. Keep health minimal and enforce rate limits, request and execution bounds, narrow endpoint exposure, and safe logging. Treat process restarts and redeploys as session loss with an explicit reconnect flow. Verify that linked GitHub changes cannot auto-publish the current local-only profile.
