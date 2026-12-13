# YARDOS status snapshot (v1.2-fixes)

Captured 2026-12-12 after `start-demo.ps1 -Mode Demo -Also audit,notification,container-b` on the 8 GB demo laptop, code HEAD `64640c0`. This run starts **12 services** (Demo fleet plus audit, notification and the second container instance), so no check skips. AI runs through Groq's OpenAI-compatible API via the local proxy; model `openai/gpt-oss-120b`; mode `llm`. Tags: `v1.1-llm` (7b74dc6) unchanged, `v1.2-fixes` at this docs commit.

## Versions

| Component | Version |
| --- | --- |
| Java | OpenJDK 17.0.10 (IntelliJ JBR) |
| Maven | 3.9.x (IntelliJ bundled) |
| Spring Boot | 3.0.13 |
| Spring Cloud | 2022.0.0 |
| Spring Cloud Alibaba | 2022.0.0.0 |
| MySQL | 8.4.9 Community, `MySQL80` service on 3306 |
| Node | 20.18.1 |
| npm | 10.8.2 |
| Nacos | 2.3.0 standalone, 8848 |
| Vue | 3.4.x + Vite 5 |

## Feature status

| Area | Status | Evidence |
| --- | --- | --- |
| Auth, JWT, gateway routing | Done | login through 8081, 12 routes, 401 without token |
| Sign out / switch account | Fixed in v1.2 | scrim no longer covers the user menu; both stores cleared; verified in a browser (`b1a03fa`) |
| Container, driver, dispatch core flow | Done | `DO-20261212-091458-1001` crossed container 8080, driver 8084, billing 8087 |
| Load balancing | Done, verified | 12-service run registers 8080 and 8082; smoke checks `ports=8080, 8082` |
| Sentinel flow and degrade | Done | burst 11/12 blocked with 429; chaos fallback 503 |
| Circuit breaker | Done | CLOSED -> OPEN -> HALF_OPEN probe sequence (A9) |
| MySQL persistence | Done | 11 Nacos services / 12 instances, 10 schemas / 10 tables |
| Cache | Done | 12 reads, cold 180 ms, warm 0 ms, hit rate 0.917 |
| Billing | Done | charge `BC-20261212-091459-1001`, 632.00 CNY, void on cancel |
| Customs | Done | 11 declarations, HOLD and INSPECTION gates, clearance rule lives here |
| AI dispatcher | Done | mode `llm`, model `openai/gpt-oss-120b`, 6 tools, proposal + human confirm |
| Audit | Done | append-only events from dispatch, billing, customs, agent, notifications |
| i18n service | Done | 8 locales, 823 keys each, Caffeine cache, LLM translate with original-text fallback |
| Notifications | Done, verified | bell, unread count, mark-read, dispatch and customs-HOLD messages (`8091`) |
| Start modes | Done | Lite / Demo / Core, memory guard, `-Also audit,notification,container-b` |
| Bilingual README | Done | `check-readme.ps1` PASS, 10 + 10 sections |
| Adaptive smoke | Done | 43 checks, 0 failures, 0 skips in this run (`logs/smoke-last.log`) |
| Architecture map | Fixed in v1.2 | grey STOPPED vs red DOWN, shared-library row, fits 1440 px (`64640c0`) |
| D3 yard map | Not built | deferred |
| Part E1-E7 modules | Not built | deferred |
| Slides, demo script, Q&A | Not built | the user writes these outside the repo |

## Smoke result

`scripts\smoke-test.ps1` on the 12-service fleet: **43/43 passed**, **0 skipped**, **0 failed** (`logs/smoke-last.log`). The six checks that skipped in the v1.1 Demo+audit run now execute and pass:

- Two container instances registered -> `count=2`
- Container load balancing -> `ports=8080, 8082`
- Notifications store message code and params -> 4 operator notifications
- Notifications render in the request language -> Bengali rendering
- Customs HOLD notifies the supervisor -> `NOTIFICATION_CUSTOMS_HOLD`
- Unread bell count and mark read -> unread 4 -> 3

Executed checks, in run order:

