# YARDOS — Container Yard Dispatch & Logistics Control Tower

**Mahin Mahamoth, student number 231091015, course Architecture-Based Software Development.**

A Spring Cloud microservice system with a Vue 3 operations console. It covers
gate-in, yard inventory, driver qualification, dispatch orchestration with
compensation, customs clearance, billing, an append-only audit trail,
notifications, an AI dispatcher, six UI languages, and the governance layer
(gateway JWT, OpenFeign, load balancing, Sentinel, Caffeine, Nacos).

## Overview

The system is a teaching project that demonstrates the complete closed loop of a
container-yard dispatch: customs eligibility, driver qualification, container
eligibility, atomic capacity claim, container gate-out, billing charge, local
order persistence, and compensation when any later step fails. Every remote call
goes through the gateway or a Feign client registered in Nacos, and every
failure is mapped to a stable error code that the SPA translates into the
operator's language.

## Repository layout

```text
yardos-container-yard-cloud/
├─ backend/                 Spring Cloud Maven reactor
│  ├─ pom.xml
│  ├─ yard-common/          shared DTOs, Result, JWT, statuses
│  ├─ yard-gate-service/    Spring Cloud Gateway + JWT global filter
│  ├─ yard-auth-service/    login, JWT issuing, current user
│  ├─ yard-container-service/ yard inventory, gate-in/out, optimistic lock
│  ├─ yard-driver-service/  driver pool and qualification
│  ├─ yard-dispatch-service/ orchestrator, dashboard, Sentinel rules
│  ├─ yard-customs-service/ customs declarations and HOLD/INSPECTION checks
│  ├─ yard-billing-service/ charges, payment, refund, void
│  ├─ yard-audit-service/   append-only audit trail
│  ├─ yard-ai-agent-service/ LLM planner + tool calls + proposal
│  ├─ yard-i18n-service/    translation service and demo languages
│  └─ yard-notification-service/ in-app notifications
├─ frontend/                Vue 3 + Vite control tower (port 5173)
├─ sql/                     ten schemas and per-service schema/seed files
├─ scripts/                 start/stop, smoke test, checks, export
├─ docs/                    design, status, report, screenshots
├─ start-demo.ps1           convenience wrapper for scripts/start-demo.ps1
├─ stop-demo.ps1            convenience wrapper for scripts/stop-demo.ps1
└─ README.md
```

## Prerequisites

The versions below are the ones this project was built and verified with.
Install 64-bit builds on Windows 10/11.

| Tool | Version used | Notes |
| --- | --- | --- |
| JDK | 17 (Temurin/IntelliJ JBR 17) | `JAVA_HOME` must point at the JDK folder |
| Maven | 3.9.x | `mvn` on PATH or `MAVEN_HOME` set |
| Node.js | 20.18.1 LTS | `node` and `npm` on PATH (`NODE_HOME` also accepted) |
| MySQL | 8.4 (service `MySQL80`) | override the service name with `YARD_MYSQL_SERVICE` |
| Nacos | 2.3.0 standalone | download from <https://github.com/alibaba/nacos/releases>, set `YARD_NACOS_HOME` |
| Browser | current Edge/Chrome | desktop width 1440 px |

Nacos download: the `nacos-server-2.3.0.zip` release asset, extracted so that
`%YARD_NACOS_HOME%\bin\startup.cmd` exists. The start script launches it in
standalone mode for you.

## First run

1. Create the databases and the application user (change `CHANGE_ME` first):

   ```powershell
   mysql -u root -p < sql\00-create-databases.sql
   ```

2. Set the environment variables (placeholders are in `.env.example`):

   ```powershell
   setx YARD_DB_USER yard_app
   setx YARD_DB_PASSWORD "<your password>"
   setx YARD_NACOS_HOME "C:\tools\nacos"
   ```

   Open a new terminal after `setx`.

3. Start Nacos, or let the start script do it:

   ```powershell
   .\scripts\start-demo.ps1 -Mode Lite
   ```

   The script builds the reactor when jars are missing, starts Nacos, seeds the
   Nacos dataIds, starts the services in dependency order, waits for actuator
   health, and finally starts Vite.

4. Open <http://127.0.0.1:5173>. The demo accounts are **demo-only**:
   `operator` / `yard123`, `supervisor` / `yard123`, `admin` / `admin123`.
   They are seeded for the classroom and must never be used in production.

5. Stop everything with `.\scripts\stop-demo.ps1` (add `-KeepNacos` to keep
   Nacos running).

## Services and ports

