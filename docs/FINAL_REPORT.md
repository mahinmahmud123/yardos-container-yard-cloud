# YARDOS final report

Course project delivered as a Spring Cloud microservice container-yard system with a Vue 3 control tower. This report records what exists, what was skipped, how to run it, and the real counts. Feature freeze is tagged `v1-final`; measured numbers come from the MySQL Core run in `docs/STATUS_SNAPSHOT.md` and the Demo release run in `logs/release-smoke.log`.

## What exists

### Runtime (11 Spring Boot services + 1 Vue console + 1 shared library)

| Module | Port | Status |
| --- | --- | --- |
| `yard-gate-service` (API gateway) | 8081 | Done - JWT filter, `lb://` routes, CORS/OPTIONS |
| `yard-auth-service` | 8085 | Done - login, JWT, current user, 3 demo roles |
| `yard-container-service` (2 instances) | 8080, 8082 | Done - inventory, eligibility, Caffeine probe |
| `yard-driver-service` | 8084 | Done - qualification, expiry, atomic claim |
| `yard-dispatch-service` | 8083 | Done - orchestrator, dashboard, Sentinel, breaker |
| `yard-billing-service` | 8087 | Done - charge, pay, void ledger |
| `yard-customs-service` | 8086 | Done - CLEARED/HOLD/INSPECTION, clearance rule |
| `yard-ai-agent-service` | 8089 | Done - chat, 6 tools, proposal + human confirm |
| `yard-audit-service` | 8088 | Done - append-only events + stats |
| `yard-i18n-service` | 8090 | Done - 8-locale templates, cache, translation |
| `yard-notification-service` | 8091 | Done - role notifications rendered via i18n |
| `yard-common` | - | Shared DTOs, `Result`, exceptions |

### Front-end (Vue 3 + Vite)

- Pages: Login, Operations, Governance Lab, Architecture Map, Billing, AI Dispatcher.
- Top bar: language switch (8 locales), notification bell with unread badge and dropdown, user chip.
- Governance Lab: Sentinel QPS, chaos/circuit-breaker demo, Caffeine cache probe, Nacos config publish, translate-a-sentence card, LLM provider test card.
- Architecture Map: C4-inspired topology, declared-vs-live KPI, stopped modules greyed out, dependency edges, database ownership.
- 8 locales, 819 keys each.

### Governance and cross-cutting features

- Gateway JWT enforcement; OPTIONS pre-flight allowed; `Accept-Language` allowed.
- OpenFeign + Spring Cloud LoadBalancer; container round-robin across two instances.
- Sentinel flow rules (HTTP 429) and a degrade fallback (HTTP 503) exercised by the smoke test.
- Caffeine cache with a probe above 0.9 hit rate.
- MySQL 8, one schema per stateful service, 10 tables.
- Nacos 2.3.0 registry and config with `@RefreshScope` hot refresh.
- Append-only audit trail written best-effort by dispatch, billing, customs, the agent and notifications.
- i18n service with Caffeine cache and an OpenAI-compatible translate path guarded by a no-key fallback.
- Role-targeted notifications stored as message code + params, rendered in the reader's language.
- AI dispatcher: Groq OpenAI-compatible LLM when `YARD_LLM_API_KEY` is set, rule-based fallback otherwise, fixed 6-tool whitelist, max 5 steps, never mutates data without confirmation.
- Start modes: Lite / Demo / Core with RAM/disk guards and low-memory JVM flags; optional Sentinel dashboard.

## Real counts (Measured)

- Smoke: **41/41** checks pass on MySQL Core (`logs/smoke-last.log`). The adaptive smoke in Demo mode skips the Core-only two-instance, load-balancing and notification checks. The v1.1 verification run (`-Mode Demo -Also audit`) passed **36/36** with 6 skips, 10 services / 10 instances, and 10 schemas / 9 tables.
- Services in Nacos: **11**; instances: **12**; gateway routes: **12**.
- MySQL: **10** schemas / **10** tables.
- i18n: 8 locales x **819** keys, `check-i18n` PASS, `find-raw-text` 0 candidates.
- Stack working set: **1175 MB** across 12 JVMs.
- Cache probe: 312 ms cold -> 0 ms warm, hit rate **0.917**.
- Dispatch closed loop: **4962 ms**; dashboard aggregation: 6331 ms.
- Sample order `DO-20261210-193521-1001`; charge **632.00 CNY**, `PENDING` -> `VOID`.

## What is skipped (see `docs/BLOCKERS.md`)

- No endpoint-level role authorization: any valid JWT may call any protected endpoint. Roles target notifications only.
- No TLS; demo accounts and a demo JWT default when `YARD_JWT_SECRET` is unset.
- Optional Part E modules (compliance, shift, weighbridge, maintenance, safety, report) and the graphical yard map (D3) are not built.
- The H2 profile exists as a fallback but is not the measured path.
- `scripts/check-design.ps1` does not exist; the smoke design-token check is the substitute.
- LLM translation and chat stay rule-based without `YARD_LLM_API_KEY`; the no-key fallback is intentional and tested.

## How to run

Prerequisites: JDK 17, Maven 3.x, Node 18+ (tested 20.18.1), MySQL 8, Nacos 2.3.0.

```powershell
# 1. Set database credentials (user-level env vars, never committed)
$env:YARD_DB_USER = 'yard_app'
$env:YARD_DB_PASSWORD = '<your-password>'

# 2. Start Nacos 2.3.0 on 8848 and MySQL on 3306, then:
.\start-demo.ps1 -Database mysql -Mode Core -ResetData

# 3. Verify
powershell -ExecutionPolicy Bypass -File scripts\smoke-test.ps1

# 4. Optional LLM (OpenAI-compatible), environment only
$env:YARD_LLM_API_KEY = '<key>'

# 5. Stop when idle (8 GB laptops)
.\stop-demo.ps1
```

Quality gates:

```powershell
node scripts\check-i18n.mjs
node scripts\find-raw-text.mjs
powershell -ExecutionPolicy Bypass -File scripts\check-readme.ps1
powershell -ExecutionPolicy Bypass -File scripts\release-check.ps1
```

## Release gate

`scripts\release-check.ps1` checks `.gitignore` coverage, scans tracked files for secrets, confirms docs and screenshots are present and committed, then (without `-SkipStack`) does a clean Demo-mode start with `-ResetData` and runs the adaptive smoke test. It exits non-zero on any failure.

Status on this 8 GB laptop: the static gate passes (`release-check.ps1 -SkipStack`). The authoritative application smoke is **41/41 on MySQL Core** (`logs/smoke-last.log`), which the adaptive smoke reproduces because Core starts every service. The Demo auto-run inside the gate was attempted three times: the first two were killed by the tool's 900 s/600 s wall-clock limits (the earlier `start-demo.ps1 | Out-Null` let the Vite child hold the pipe), and the third was correctly refused by the start script's own memory guard (`Only 0.9 GB free RAM; at least 1.2 GB is required`) after the desktop app and browser consumed the machine's RAM. That refusal is the guard working as designed, not an application defect. To run the Demo gate on a freer machine:

```powershell
.\stop-demo.ps1
powershell -ExecutionPolicy Bypass -File scripts\release-check.ps1
```

The final tag is `v1-final`.

## Session bug fixes

1. Smoke output mojibake was a PowerShell UTF-8 decode bug, fixed in `Invoke-Api`.
2. A stale jar caused a false failure, fixed by rebuilding the changed module.
3. The customs HOLD check sent a JSON body instead of `?status=`, fixed.
4. The notification bell showed "unavailable" because `client.js` lacked the notification methods, fixed.