1. Gateway rejects missing token
2. OPTIONS pre-flight allowed
3. CORS allows Accept-Language
4. Locales fully translated (823 keys x 8 locales, 0 raw-text candidates)
5. Yard-paint design tokens present
6. Sign out clears both stores and scrim stays under top bar
7. Login issues JWT
8. Dashboard aggregation
9. Two container instances registered
10. Container load balancing
11. Caffeine probe above 0.9 hit rate
12. Reset demo dataset
13. Customs declarations visible
14. Customs HOLD is rejected
15. Yard clearance rule moved to customs
16. Dispatch closed loop
17. Billing charges the dispatch
18. Cancel compensates both services
19. Cancel voids the charge
20. Concurrent dispatch: one winner
21. Loser driver is compensated
22. Double dispatch is rejected
23. Unavailable driver is rejected
24. Mid-flow failure compensates driver
25. Sentinel blocks burst
26. Chaos triggers fallback 503
27. Nacos config hot refresh
28. Agent health reports mode, model and keyPresent
29. Agent tools catalog
30. Agent chat returns a reply
31. Agent proposes dispatch
32. Agent confirm creates order
33. Audit trail records dispatch and billing
34. Audit accepts an append-only event
35. Audit stats aggregate events
36. i18n templates render in Chinese
37. i18n messages cover all eight locales
38. i18n translate returns changed or original text
39. i18n translate caches repeated text
40. Notifications store message code and params
41. Notifications render in the request language
42. Customs HOLD notifies the supervisor
43. Unread bell count and mark read

## Measured numbers

- Dashboard aggregation: **464 ms**; dispatch closed loop: **2079 ms** (`DO-20261212-091458-1001`) - measured immediately after startup, so slower than a warm run.
- Cache probe: cold **180 ms**, warm **0 ms**, hit rate **0.917** over 12 reads.
- Stack working set: **1285 MB across 12 JVMs** (`scripts\mem-report.ps1`); smallest JVMs are i18n (10 MB) and notification (2.5 MB).
- Nacos: **11 services**, **12 instances**, **12 gateway routes**. Two container instances (8080, 8082) register under one service name.
- MySQL: **10 schemas / 10 tables**. The notification schema has its table once the service runs.
- Architecture Map: 11 units, 11 declared services live, 12 instances, 12 routes, 10 tables; table width 853 px at a 1440 px viewport (no horizontal scroll, no page overflow).
- Sample order: `DO-20261212-091458-1001`; sample charge: `BC-20261212-091459-1001`, **632.00 CNY**, `PENDING` then `VOID` on cancel.
- AI proposal: `AP-20261212091510-501` (CMAU7654321 / DRV-1007, **572.50 CNY**) confirmed into `DO-20261212-091511-1003`.
- Agent: mode **llm**, model **openai/gpt-oss-120b**, key configured (value never returned), **6 tools**, max 5 steps, port 8089.
- Audit: **22 events** at smoke time; actions include `DISPATCH_CREATED`, `BILLING_CHARGED`, `AGENT_CHAT`, `AGENT_CONFIRMED`, `NOTIFICATION_CREATED`, `DISPATCH_CANCELLED`, `BILLING_VOIDED`.
- Sentinel burst: **11/12 blocked** with HTTP 429.

## Free-text agent probe (09:21)

Three free-text questions through `POST /api/agent/chat`, including one in Bengali. `GET /api/agent/health` reported `mode=llm`, `model=openai/gpt-oss-120b`, `keyPresent=true`, `maxSteps=5`; every reply carried `mode=llm`.

- "How many containers are in the yard and how many drivers are available right now?" -> correct yard summary (11 containers, 10 in yard, 7 drivers available) in 964 ms.
- "Which containers are on customs HOLD right now?" -> returned the yard summary instead of naming the held container; the deterministic smoke check for HOLD rejection still passes.
- "কোন কন্টেইনারগুলি কাস্টমস হোল্ডে আছে এবং কেন ডিসপ্যাচ করা যাবে না?" -> created proposal `AP-20261212092142-502` (HLXU3322110 / DRV-1001) instead of explaining the HOLD.

Intent grounding on free text is still weak; only the confirm path creates a dispatch order, and the proposal above stays `PROPOSED` until a human confirms. The deterministic agent checks (tools, proposal, confirm) pass.

## API surface

Gateway routes `/api/auth/**`, `/api/containers/**`, `/api/drivers/**`, `/api/dispatch/**`, `/api/billing/**`, `/api/customs/**`, `/api/agent/**`, `/api/audit/**`, `/api/i18n/**`, `/api/notifications/**`, plus dashboard, governance and system routes (12 route ids). The full endpoint list is in `README.md`.

## Security and switches

- JWT authentication is enforced by the gateway on every protected route; OPTIONS pre-flight is allowed.
- Endpoint-level **role authorization is not enforced**. Roles are stored on users and used to target notifications; any valid token can call any protected endpoint.
- Nacos pre-check switches exist: `yard.checks.customs.enabled` and `yard.checks.notifications.enabled` in `yard-dispatch-service.yaml`. Both default to `true`.
- The customs status chip exists on Operations; the graphical yard map does **not** exist; `GET /api/billing/estimate` exists.
- The LLM key is environment-only (`YARD_LLM_API_KEY`) and never returned; `GET /api/agent/health` exposes only mode, model, key-configured flag, max steps and port.