| Service | Port | Responsibility |
| --- | --- | --- |
| yard-gate-service | 8081 | gateway, JWT validation, identity headers, CORS |
| yard-auth-service | 8085 | login, JWT issuing, current user |
| yard-container-service | 8080, 8082 | yard inventory, two instances for load balancing |
| yard-driver-service | 8084 | driver pool, qualification, load limit |
| yard-dispatch-service | 8083 | orchestration, dashboard, Sentinel rules |
| yard-customs-service | 8086 | declarations, HOLD/INSPECTION checks |
| yard-billing-service | 8087 | charge, pay, refund, void |
| yard-audit-service | 8088 | append-only audit events |
| yard-ai-agent-service | 8089 | planner, tools, dispatch proposal |
| yard-i18n-service | 8090 | locale service and translation demo |
| yard-notification-service | 8091 | in-app notifications |
| Vue control tower | 5173 | operator UI |
| Nacos | 8848 | discovery and configuration |
| MySQL | 3306 | ten `yard_*` schemas |

The browser talks to **8081** only; the gateway routes by service name.

## Start modes and memory

| Mode | Services | Approximate RAM |
| --- | --- | --- |
| `Lite` | gateway, auth, container:8080, driver, dispatch, billing | ~1.6 GB |
| `Demo` | Lite + customs, AI agent, i18n | ~2.4 GB |
| `Core` | everything, including container:8082, audit, notifications | ~3.2 GB |

Core is heavy on an 8 GB laptop: close the browser's extra tabs and run
`.\scripts\mem-report.ps1` first. The start script refuses to run below 1.2 GB
free RAM and 5 GB free disk. Use `-SkipFrontend` for API-only smoke runs and
`-Also audit` to add one service to a smaller mode.

## AI planner key

The dispatcher works without a key in rule-based mode. To enable the LLM
planner, set `YARD_LLM_API_KEY`, and optionally `YARD_LLM_BASE_URL` and
`YARD_LLM_MODEL` (defaults: Groq-compatible endpoint and `openai/gpt-oss-120b`).
Check connectivity without printing the key:

```powershell
.\scripts\llm-test.ps1
```

## Smoke test and checks

```powershell
.\scripts\smoke-test.ps1              # full API smoke test through the gateway
.\scripts\demo-check.ps1              # read-only pre-flight check
.\scripts\check-readme.ps1            # bilingual README gate
node .\scripts\check-i18n.mjs         # locale completeness
.\scripts\check-design.ps1            # design tokens and fonts
.\scripts\release-check.ps1 -SkipStack
```

The smoke test covers authentication, CORS, dashboard aggregation, load
balancing, Caffeine cache, the full dispatch loop, compensation on cancel, the
optimistic-lock race, rate limiting (429), the fallback (503), Nacos hot
refresh, billing, i18n completeness and the design tokens.

## Troubleshooting

- **Java not found**: install JDK 17 and set `JAVA_HOME`; the scripts no longer
  use an IDE-bundled runtime.
- **Maven not found**: install Maven 3.9 or set `MAVEN_HOME`.
- **Nacos not found**: set `YARD_NACOS_HOME` to the folder containing
  `bin\startup.cmd`; Nacos 2.3.0 standalone needs about 300 MB.
- **MySQL refused**: start the `MySQL80` service, or set
  `YARD_MYSQL_SERVICE`; if you use a portable server, set `YARD_MYSQL_HOME`.
- **Port already in use**: run `.\scripts\stop-demo.ps1`, then retry.
- **401 from the UI**: the JWT expired; sign in again.
- **503 on dispatch**: Sentinel fallback is active; check the dispatch log.
- **AI replies in rule mode**: `YARD_LLM_API_KEY` is unset or the endpoint is
  unreachable; the system still answers deterministically.

## Screenshots

Login (Chinese UI), operations dashboard after a dispatch, governance console and
the architecture map:

![Login in Chinese](docs/screens/login-zh.png)

![Operations after dispatch](docs/screens/operations-after-dispatch.png)

![Governance console](docs/screens/governance.png)

![Architecture map](docs/screens/architecture.png)

## Known limitations

- This is a course project, not a production deployment: no TLS, no secrets
  manager, and the demo accounts and passwords are fixed for the classroom.
- The audit trail and notifications are per-service and best-effort; a message
  broker is out of scope.
- The LLM planner is optional and may be unavailable; rule-based answers are
  the guaranteed path.
- The runtime was verified on one 8 GB Windows laptop; Core mode needs the
  machine mostly to itself.
- H2 is used only by the optimistic-lock test; the demo runtime uses MySQL 8.4.

## Credits and AI assistance

Author: **Mahin Mahamoth, student number 231091015**, course
**Architecture-Based Software Development**. The code was written with AI coding
assistance and reviewed, tested and accepted by the author, who is responsible
for every line in this repository.

# 中文版 (Chinese Version)

**Mahin Mahamoth，学号 231091015，课程：基于架构的软件开发。**

