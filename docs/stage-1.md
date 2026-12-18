# 阶段一交付说明：账号、模拟校园认证与用户管理

> 日期：2026-12-19  
> 状态：已完成  
> 对应路线图：阶段 1 / 8  
> 关联文档：[README](../README.md) · [合规与演示边界](compliance.md)

## 1. 本阶段目标

阶段一不是“做一个登录页”，而是先把交易平台最底层、后续所有模块都会依赖的四件事做可靠：

1. **身份与登录态**：注册、登录、退出；Session Cookie；写接口 CSRF 防护；封禁账号立即失去访问能力。
2. **模拟校园认证**：学号 + 邮箱验证码的完整流程；学号不以明文保存；验证码只通过 HMAC 哈希校验；具备过期、重发、尝试次数和 IP 频率限制。
3. **隐私边界**：公开主页永远不返回邮箱、学号、联系方式和账号状态；联系方式目前只有本人可以读写。
4. **管理起点**：管理员可搜索用户、封禁/解封普通用户，操作写入审计日志，且不能修改自己或其他管理员。

本阶段刻意不实现商品、订单、积分、充值和提现。原因是这些模块要建立在可信账号与审计能力之上；先做它们会掩盖权限和状态边界的问题。

## 2. 验收结果

| 验收点 | 结果 | 证据 |
| --- | --- | --- |
| CSRF token 下发、无 token 写请求被拒 | 通过 | `StageOneIntegrationTest#csrfEndpointReturnsTokenAndCookieAndRejectsUnsafeRequestWithoutToken` |
| 注册/登录/资料/联系方式/公开主页隐私 | 通过 | `StageOneIntegrationTest#registerLoginProfileAndPublicPrivacyFlow` |
| 校园验证码错误→正确、重复学号被拒 | 通过 | `StageOneIntegrationTest#campusVerificationRejectsWrongCodeAndAcceptsCode` |
| 管理员查询、封禁/解封、审计、禁止自封、封禁后旧会话失效 | 通过 | `StageOneIntegrationTest#adminCanListAuditAndBanButCannotBanSelf` |
| 连续登录失败限流 | 通过 | `StageOneIntegrationTest#repeatedLoginFailuresAreThrottled` |
| 后端测试总数 | 6 个全部通过 | `Tests run: 6, Failures: 0, Errors: 0, Skipped: 0` |
| 前端构建、单端口启动、浏览器交互验收 | 通过 | 本次本地验收：26 项浏览器断言通过、0 page errors；截图见 `docs/screenshots/` |
| MySQL profile 实际连接 | 未验证 | 开发机未安装 Docker/MySQL；留到阶段 7 前验证 |

本次验证环境：Windows；JDK 21.0.11；Node.js 24.21.0 / npm 11.19.0；Chrome（Playwright 驱动）；Spring Boot 4.2.1；H2 2.5.252。本机默认 `java` 是 25.0.2，但构建和测试统一使用 JDK 21，命令通过 `JAVA_HOME` 指定。

常用验证命令：

```powershell
# 在 backend 目录下执行
.\mvnw.cmd test
```

> 注意：`mvnw.cmd` 必须在 `backend` 目录执行。在仓库根目录直接执行会因找不到 `pom.xml` 而失败。

## 3. 已实现范围

### 3.1 后端接口

| 方法 | 路径 | 访问控制 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/v1/auth/csrf` | 公开 | 返回 `headerName`、`cookieName`、`token`，并写入 `XSRF-TOKEN` Cookie |
| POST | `/api/v1/auth/register` | 公开 + CSRF | 注册，成功返回 201 和 `UserMe` |
| POST | `/api/v1/auth/login` | 公开 + CSRF | 登录，成功设置 Session Cookie 并返回 `UserMe` |
| POST | `/api/v1/auth/logout` | 公开 + CSRF | 清空 SecurityContext、失效 Session |
| GET | `/api/v1/auth/me` | 已登录 | 当前用户资料 |
| GET | `/api/v1/users/{id}` | 公开 | 公开主页；非 ACTIVE 用户返回 404 |
| PATCH | `/api/v1/users/me` | 已登录 + CSRF | 修改资料 |
| PUT | `/api/v1/users/me/contact` | 已登录 + CSRF | 修改联系方式 |
| POST | `/api/v1/campus/verification-codes` | 已登录 + CSRF | 发送模拟邮箱验证码（仅演示模式） |
| POST | `/api/v1/campus/verify` | 已登录 + CSRF | 提交验证码完成模拟校园认证 |
| GET | `/api/v1/admin/users` | ADMIN | 分页搜索用户，`page`、`size`、`keyword` |
| PATCH | `/api/v1/admin/users/{id}/status` | ADMIN + CSRF | 修改账号状态为 `ACTIVE`/`BANNED` |

另外：`/actuator/health` 为健康检查接口；`/login`、`/register`、`/profile`、`/campus-verify`、`/admin/users` 会转发到前端 `index.html`，支持 History 路由刷新。

### 3.2 响应与校验约定

- 成功统一返回 `{ "code": 0, "message": "ok", "data": ... }`；HTTP 状态码与错误 `code` 一致。
- 参数校验失败返回 400；冲突返回 409；未登录返回 401；无权限返回 403；触发限流返回 429；未预期错误返回 500 且不泄露堆栈。
- 分页结果为 `{ "items": [...], "page": 1, "size": 10, "total": 3 }`。
- 校验示例：邮箱最大 120；密码需同时包含字母与数字、长度 8–64、仅允许可见 ASCII 字符；昵称 2–20 个字符；学号 4–30 位字母/数字/连字符；验证码为 6 位数字。

### 3.3 请求/响应字段

```text
RegisterRequest        { email, password, nickname }
LoginRequest           { email, password }
UserMe                 { id, email, nickname, role, status, campusStatus,
                         studentIdMasked, school, major, grade, bio, creditScore,
                         contactWechat, contactQq, contactPhone, createdAt }
