# Phase 7.2 · Anonymous seminar sessions and sandbox isolation

Verified locally on 2026-12-01 on `codex/phase-7-2-anonymous-sandbox` from the approved Boot 4 baseline, `69fd9e0`. All **95 backend tests** passed, including the original 86. No hosting resources were created or deployed.

## Profiles and activation

- **Default** keeps health on loopback and excludes the catalog, experiment and session endpoints.
- **Demo** keeps the existing loopback workflow, exact transaction API and shared `LOCAL_DEMO` seed. The frontend receives mode `local`.
- **Seminar** requires explicit activation and a valid `springlab.seminar.origin`. The application rejects combined demo and seminar profiles. H2 contains no `LOCAL_DEMO` account rows in seminar mode. All experiment requests require an admitted session, including the read-only REST/JPA experiments. Overview, catalog, mode and health remain available before admission.
- The normal seminar configuration requires a single HTTPS origin, such as `https://springlab.n1.tinhgon.xyz` if that domain is later approved. Supply standard Spring `server.address` and `server.port` values after confirming the platform contract. Both default to the existing loopback configuration. `springlab.seminar.local-http=true` permits only a loopback HTTP origin and loopback bind. It selects a distinct development cookie. The real HTTPS transport and Vibe Host routing remain pending.

Run locally with the repository's JDK 21 setup. From `backend/` after verifying the build, start:

```powershell
& "$env:JAVA_HOME/bin/java.exe" -jar target/springlab-0.1.0.jar --spring.profiles.active=seminar --springlab.seminar.local-http=true --springlab.seminar.origin=http://127.0.0.1:5173
```

From `frontend/` after installation and build:

```powershell
.\node_modules\.bin\vite.cmd preview --host 127.0.0.1 --port 5173 --strictPort
```