一个基于 Spring Cloud 微服务与 Vue 3 操作台的集装箱堆场调度与物流管理系统。
功能包括进场、堆场库存、司机资质、带补偿的调度编排、海关放行、计费、只增审计、
通知、AI 调度助手、六种界面语言，以及治理层（网关 JWT、OpenFeign、负载均衡、
Sentinel、Caffeine、Nacos）。

## 概述

本项目是一个教学项目，演示集装箱堆场调度的完整闭环：海关放行校验、司机资质、
箱体适运校验、原子运力占用、箱体出场、计费、本地订单落库，以及后续步骤失败时的
补偿。所有远程调用都经过网关或注册在 Nacos 中的 Feign 客户端，所有失败都会映射
为稳定错误码，由前端翻译成操作员语言。

## 仓库结构

```text
yardos-container-yard-cloud/
├─ backend/                 Spring Cloud Maven 多模块工程
│  ├─ pom.xml
│  ├─ yard-common/          公共 DTO、Result、JWT、状态常量
│  ├─ yard-gate-service/    Spring Cloud Gateway 与 JWT 全局过滤器
│  ├─ yard-auth-service/    登录、签发 JWT、当前用户
│  ├─ yard-container-service/ 堆场库存、进出场、乐观锁
│  ├─ yard-driver-service/  司机池与资质
│  ├─ yard-dispatch-service/ 调度编排、看板、Sentinel 规则
│  ├─ yard-customs-service/ 报关单与 HOLD/INSPECTION 校验
│  ├─ yard-billing-service/ 费用、支付、退款、作废
│  ├─ yard-audit-service/   只增审计流水
│  ├─ yard-ai-agent-service/ 大模型规划 + 工具调用 + 建议单
│  ├─ yard-i18n-service/    翻译服务与演示语言
│  └─ yard-notification-service/ 站内通知
├─ frontend/                Vue 3 + Vite 操作台（端口 5173）
├─ sql/                     十个库与各服务的建表/种子脚本
├─ scripts/                 启动/停止、冒烟测试、检查、导出脚本
├─ docs/                    设计、状态、报告、截图
├─ start-demo.ps1           便捷入口，转发到 scripts/start-demo.ps1
├─ stop-demo.ps1            便捷入口，转发到 scripts/stop-demo.ps1
└─ README.md
```

## 环境要求

下表是项目实际构建与验证使用的版本，请安装 64 位 Windows 10/11 版本。

| 工具 | 使用版本 | 说明 |
| --- | --- | --- |
| JDK | 17（Temurin 或 IntelliJ JBR 17） | `JAVA_HOME` 必须指向 JDK 目录 |
| Maven | 3.9.x | `mvn` 在 PATH 中或设置 `MAVEN_HOME` |
| Node.js | 20.18.1 LTS | `node` 与 `npm` 在 PATH 中（也支持 `NODE_HOME`） |
| MySQL | 8.4（服务名 `MySQL80`） | 可用 `YARD_MYSQL_SERVICE` 覆盖服务名 |
| Nacos | 2.3.0 单机版 | 从 <https://github.com/alibaba/nacos/releases> 下载，设置 `YARD_NACOS_HOME` |
| 浏览器 | 最新 Edge/Chrome | 桌面宽度 1440 px |

## 首次运行

1. 创建数据库与应用用户（先修改 `CHANGE_ME`）：

   ```powershell
   mysql -u root -p < sql\00-create-databases.sql
   ```

2. 设置环境变量（占位符见 `.env.example`）：

   ```powershell
   setx YARD_DB_USER yard_app
   setx YARD_DB_PASSWORD "<你的密码>"
   setx YARD_NACOS_HOME "C:\tools\nacos"
   ```

   执行 `setx` 后需要打开新的终端。

3. 启动 Nacos，或交给启动脚本：

   ```powershell
   .\scripts\start-demo.ps1 -Mode Lite
   ```

   脚本会在缺少 jar 时构建工程，启动 Nacos，写入 Nacos 配置，按依赖顺序启动
   各服务，等待 actuator 健康检查，最后启动 Vite。

4. 打开 <http://127.0.0.1:5173>。演示账号仅供课堂演示（demo-only）：
   `operator` / `yard123`、`supervisor` / `yard123`、`admin` / `admin123`。
   这些账号仅用于教学，切勿用于生产环境。

5. 使用 `.\scripts\stop-demo.ps1` 停止全部进程（加 `-KeepNacos` 可保留 Nacos）。

## 服务与端口

