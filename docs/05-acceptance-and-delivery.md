# 05 — Acceptance, tests, delivery and seminar

## 1. Acceptance checklist
| ID | Given / When / Then | Priority |
|---|---|---|
| AC00 | Backend down -> dashboard unavailable; backend up -> actual health | P0 |
| AC01 | Valid REST request -> 200 and filter/handler/controller/service observed | P0 |
| AC02 | Negative quantity / blank name -> 400, field errors, no controller/service events | P0 |
| AC03 | Malformed JSON -> 400, no stack trace | P0 |
| AC04 | Reset -> A/B 1M each; independent failure -> A 500k/B 1M | P0 |
| AC05 | Reset -> atomic failure -> A/B 1M; read fresh DB after run | P0 |
| AC06 | Both modes no failure -> A 500k/B 1.5M; total 2M | P0 |
| AC07 | Insufficient funds -> 409 without new writes; concurrent reset/run locked | P0 |
| AC08 | Compare 10/50/100 -> same canonical result, SELECT counts 11/51/101 vs 1 | P0 |
| AC09 | Repeated JPA run -> fresh captures, no leaked SQL across requests | P0 |
| AC10 | Frontend actual status/DB/SQL result; no hardcoded result on network failure | P0 |
| AC11 | `mvnw test`, `npm ci`, `npm run build` pass; run real UI smoke | P0 |
| AC12 | Restart resets seed; README exact startup commands work | P0 |
| AC13 | Bean nodes/edges reflect container metadata and allowlist | P1 |
| AC14 | Security 200/401/403 matrix and all P0 tests still pass | P1 |
| AC15 | Actuator only health exposed; no public bind, no H2 console | P0 |
| AC16 | AI key absent -> core unaffected, static fallback labeled; sanitized event only | P2 |

## 2. Testing strategy
Backend unit tests for DTO/service logic when appropriate. `@SpringBootTest` + MockMvc for REST and security; full real H2 integration for transaction and JPA. Transaction integration test methods MUST NOT be wrapped in default test transaction: reset via real service, run, query committed state fresh. Use isolated DB/context, seed explicitly, no parallel mutation tests unless dedicated. SQL count integration test must call actual inspector; assert DTO equality and count. Test invalid amount equivalent not applicable fixed amount; test missing/invalid mode/fail flag, insufficient funds, repeated reset. Concurrency lock test optional if not reliably reproducible manually; if acceptance not tested, report as unverified. Frontend build + manual smoke; optional Vitest if time, not prerequisite for extra tooling. No test latency ordering assertion.

## 3. Milestones (relative time, planning estimates not guarantee)
| Budget | Deliverable | Gate |
|---|---|---|
| 0:00–0:30 | Environment, scaffold, lockfile, health, seed | Backend starts, frontend starts |
| 0:30–1:45 | Transaction lab backend + test | 4 matrix cases pass |
| 1:45–3:00 | JPA lab backend + test | Count 11/51/101 vs 1, equal data |
| 3:00–3:45 | REST lab + trace tests | Valid/invalid/malformed pass |
| 3:45–5:15 | Dashboard + 3 lab UIs | Real API integration works |
| 5:15–6:15 | Full P0 smoke + documentation | P0 release candidate |
| 6:15–7:00 | P1 Bean OR Security if P0 stable | Additional tests pass |
| 7:00–8:00 | Final fixes and rehearsal | No new feature after cutoff |
P2 only if spare time and stable. If deadline close, drop P1/P2; simplify graph/style; keep core real. Reserve at least 45 minutes for rehearsal. If Java/Node dependencies fail to resolve, diagnose first; never replace with fake frontend.

## 4. Five-minute demo script
0:00–0:30: Introduce SpringLab, show health actual. Explain labs use real backend, sample domain fictional.
0:30–1:15: Request Journey valid then negative quantity; show 400 and absence of controller/service events. Explain @Valid.
1:15–2:45: Reset accounts, independent commits + injected failure: total 1.5M. Reset, atomic + same failure: total 2M. Show code/proxy/rollback. Note not a real bank, no distributed transaction.
2:45–4:15: JPA compare N=10 then 100. Show actual SELECT count and SQL; explain lazy loading and JOIN FETCH, timing may vary.
4:15–5:00: Summarize same business behavior, different engineering outcomes; optional Bean/Security only if time. Keep terminal available if asked for evidence.

## 5. Risk register
| Risk | Mitigation |
|---|---|
| Agent overbuilds | P0 gates, no new dependencies without need |
| Fake demo | API and DB assertions; reject hardcoded metrics |
| Proxy transaction bypass | Separate beans; test outside transaction |
| N+1 not reproduced | Fresh context, disabled batch/cache, count actual SQL |
| Security breaks labs | Add after P0; test chain + CSRF path rules |
| Network/API key unavailable | No AI dependency in P0, offline after setup |
| Demo state drift | Explicit reset before each experiment |
| Port or tool mismatch | Inspect environment, record exact versions and commands |
| Time runs out | Freeze features, cut P1/P2, prioritize rehearsal |

## 6. Delivery report template (agent fills with evidence)
- Implemented modules / omitted modules and reason:
- Exact Java, Maven, Spring Boot, Node, npm versions:
- Build/test commands executed and actual exit status:
- Test count / failures / skipped:
- Manual UI smoke performed (yes/no, steps):
- Observed transaction snapshots and SQL counts:
- Startup instructions verified (yes/no):
- Remaining blockers, assumptions, security limitations:
No claim of successful test or browser verification without actual execution.
