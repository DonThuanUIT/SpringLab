# SpringLab self-hosted seminar with Cloudflare Tunnel

Phase 8.2 uses one Windows-hosted SpringLab JAR, with React, Tomcat, H2, and anonymous sessions on the same browser origin. The path is browser → Cloudflare HTTPS → outbound `cloudflared` connector → SpringLab on `127.0.0.1:8080`. Vibe Host is paused because its builder continued selecting the backend-only pipeline. The approved Dockerfile and branches remain available.

## Prerequisites and build

Use PowerShell 7.4+, patched Java 21 (verified Temurin `21.0.13.1+2`), Node `24.23.0` and npm `11.21.3`. The launcher uses `JAVA_HOME` or an explicit `-JavaHome`. Build from the repository root with these commands and stop at the first failure.

```powershell
Push-Location frontend
npm.cmd ci --strict-peer-deps
npm.cmd audit --json
npm.cmd run typecheck
npm.cmd run build
Pop-Location
Push-Location backend
.\mvnw.cmd --version
.\mvnw.cmd -B -ntp -Pbundle-ui clean verify
Pop-Location
Get-FileHash .\backend\target\springlab-0.1.0.jar -Algorithm SHA256
```

The JAR contains the frontend production assets. Node, Maven and Vite are unnecessary at runtime. Keep the JAR and Java on the presenter laptop for the fallback.