| 服务 | 端口 | 职责 |
| --- | --- | --- |
| yard-gate-service | 8081 | 网关、JWT 校验、身份头、CORS |
| yard-auth-service | 8085 | 登录、签发 JWT、当前用户 |
| yard-container-service | 8080、8082 | 堆场库存，双实例用于负载均衡 |
| yard-driver-service | 8084 | 司机池、资质、载重上限 |
| yard-dispatch-service | 8083 | 调度编排、看板、Sentinel 规则 |
| yard-customs-service | 8086 | 报关单、HOLD/INSPECTION 校验 |
| yard-billing-service | 8087 | 计费、支付、退款、作废 |
| yard-audit-service | 8088 | 只增审计事件 |
| yard-ai-agent-service | 8089 | 规划器、工具、调度建议 |
| yard-i18n-service | 8090 | 语言服务与翻译演示 |
| yard-notification-service | 8091 | 站内通知 |
| Vue 操作台 | 5173 | 操作员界面 |
| Nacos | 8848 | 注册与配置中心 |
| MySQL | 3306 | 十个 `yard_*` 数据库 |

浏览器只访问 **8081**，由网关按服务名转发。

## 启动模式与内存

| 模式 | 服务 | 大约内存 |
| --- | --- | --- |
| `Lite` | 网关、认证、容器:8080、司机、调度、计费 | 约 1.6 GB |
| `Demo` | Lite + 海关、AI 助手、国际化 | 约 2.4 GB |
| `Core` | 全部服务，含容器:8082、审计、通知 | 约 3.2 GB |

在 8 GB 笔记本上 Core 模式较重：先关闭浏览器多余标签，并运行
`.\scripts\mem-report.ps1`。启动脚本在可用内存低于 1.2 GB 或磁盘低于 5 GB 时
会拒绝启动。仅做接口冒烟测试可用 `-SkipFrontend`，用 `-Also audit` 可在小模式下
追加单个服务。

## AI 助手密钥

调度助手在没有密钥时使用规则模式。要启用大模型规划，请设置
`YARD_LLM_API_KEY`，可选设置 `YARD_LLM_BASE_URL` 与 `YARD_LLM_MODEL`
（默认使用 Groq 兼容端点与 `openai/gpt-oss-120b`）。可用以下命令检查连通性，
脚本不会打印密钥：

```powershell
.\scripts\llm-test.ps1
```

## 冒烟测试与检查

```powershell
.\scripts\smoke-test.ps1              # 通过网关的完整接口冒烟测试
.\scripts\demo-check.ps1              # 只读启动前检查
.\scripts\check-readme.ps1            # 双语 README 校验
node .\scripts\check-i18n.mjs         # 语言包完整性
.\scripts\check-design.ps1            # 设计令牌与字体
.\scripts\release-check.ps1 -SkipStack
```

冒烟测试覆盖认证、CORS、看板聚合、负载均衡、Caffeine 缓存、完整调度闭环、
取消补偿、乐观锁竞争、限流（429）、降级（503）、Nacos 热刷新、计费、
国际化完整性与设计令牌。

## 排查

- **找不到 Java**：安装 JDK 17 并设置 `JAVA_HOME`；脚本不再依赖 IDE 自带运行时。
- **找不到 Maven**：安装 Maven 3.9 或设置 `MAVEN_HOME`。
- **找不到 Nacos**：把 `YARD_NACOS_HOME` 指向包含 `bin\startup.cmd` 的目录；
  Nacos 2.3.0 单机版约需 300 MB 内存。
- **MySQL 连接失败**：启动 `MySQL80` 服务，或设置 `YARD_MYSQL_SERVICE`；
  使用便携版时设置 `YARD_MYSQL_HOME`。
- **端口被占用**：先运行 `.\scripts\stop-demo.ps1` 再重试。
- **界面返回 401**：JWT 过期，请重新登录。
- **调度返回 503**：Sentinel 降级生效，请查看调度服务日志。
- **AI 只返回规则结果**：未设置 `YARD_LLM_API_KEY` 或端点不可达；系统仍可确定性回答。

## 截图

中文登录页、调度后的运营看板、治理控制台与架构图：

![中文登录页](docs/screens/login-zh.png)

![调度后的运营看板](docs/screens/operations-after-dispatch.png)

![治理控制台](docs/screens/governance.png)

![架构图](docs/screens/architecture.png)

## 已知限制

- 这是课程项目而非生产部署：没有 TLS、没有密钥管理服务，演示账号与密码为课堂固定值。
- 审计与通知按服务保存且为尽力而为，未引入消息中间件。
- 大模型规划为可选项，可能不可用；规则回答是保底路径。
- 运行时仅在 8 GB Windows 笔记本上验证；Core 模式几乎需要独占机器。
- H2 仅用于乐观锁单元测试，演示运行时使用 MySQL 8.4。

## 致谢与 AI 辅助说明

作者：**Mahin Mahamoth，学号 231091015**，课程 **基于架构的软件开发**。
代码在 AI 编程助手辅助下完成，并由作者逐行审阅、测试与确认，作者对仓库中的
全部代码负责。
