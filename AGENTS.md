# AGENTS.md — SpringLab engineering contract

## Goal
Implement a local educational Spring Boot playground in one night. Read `docs/01-product.md` through `docs/05-acceptance-and-delivery.md` before editing. These are the source of truth. P0 > P1 > P2. If docs conflict, prioritize safety/local-only, real evidence, P0 acceptance, then visual style; report discrepancy instead of silently changing behavior.

## Working rules
- Inspect existing repository and installed Java/Node/Maven before scaffold. Preserve user files; do not wipe repository. Pin stable compatible versions and commit lockfile. No snapshots unless explicitly approved.
- Work in small vertical slices. First scaffold/health/seed, then transaction, JPA, REST, UI integration, full P0 verification. Only then P1. AI P2 optional. Maintain `IMPLEMENTATION_STATUS.md` with checklist, actual commands and blockers.
- Use Java 21, Spring Boot 3.5.x, Maven Wrapper, H2; React/Vite/TS/Tailwind. Package by feature, constructor injection, DTO, straightforward code. No microservices, Redis, cloud, arbitrary SQL, auto-fix AI, or unrequested services.
- Do not fake any result/metrics/trace. No frontend fallback that imitates successful DB writes. Expected result examples in docs are not live data. UI renders observed response. Mark incomplete pages Coming soon.
- Transaction: independent commits vs shared transaction, separate proxied beans, injected unchecked exception escapes proxy; fresh reads outside transaction, no self-invocation. JPA: fresh contexts, real StatementInspector, no global count contamination, same DTO result. See exact contracts in docs/03.
- Localhost only, demo profile explicit, fake data only. No secrets in source or logs. Expose health only. Restrict optional security experiment to GET routes; preserve P0 and avoid blanket CSRF disable. Do not add public tunnel. Do not send private data to AI.
- Test after each module. If command fails, inspect and fix; do not bypass failing test or claim success. If browser unavailable, report manual UI smoke unverified. Avoid destructive commands and dependency upgrades unrelated to task.
- Keep visible source excerpts synchronized with actual code. Comments explain WHY the educational mechanism works, not obvious syntax. Document compromises and limitations.

## Definition of Done
All P0 acceptance gates in docs/05, exact startup instructions, real backend integration, and repeatable five-minute demo. Report any unverified items, omitted modules, and version decisions. Do not expand scope at cost of stability.

## Kickoff prompt (copy into coding agent)
Read AGENTS.md and all specification files in docs/. Inspect the repository and environment. Create IMPLEMENTATION_STATUS.md with P0 milestones and exact dependency/version decisions. Implement SpringLab P0 in the order specified, using real Spring Boot APIs, H2 transactions and measured Hibernate SQL. Run build and integration tests after each module, repair failures, and connect the React UI to real endpoints. Do not implement P1 or P2 until P0 is verified. Do not fabricate outcomes, tests or metrics. Update README with exact startup instructions, verified results, known limitations and the demo script. Proceed with implementation now; make minimal documented choices when the specification permits them.