PublicUserProfile      { id, nickname, campusStatus, school, major, grade, bio,
                         creditScore, createdAt }
AdminUserView          { id, email, nickname, role, status, campusStatus,
                         studentIdMasked, school, creditScore, createdAt }
UpdateProfileRequest   { nickname, school?, major?, grade?, bio? }
UpdateContactRequest   { wechat?, qq?, phone? }
UpdateUserStatusRequest{ status }
VerificationCodeRequest{ studentId }
VerificationCodeResponse { verificationId, maskedStudentId, email, demoCode,
                         expiresAt, maxAttempts }
VerifyRequest          { verificationId, code }
```

`PublicUserProfile` 不包含邮箱、学号、联系方式、账号状态或角色；这是服务端 DTO 层面的排除，不是前端隐藏。

## 4. 关键设计

### 4.1 登录态：Session + CSRF

选择 `HttpSession` + Spring Security，而不是 JWT：

- 当前是单体同源应用，不需要跨客户端 API；Session Cookie 更容易撤销。
- 登录成功后建立新的 SecurityContext，调用 `HttpServletRequest.changeSessionId()` 防会话固定攻击，再通过 `SecurityContextRepository` 存入 Session。
- Session 默认 30 分钟过期；Cookie 设置 `HttpOnly`、`SameSite=Lax`，本地 `Secure=false`，HTTPS 部署时通过 `APP_COOKIE_SECURE=true` 开启。
- 关闭了默认表单登录、HTTP Basic、Spring 默认 logout，登录/退出由 JSON API 处理。

CSRF 使用 Spring Security 的 `CookieCsrfTokenRepository`：

- Cookie 名 `XSRF-TOKEN`，请求头名 `X-XSRF-TOKEN`；前端首次启动、登录前、写操作前通过 `/auth/csrf` 获取。
- CSRF Cookie 需要被前端 JavaScript 读取，因此不设 `HttpOnly`；Session Cookie 仍为 `HttpOnly`。
- 通过 MockMvc 验证：无 token 的 `POST /api/v1/auth/register` 返回 403；带 token 可以正常注册。

这里不对 CSRF token 的生成算法和细节做超出代码的承诺；实现以 `SecurityConfig` 和测试为准。

### 4.2 密码与登录限流

- 密码由 `BCryptPasswordEncoder` 哈希存储，不存明文，不在响应中返回。
- 登录失败统一返回 401“邮箱或密码错误，或账号不可用”，不区分邮箱不存在、密码错误和账号封禁，降低账号枚举风险。
- 同一邮箱失败次数达到 5 次后，后续登录请求在窗口期内直接返回 429。计数使用 Caffeine 内存缓存，按邮箱键，当前窗口为 15 分钟。
- 该限流是单实例内存实现；重启后清零，多实例部署不共享。生产化需要 Redis 或集中式限流（后续阶段）。

### 4.3 模拟校园认证

- 学号规范化：去除空格/连字符并转大写，经过带 pepper 的 HMAC-SHA256 后存入 `student_id_hash`，并保存首尾掩码（例如 `20****01`）。`student_id_hash` 在 `users` 表上唯一，避免一学号多账号。
- 验证码：6 位数字，使用安全随机数生成；数据库只保存 HMAC 哈希，哈希输入绑定“验证码 + 用户 + 学号哈希”，因此换学号后旧码不再匹配。
- 限制：有效期 10 分钟；最多 5 次尝试；同一用户 60 秒内不能重复发送；同一 IP 每小时最多 30 次；只允许一个有效/待处理请求。
- 失败尝试需要持久化：验证服务使用 `@Transactional(noRollbackFor = BizException.class)`，这样业务校验失败不会被事务回滚掉尝试次数。
- 状态流转：`UNVERIFIED → PENDING → VERIFIED`；验证失败记录为 `FAILED`，用户可重新发起；重复/已被他人使用的学号返回 409。
- **演示模式**：`app.demo-mode=true` 时，发送接口把 6 位验证码放在 `demoCode` 返回给页面；这不是真实邮件发送。`demo-mode=false` 时，发送验证码接口直接返回 503，因为当前尚未接入真实邮件/学校 SSO。

### 4.4 隐私边界

- 公开主页只返回展示字段（见 `PublicUserProfile`），不返回邮箱、学号、联系方式、账号状态或角色。
- 联系方式目前只有本人通过 `GET /auth/me` 可见；订单支付后的“向交易对方展示”规则尚未实现，会在订单阶段补上。
- 管理后台返回的是含邮箱、学号掩码、账号状态等字段的 `AdminUserView`，仅 ADMIN 可访问；页面和测试都验证了普通用户访问返回 403。
- 被封禁账号通过 `ActiveUserFilter` 每次请求回查状态；失效会话不仅依赖登录时的缓存 principal。
- 审计日志记录管理员、操作类型、目标、变更前后状态与时间；当前只在数据库层验证，后台查询页面属于阶段 5。

### 4.5 数据存储与迁移

- 本地默认 `local` profile：H2 文件库，URL 为 `jdbc:h2:file:./data/campusmarket;MODE=MySQL;...`；数据位于启动工作目录的 `data/` 下。在 `backend` 目录启动会生成 `backend/data/`。
- 测试 profile：H2 内存库 `jdbc:h2:mem:campusmarket-test;MODE=MySQL;...`，每次测试进程独立，不污染 local 数据。
- MySQL profile：`DB_URL`/`DB_USERNAME`/`DB_PASSWORD` 环境变量；`APP_SEED_DEMO_DATA` 控制是否创建演示账号，默认 false。**未在真实 MySQL 8.4 上验证。**
- 数据库结构由 Flyway 管理；本阶段 V1 建立 3 张表，DDL 见 `backend/src/main/resources/db/migration/V1__init_users_and_campus.sql`。

当前表结构要点：

| 表 | 关键列/约束 |
| --- | --- |
| `users` | `email` 唯一；`password_hash`；角色、状态、校园认证状态；`student_id_hash` 唯一；掩码、学校/专业/年级/简介、联系方式；`credit_score` 默认 100；创建/更新时间 |
| `campus_verification_requests` | 用户外键；学号哈希/掩码；验证码哈希；状态；尝试/最大尝试；过期时间；使用时间；请求 IP；创建时间；索引覆盖用户时间、IP 时间、学号哈希 |
| `admin_audit_logs` | 管理员外键；`action_type`；`target_type`/`target_id`；`detail`；创建时间；索引覆盖管理员时间、目标 |

### 4.6 前端

- 路由：`/` 首页、`/login`、`/register`、`/profile`、`/campus-verify`、`/admin/users`、`*` 404。
- 登录态 store 在应用初始化时先拉 CSRF，再请求 `/auth/me`；未登录时 `user=null`。登录/注册/退出前都先拉取新 CSRF token。
- 路由守卫：未初始化先 bootstrap；`requiresAuth` 跳登录并带 redirect；`requiresAdmin` 非管理员跳首页；`guestOnly` 已登录跳首页。
- Axios：`baseURL=/api/v1`、`withCredentials=true`；写请求从 `XSRF-TOKEN` Cookie 读值并写入 `X-XSRF-TOKEN` 头；解包统一响应，错误对象带 `status` 和响应体。
- 演示声明显示在所有页面顶部；登录页提供三种演示账号一键填充；管理页明确说明封禁是演示范围、会写审计日志。
- Vite 开发服务器 5173，`/api` 代理到 `localhost:8080`；生产构建输出到 `backend/src/main/resources/static`（该目录为构建产物，不纳入 Git）。

## 5. 测试与验收记录

### 5.1 后端自动化测试

测试类：

- `backend/src/test/java/com/campusmarket/StageOneIntegrationTest.java`
- `backend/src/test/java/com/campusmarket/CampusMarketApplicationTests.java`

集成测试用真实 MockMvc + `CookieCsrfTokenRepository` + Session，而不是绕过安全链直接调用 Controller。覆盖：

1. CSRF Cookie/Token 下发；无 token 写请求 403；Cookie 非 HttpOnly、token 长度合理。
2. 注册、重复邮箱 409、错误密码 401、登录成功、资料更新、联系方式更新、公开主页不泄漏隐私。
3. 模拟校园认证：错误验证码、正确验证码、重复学号 409、认证后状态更新。
4. 管理员：普通用户访问 403；分页搜索；封禁/解封；审计日志落库；管理员不能封禁自己；封禁后旧 Session 立即 401；封禁后再次登录 401。
5. 连续 5 次登录失败后，后续登录请求返回 429。

本阶段执行结果：6 个测试全部通过（含 1 个上下文加载测试）。

### 5.2 本地浏览器验收

开发期间使用一个临时 Playwright 脚本驱动本机 Chrome，验收后已删除，不纳入仓库：

- 管理员登录、搜索 bob、封禁/解封、当前管理员行不可操作。
- alice 登录、修改简介、保存联系方式、公开预览不出现邮箱/联系方式/原始学号、退出。
- bob 登录、发送并填入演示验证码、完成模拟认证、个人中心显示“已认证”。
- 新账号注册后跳转登录并回填邮箱，再登录进入个人中心。
- 结果：26 项断言通过，0 个 page error；每个新浏览器 context 首次探测 `/auth/me` 的未登录 401 会产生 4 条预期 console error。
- 生成并人工复核的截图：首页、登录页、管理员用户管理、个人中心、校园认证、演示验证码；修复过表格列溢出、按钮文字不可见、toast/fixed header 截图遮挡等问题。

### 5.3 构建与启动

- `npm.cmd install` 成功，生成 `package-lock.json`；`npm.cmd run build` 成功。
- `mvnw.cmd -q test` 成功；`mvnw.cmd -q -DskipTests package` 生成可运行 jar。
- 单端口方式启动 jar 后，`/`、`/login`、`/profile` 返回 SPA 页面，`/actuator/health` 与 `/api/v1/auth/csrf` 返回 200，管理员登录和用户列表接口均已查看验证。
- 已知警告：H2 2.5.252 高于 Flyway 验证过的 2.3.232（测试与迁移通过）；构建有主 JS chunk > 500 kB 警告；控制台中文日志在 GBK PowerShell 下可能显示乱码。

## 6. 已知限制（阶段一）

- 只有阶段一功能，商品/订单/积分/充值/提现/评价/举报等功能尚未实现。
- 校园认证为模拟实现，验证码在演示模式下直接返回给页面；未接入真实邮件、学校 SSO 或学籍核验。
- 信用分字段默认 100，但信用分计算和举报风控尚未实现。
- 联系方式的“订单支付后向交易对方展示”尚未实现。
- `mysql` profile 未在真实 MySQL 上验证；开发机没有 Docker/MySQL。
- Session、登录限流均为进程内状态，不能直接横向扩展；生产化需 Redis 或粘性会话方案。
- 注册接口暂无图形验证码/邮箱验证；公开部署需要额外的防刷与真实身份核验。
- 未实现找回/修改密码、邮箱注册验证；没有 CI、Dockerfile、真实部署和备份。
- 管理后台只有用户管理页；审计日志目前只有数据库记录和测试，没有查询页面。
- H2 是本地演示数据库，不适合作为真实业务存储。
- 前端未使用 TypeScript；Element Plus 全量引入，后续可拆包优化。

## 7. 下一阶段

阶段二计划：分类、商品、图片上传与存储、搜索、详情、上下架、编辑删除、管理员商品审核，以及相应测试和页面。它会复用本阶段的登录用户、`/users/me` 和隐私/权限基础设施；在实现前会先更新本阶段文档中的接口/数据边界，并按同样的“先设计—再代码—再验证”方式推进。

部署与完整文档仍在路线图阶段 6–7；阶段 7 前必须完成 MySQL profile 验证、环境变量注入、演示数据关闭、HTTPS Cookie 配置、资料/截图整理和免费部署方案复核。

## 8. 版本与时效性

- 本次实测版本：Java 21.0.11、Spring Boot 4.2.1、Spring Security 7.2.1、MyBatis-Plus 3.5.19、H2 2.5.252、Vue 3.5.48、Vite 8.4.4、Element Plus 2.14.10、Pinia 4.1.1、Vue Router 5.7.6、Axios 1.22.0、Node.js 24.21.0。
- Spring Boot 4.x 与旧 starter 教程可能不兼容；版本升级前应重新核对官方支持矩阵。
- 免费部署额度、数据库有效期、休眠策略、ICP 备案和资金合规要求可能随时间变化；这些在阶段 7 和真实上线前必须重新确认。
- 详细合规边界与参考链接见 [compliance.md](compliance.md)。该项目仅用于学习与求职展示，不构成任何法律意见。