For a tunnel only, install the Windows executable in an owner-approved user location. Download the official executable and pass its path with `-CloudflaredPath`. Verify its checksum against the official release and run `cloudflared --version`. If the owner approves an installer and any machine-wide changes, the Windows Package Manager command is `winget install --id Cloudflare.cloudflared --exact`. Do not install it as a Windows service for this runbook. Windows executables require manual updates. [Cloudflare downloads](https://developers.cloudflare.com/tunnel/downloads/) · [Cloudflare release files](https://github.com/cloudflare/cloudflared/releases)

The launcher uses HTTP/2 to Cloudflare on outbound TCP 7844, ordinary DNS, and HTTPS to the setup/API and the chosen site. Check `Test-NetConnection region1.v2.argotunnel.com -Port 7844` and the same for `region2.v2.argotunnel.com`. The same documentation lists UDP 7844 for QUIC. Keep inbound router and Windows firewall settings unchanged. An outbound check cannot confirm that a tunnel or external browser works. [Tunnel network requirements](https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/configure-tunnels/tunnel-with-firewall/)

## Local rehearsal and stop

```powershell
pwsh -NoProfile -File .\scripts\start-seminar.ps1 -Mode Local
pwsh -NoProfile -File .\scripts\stop-seminar.ps1
```

Run the first command with a free port and provide a test participation code at the hidden prompt. For a code-free classroom demo, run `pwsh -NoProfile -File .\scripts\start-seminar.ps1 -Mode Local -NoParticipationCode`. Visitors select **Bắt đầu phiên ẩn danh** to enter a lab directly. Open the URL after readiness and run the seminar from the packaged UI. `Local` uses the app's loopback-only HTTP option and development cookie. It starts no connector. Use this mode for the projected presenter rehearsal or offline fallback. AC12 requires repeating the rehearsal after physically disconnecting the machine from its networks.

The launcher refuses an occupied port, verifies the launched JVM owns the loopback listener, and tracks each child by PID, full executable path and creation time. Stop can run from a second terminal. It disconnects the connector first and ignores stale or reused PIDs. The scripts use the current user's `%LOCALAPPDATA%\SpringLab\seminar` for logs and a small process record. Leave that directory outside source control. The launcher removes connector configuration at shutdown. Keep the tunneled launcher terminal open so it can stop both children when either exits. Use the stop script before starting any other application on the same port.

## Access-controlled Named Tunnel

Named mode is the default recommendation for seminar rehearsal. This launcher supports **locally managed credentials**. The owner must separately authorize and perform all Cloudflare account, DNS, and Access changes. Keep the credentials JSON outside the repository. Use a dedicated tunnel and hostname with no other connector or origin behind it.

1. Create a locally managed tunnel in an approved Cloudflare account. From a shell where the owner has approved account operations, the documented commands are `cloudflared tunnel login` and `cloudflared tunnel create springlab-seminar`. Record the UUID and credentials file pathname privately.
2. Configure a Cloudflare Access self-hosted application for the entire HTTPS hostname before attaching the route. Allow only the approved human testers and a separate short-lived **Service Auth** policy for the launcher's preflight token. Add the tunnel DNS route after the access policy is in place, using `cloudflared tunnel route dns springlab-seminar <approved-hostname>` if using the CLI. Verify the anonymous challenge is enabled for all paths and there is no other public hostname or origin bypass.
3. In PowerShell 7, input the Service Auth values privately and run the following. Replace placeholder strings with the approved values. At the prompt type the requested confirmation only after the access policy and network are checked.

```powershell
$env:SPRINGLAB_CF_ACCESS_CLIENT_ID = Read-Host -MaskInput 'Access service client ID'
$env:SPRINGLAB_CF_ACCESS_CLIENT_SECRET = Read-Host -MaskInput 'Access service client secret'
try {
    & .\scripts\start-seminar.ps1 -Mode Named -NamedOrigin 'https://<approved-hostname>' `
        -TunnelId '<tunnel-uuid>' -CredentialsFile '<path-outside-the-repository>'
} finally {
    Remove-Item Env:SPRINGLAB_CF_ACCESS_CLIENT_ID, Env:SPRINGLAB_CF_ACCESS_CLIENT_SECRET
}
```

Use the canonical hostname without a port, trailing slash, credentials or path. The launcher requires an anonymous Cloudflare Access login redirect on the UI, health, and session paths before connecting, and repeats the check after authenticated readiness. The approved client ID and secret are sent only to the configured HTTPS origin as `CF-Access-Client-Id` and `CF-Access-Client-Secret`, with redirects disabled. The connector reads the named tunnel credential from its file. The generated ingress configuration routes only the approved hostname to loopback and ends with a 404 rule. A nonstandard Access response that fails this check requires a configuration review.

[Locally managed tunnel setup](https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/do-more-with-tunnels/local-management/create-local-tunnel/) · [Cloudflare Access service tokens](https://developers.cloudflare.com/cloudflare-one/access-controls/service-credentials/service-tokens/)

## Explicitly public Quick Tunnel

Use Quick mode only after separate approval for a publicly addressable test. It generates an HTTPS `trycloudflare.com` URL that changes on restart. The launcher does not enable an access restriction for this mode. The participation code gates app session creation by default. Adding `-NoParticipationCode` lets anyone with the URL start a session. The launcher prints a warning before the public authorization prompt. Use Named mode if private access is required.

```powershell
pwsh -NoProfile -File .\scripts\start-seminar.ps1 -Mode Quick -AllowPublicQuickTunnel
```

The launcher prompts for explicit confirmation. It holds an exclusive loopback socket on the target port while the connector obtains its generated URL and releases it immediately before starting the JVM. Keep the port reserved for SpringLab during the run. It prints the generated URL only after checking the packaged UI, API mode, and health through that URL. A startup failure closes the connector. Use a private Named Tunnel as the seminar route where possible. [Cloudflare Quick Tunnels](https://developers.cloudflare.com/tunnel/get-started/quick-tunnels/)

## Secrets, cache, and operating limits

- Participation codes are enabled by default. Use `-NoParticipationCode` to skip the prompt and remove any inherited code from the Java process. For a Named Tunnel, append the switch to the launch command. Cloudflare Access remains required in Named mode. With code protection enabled, the launcher prompts without echo or reads `SPRINGLAB_SEMINAR_PARTICIPATION_CODE` from the launching process. Use 8–128 printable ASCII characters with no spaces. The code is sent only to the Java child environment. Keep it out of arguments, logs, commits, and the QR code. Never place Cloudflare credentials, service tokens, generated URLs, or runtime state in the repository. Share the event code separately and rotate it between events if needed.
- The launcher explicitly selects `seminar,bundled`, configures the actual origin through `SPRINGLAB_SEMINAR_ORIGIN`, binds `SERVER_ADDRESS=127.0.0.1` and disables forwarded-header trust. Tunnel modes leave `SPRINGLAB_SEMINAR_LOCAL_HTTP` unset. Keep HTTPS, `__Host-SpringLab`, Origin and CSRF checks, anonymous ownership, rate and body limits, and health-only Actuator. Use one JVM. A restart clears its in-memory sessions and balances.
- Default script settings are `-Port 8080 -InitialHeapMiB 128 -MaxHeapMiB 384 -MaxSandboxes 15 -MaxConcurrent 2 -RequestsPerMinute 300 -SessionRequestsPerMinute 60 -IdleSeconds 1800 -LifetimeSeconds 14400 -MaxBodyBytes 16384`. These options are configurable. Available sandbox slots are an admission limit. Use measured load stages to determine supported attendance.
- Spring sends `Cache-Control: no-store` for seminar API responses. Configure Cloudflare to bypass caching for `/api/*` and the health path. Avoid cache rules that override the origin's response or mix cookies between visitors. Preserve Origin, CSRF and participation headers, `Set-Cookie`, request ID, status, method, and body. Cache only fingerprinted assets according to their response headers. [Cloudflare origin cache rules](https://developers.cloudflare.com/cache/concepts/cache-control/) · [Cloudflare Cache Rules settings](https://developers.cloudflare.com/cache/how-to/cache-rules/settings/)

If the launcher says the port is occupied, identify the listener or choose another approved loopback port. Avoid starting a connector for an existing demo. For a 502 or readiness timeout, check the loopback listener, the connector log, DNS, outbound 7844, Access challenge, and the exact configured hostname. Inspect `java.stdout.log`, `java.stderr.log`, and the connector files locally, with values redacted before sharing. If a session is stale after restart, reconnect explicitly for fresh balances. If shutdown reports an identity mismatch, leave the unrelated process alone.

## Verification after separate authorization

Use a mobile device on cellular data plus two independent browser profiles. Confirm the trusted HTTPS certificate and exact hostname, anonymous denial for Named mode, and allowed access without exposing the Java listener. Check health and catalog, SPA deep-link refresh, no HTML API fallback, Java/JSON/SQL highlighting, mobile rendering and same-origin asset URLs. Verify no `CF-Cache-Status: HIT` or cached private responses across the two visitors.

With code protection enabled, check an incorrect and a valid participation code. In code-free mode, confirm visitors can start a session without a code. Verify the host-only `__Host-SpringLab` cookie (Secure, HttpOnly, Path=/, SameSite=Strict, no Domain), exact Origin and CSRF rejection, and no H2 console or other Actuator endpoints. Exercise REST success and validation or malformed JSON, independent partial commit, atomic rollback, atomic commit and reset, and JPA 11/51/101 versus 1 SELECT with equal canonical DTOs. Compare visitor balances after mutating one visitor. Test request size, bounded rates, idle expiration, restart, explicit reconnect without replay, and shutdown, confirming the route and the listener close. Review logs for sampled secrets and verify the cache rule preserves required headers.

With separate load-test authorization, run **1 → 3 → 6 → 10** independent visitors against the approved rehearsal hostname. Warm the JVM, then stagger visitor actions across representative REST, transaction, and JPA requests. Maintain a fixed action mix and request budget per visitor, with at most two expensive requests in flight initially. Capture p50/p95 latency, successful requests, controlled 409/429/503 outcomes, unexpected responses, JVM CPU and memory, tunnel stability, isolation and available throughput. Advance only after a stable stage. Stop on a health or isolation failure, rising unexpected errors, network instability or presenter-machine pressure. Report the highest repeatably stable stage and exact request pace.

Before the seminar, verify the selected route, power and network availability, local fallback and reproducible five-minute script. Share the URL and code separately. After final URL and external verification approval, generate a QR locally for the exact HTTPS landing URL with no secret or tracking parameters. Scan it on two devices and include a text URL on the slide. If the edge or network fails, stop the tunnel and use `-Mode Local` on the presenter laptop. Bring the downloaded JAR and Java and complete the separate disconnected rehearsal.