Open [SpringLab](http://127.0.0.1:5173/). Enter any lab and select **Bắt đầu phiên ẩn danh**. For the presenter-only workflow, use the regular `demo` commands in the [README](../README.md).

## Session and database ownership

`POST /api/v1/session` issues a 32-byte random bearer ID and a separately generated 32-byte CSRF token. The bearer lives only in a cookie on the client. A bounded process-local registry resolves the bearer to an independent server-generated sandbox UUID. Client-supplied owner IDs in either headers or query strings are irrelevant to this lookup. The API exposes neither the sandbox UUID nor the session ID. The optional access code grants participation in the event. No personal account or profile is created.

A valid session can reconnect and recover the same CSRF token and sandbox. Missing, invalid, duplicate recognized cookie values, or expired cookies cannot authorize an experiment. They receive a controlled 401 on protected routes. An explicit connect from a browser without a valid cookie may create a new session, subject to the bootstrap checks. Simultaneous connections without a valid cookie represent distinct sessions. Concurrent requests carrying one valid cookie share a single sandbox.

Sessions reserve a bounded registry slot. H2 creates accounts only when a session first accesses the transaction lab. Initialization commits both fictional accounts in one transaction. The primary key on `lab_account` is `(sandbox_id, id)`, so H2 enforces unique slots 1 and 2 per sandbox. A and B each start with 1,000,000 VND. Snapshot, transfer and reset lookups use both key fields. Snapshot responses keep the logical account IDs and labels. Spring's independent and atomic transaction proxy boundaries are preserved. All sessions share the original read-only JPA dataset of 100 departments and 1,000 employees.

## Lifecycle, concurrency and resource limits

- Each sandbox owns a lock. Account creation, read, reset, and both transfer strategies use that lock. A conflicting request receives 409. Different sandboxes can hold their locks concurrently.
- Cleanup runs every 30 seconds and is also attempted during new admission. It takes the same lock, skips active sandboxes, rechecks expiration, deletes that sandbox's account rows in one database transaction, and then removes the registry entry and its lock. Failed deletion leaves the entry available for a later retry. An in-flight transaction completes even if the session reaches expiry while it runs. Ownership and expiry are rechecked after acquiring the lock before new account work.
- Application restarts destroy the registry and in-memory account rows. Held cookies become invalid. Explicit reconnect creates fresh balances. The frontend clears the failed lab and its previous results before remounting and reading the new snapshot. It never replays the failed action.
- The following `springlab.seminar.*` values are provisional defaults. All bounds are validated at startup.
  - `max-sandboxes=50` reserves at most 50 session slots, including connected visitors who only use REST or JPA.
  - `idle-seconds=1800` and `lifetime-seconds=14400` are the inactivity and absolute deadlines. An admitted lab request or valid reconnect refreshes idle time only.
  - `max-concurrent=8` limits simultaneous API requests, including body reads and synchronous experiments. Saturation and session capacity have distinct controlled 503 responses.
  - `requests-per-minute=900` and `session-requests-per-minute=120` are fixed-window API limits. The global limit also bounds bootstrap and participation-code attempts. A rate refusal returns HTTP 429 and `Retry-After`. There is no IP-indexed state or reliance on caller-supplied forwarding headers. Requests in successive windows can burst near the boundary.
  - `max-body-bytes=16384` caps non-read API request bodies before JSON processing, including chunked transfers. Oversized input returns 413. Jackson retains its separate parser limits. Seminar also disables multipart handling and bounds Tomcat connections, worker threads and keep-alive time. The after-proxy total upload deadline and edge admission policy still require platform verification.
- Use one JVM while identity, locks and H2 remain process-local. A public user can still consume multiple anonymous slots and the shared global limit can affect all visitors. Private ingress, an event code where appropriate, and a verified edge limit are required before using the provisional numbers as a capacity commitment.

## Cookies, CSRF and frontend

HTTPS mode emits the host-only `__Host-SpringLab` cookie with `Path=/; Secure; HttpOnly; SameSite=Strict` and no `Domain`. The loopback mode uses `SpringLabLocal` without `Secure`. Both use server-side expiry; browser persistence does not restore server state after restart.

Bootstrap checks the configured exact `Origin` and a dedicated `X-SpringLab-Session: connect` header that ordinary browser forms cannot add. If configured with `springlab.seminar.participation-code`, new sessions also provide `X-SpringLab-Code`. Set it from deployment secret configuration and keep it out of source, startup arguments and logs. Existing valid sessions can reconnect with their cookie. All other non-read seminar API requests need exact Origin and the session-bound `X-SpringLab-CSRF` token. Relative fetch URLs with same-origin credentials carry the cookie. The frontend holds the CSRF token in memory and clears the participation-code input after each attempt. It displays controlled rate, capacity and reconnect messages. Neither CORS nor cookie policy is the sole CSRF control. Backend forwarding-header processing is disabled. The application uses the configured origin rather than deriving trust from proxy headers. [OWASP synchronizer token and origin guidance](https://cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html)

The existing Actuator exposure is limited to health. H2 console remains disabled. The filter and existing advice log no raw cookies, bearer IDs, tokens or participation codes. Verify separate proxy and platform logging behavior before any exposure.

## Verification evidence

Commands ran on Windows with Oracle JDK 21.0.12.1, Maven 3.9.16 via Wrapper 3.3.4, Node 24.21.0 and npm 11.19.0.

- `mvnw.cmd -B -ntp clean verify` exited 0 with **95 passed, 0 failures, 0 errors, 0 skipped**. The final focused `mvnw.cmd -B -ntp '-Dtest=SeminarIntegrationTest' test` exited 0 with **9 passed**. The focused cases include real HTTP cookie jars, a controllable clock and latches for concurrency. During implementation, the first focused attempt found early filter initialization trying to resolve JPA before the web context finished. Deferred registry injection resolved it.
- Visitor A's independent debit left 500,000/1,000,000 VND while B stayed at 1,000,000/1,000,000. After B's successful transfer and A's reset, A was 1,000,000/1,000,000 and B remained 500,000/1,500,000. Spoofed owner headers and query parameters failed to select another scope. All four outcomes ran in both sandboxes. H2 rejected a duplicate account slot.
- Two overlapping requests to the same sandbox returned one busy response during lazy initialization. Another sandbox initialized independently, leaving two rows per owner. A reset during an active transfer returned 409. Two held transfers for distinct sandboxes progressed together while a third admitted operation received 503. Expiration with both locks held preserved the rows until the runs completed. The tests reclaimed rows and registry slots, rejected idle and maximum-lifetime expirations, reconnected with fresh seed, and verified capacity refusal.
- Security checks observed 403 for invalid or absent Origin and missing or invalid CSRF; 403 requiring the configured participation code; 401 for invalid or malformed cookies; 429 for session and global limits even with a supplied forwarding header; and 413 for both fixed-length and chunked oversized bodies. Health stayed reachable when the simulated global budget was exhausted. Missing seminar origin caused the packaged process to exit 1, as expected. In a separate loopback run with HTTPS-mode configuration, the actual response header matched the Secure cookie flags. Browser HTTPS over a real ingress was outside this rehearsal.
- A packaged loopback script using two independent cookie jars exited 0, demonstrated independent balances and reset, and carried the old cookies across a real restart. Both cookies received 401. One visitor reconnected with fresh seed while the other cookie still received 401. Default-profile regressions remained green. Authorized seminar REST and JPA kept their semantics, including **11/51/101 vs 1/1/1 SELECTs** and full canonical DTO equality.
- `npm.cmd ci --strict-peer-deps`, `npm.cmd audit --json`, `npm.cmd run typecheck`, and `npm.cmd run build` exited 0. npm reported zero advisories and no dependency versions were changed. All six Java excerpts matched their source.
- The actual browser used the production Vite preview and seminar JAR on 127.0.0.1:5173 and 127.0.0.1:8080. It showed live health, anonymous admission, partial commit and rollback, REST 200 and validation 400, and JPA **101 vs 1** with matching DTOs. Java, JSON and SQL rendered colored tokens. At 390 px the page fit the viewport and long SQL scrolled within its panel. After a separate backend restart, the next transaction attempt showed the expired-session prompt and removed the old outcome. Explicit reconnect rendered 1,000,000 VND per account with no replay. The independent visitor demonstration used equivalent isolated HTTP cookie jars. All verification listeners were stopped afterward.

The packaged checks ran from the repository root with:

```powershell
python -X utf8 (Join-Path $env:TEMP 'springlab-72-rehearsal.py')
python -X utf8 (Join-Path $env:TEMP 'springlab-72-profile-check.py')
```

These were temporary local verification scripts. Both exited 0. The default JAR returned 404 for mode, catalog and account routes. The demo JAR exposed mode `local` and both 1,000,000 VND balances without an anonymous cookie.

### Concurrent rehearsal

The local packaged run used six simultaneous independent clients, each connecting and completing five rounds of reset, fault transfer, snapshot, REST order and a 100-department JPA comparison. **156 of 156 requests returned HTTP 200**, in **1.359 s** on a Windows machine with 12 logical processors. Client latency p50 was **12.30 ms**, and p95 was **82.57 ms**. JVM CPU time increased **6.969 CPU seconds** across all threads. Windows process working set was **351.73 MiB before**, **375.14 MiB peak sampled**, and **371.05 MiB after**, sampled every 25 ms during the burst. These are process measurements for one short local loopback run. The two-jar isolation and restart checks ran outside the measured burst. The run gives no tested estimate for a hosted instance or for 50 concurrent users.

## Remaining deployment requirements

Verify platform Java, Maven and Node patch levels, same-origin TLS and private backend routing, preservation of required headers and cookies, forwarded-header policy, build and runtime limits, edge rate and body/time limits, and sanitized logs. Confirm the exact proposed domain, restart behavior, and instance count in a separately approved private rehearsal before public exposure. Repeat the dependency and platform audit at that point. The local mode and the approved Boot 3 and Boot 4 fallback refs remain available. **AC12 stays open** pending a physically network-disconnected rehearsal. [Deployment proposal](06-seminar-deployment.md)
