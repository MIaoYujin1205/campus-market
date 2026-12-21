# 阶段三交付说明：复式积分账本与模拟充提审核

> 日期：2026-12-19<br>
> 状态：已完成（本仓库当前版本）<br>
> 对应路线图：阶段 3 / 8<br>
> 关联文档：[README](../README.md) · [阶段二交付说明](stage-2.md) · [合规与演示边界](compliance.md)

## 1. 本阶段目标

阶段三在商品与账号体系之上补上积分主线，目标不是做真实钱包，而是把“余额变化为什么可信”做成可讲解、可测试、可演示的后端作品：

1. **复式记账**：账户、交易头、每个账户的分录分离；每笔交易分录金额之和必须为 0，更新余额时保留变动后余额。
2. **账户与额度分层**：可用积分、冻结积分、托管积分、发行账户分桶；充值积分进入可用积分但不能提现，可提现额度只来自已结算的模拟销售所得。
3. **模拟充值**：用户提交申请后为 PENDING，不直接加余额；管理员通过后记一笔 `RECHARGE`，把模拟积分从发行账户记入用户可用账户；驳回必须填写原因。
4. **模拟提现**：用户申请时校验可提现额度并冻结 AVAILABLE → FROZEN；管理员通过后记 `WITHDRAW_SETTLE`（模拟提现完成），驳回后记 `WITHDRAW_UNFREEZE`（解冻回可用账户）。
5. **后台审核**：充值和提现分两个标签审核，支持状态、用户关键词、分页；管理员不能审核自己的申请；审核写审计日志；重复审核不会二次记账。
6. **幂等与边界**：交易有唯一幂等键；请求可选 `clientRequestId`；每类待审申请最多 5 条；所有充提接口只在演示模式开放。
7. **前端与可验证性**：积分账户页展示余额、可提现额度、申请、审核原因和带本人分录的完整流水；后台积分审核页支持通过/驳回和驳回原因对话框。

本阶段**没有**订单、真实支付通道、真实银行/第三方支付账户、真实积分发行、卖家结算或用户间转账；也不提供任何规避支付/金融监管的路径。真实上线所需条件见 [compliance.md](compliance.md)。

## 2. 验收结果

| 验收点 | 结果 | 证据 |
| --- | --- | --- |
| 账号积分账户与演示种子 | 通过 | `StageThreeIntegrationTest#newUserStartsEmptyAndSeededDemoLedgerIsBalanced` |
| 模拟充值待审不加余额、管理员通过后入账且不可提现 | 通过 | `StageThreeIntegrationTest#rechargeIsCreditedOnlyAfterAdminApprovalAndNotWithdrawable` |
| 提现冻结 → 驳回解冻 → 再申请并通过结算 | 通过 | `StageThreeIntegrationTest#withdrawalFreezesThenRejectUnfreezesAndApprovalSettles` |
| 审核幂等、权限与管理员自审防护 | 通过 | `StageThreeIntegrationTest#rechargeReviewIdempotencyPermissionsAndSelfReviewAreEnforced` |
| 提现幂等、额度限制、金额校验、待审上限 | 通过 | `StageThreeIntegrationTest#withdrawalIdempotencyQuotaAndPendingLimitAreEnforced` |
| 全量后端测试 | 16 个全部通过 | `Tests run: 16, Failures: 0, Errors: 0, Skipped: 0`（上下文 1 + 阶段一 5 + 阶段二 5 + 阶段三 5） |
| 阶段三本地浏览器验收 | 通过 | 临时 Playwright 脚本 62 项断言通过；pageErrors=0；意外 console error=0；4 条预期 401 来自首次 `/auth/me` 探测 |
| 前端构建 | 通过 | 1677 modules；主 JS 约 1.20 MB（gzip 约 385 kB）；存在 >500 kB chunk 警告 |
| MySQL 8.4 profile 实际连接 | 未验证 | 本机没有 Docker/MySQL；阶段 7 前验证 |

本地验证环境：Windows；JDK 21.0.11；Node.js 24.21.0；Spring Boot 4.2.1；Spring Security 7.2.1；MyBatis-Plus 3.5.19；H2 2.5.252；Flyway 2.3.232；Vue 3.5.48；Vite 8.4.4；测试用 Chrome。`local` profile 在 H2 文件库上应用 V1+V2+V3，演示种子由 `DemoDataInitializer` 初始化。

常用验证命令：

```powershell
# 在 backend 目录下执行（JAVA_HOME 指向 JDK 21）
.\mvnw.cmd test

# 在 frontend 目录下执行
npm.cmd run build
```

> 说明：`mvnw.cmd` 要在 `backend` 目录中运行；Windows PowerShell 上用 `npm.cmd` 避免执行策略问题。测试使用 `test` profile 的 H2 内存库，不改动 `local` 的 H2 文件库。

### 2.1 阶段三浏览器验收流程

临时脚本在干净的 `local` 数据上用真实 Chrome 执行以下流程（脚本与验收日志未提交到仓库）：

1. 匿名访问 `/points`，重定向登录并保留 `redirect=/points`。
2. alice 登录：初始 `available=200, frozen=0, withdrawable=200, settledIncome=200`。
3. alice 提交 100 积分模拟充值：`pendingRecharge=100`，可用积分仍为 200。
4. admin 登录 `/admin/points`，在默认的充值审核标签通过该申请；alice 的 `available=300, withdrawable=200`（充值未增加可提现额度）。
5. alice 申请提现 50：`available=250, frozen=50, withdrawable=150`；admin 在提现标签驳回并验证空原因被拦截，驳回原因在管理端和用户端可见；alice 恢复 `300/0/200`。
6. alice 再申请提现 30：`270/30/170`；admin 通过后 `270/0/170`，`settledIncome` 仍为 200，流水出现 `WITHDRAW_SETTLE`。
7. alice 提交充值 50，admin 驳回；alice 余额仍为 270，用户端显示驳回原因；再提交 25 充值保持待审核。
8. 最终 alice 有 6 条积分交易（演示销售结算、充值到账、提现冻结/解冻/结算等），另有 3 条充值申请（25 PENDING、50 REJECTED、100 APPROVED）和 2 条提现申请（30 APPROVED、50 REJECTED）。
9. 额外的 1024px 宽度检查：管理员积分审核页与积分账户页无横向页面溢出，8 项主导航保持在 header 内。

脚本假定 alice 的初始演示种子未被改动；重新验收前应先删除 local 数据目录并重启服务，让演示种子重新生成。

### 2.2 截图

阶段三截图位于 [docs/screenshots/](../docs/screenshots/)：

| 截图 | 内容 |
| --- | --- |
| `stage3-home.png` | 阶段三首页：进度 3/5、积分功能卡与验证路径 |
| `stage3-points.png` | 积分账户：摘要、模拟充值/提现、申请列表与复式流水 |
| `stage3-admin-points.png` | 积分审核：充值/提现审核标签、状态与驳回原因 |
| `stage3-admin-reject.png` | 驳回模拟充值申请对话框：原因必填 |

截图来自本地 `local` profile；`stage3-points.png` 中的余额、申请和流水是浏览器验收产生的演示数据，不对应真实交易或资金。

## 3. 接口

接口前缀 `/api/v1`；统一响应 `{ code, message, data }`，分页 `{ items, page, size, total }`。错误时 HTTP 状态码与响应 `code` 一致。所有 `/points/**` 需要登录，`/admin/points/**` 额外需要 ROLE_ADMIN；写接口需要 CSRF。

| 方法 | 路径 | 访问控制 | 说明 |
| --- | --- | --- | --- |
| GET | `/points/me` | 已登录 | 返回积分摘要 `PointsSummaryView` |
| GET | `/points/transactions` | 已登录 | 按交易分页；默认 `page=1,size=12`；`entries` 只包含当前用户账户的分录 |
| GET | `/points/recharges` | 已登录 | 我的充值申请，默认 `page=1,size=10` |
| POST | `/points/recharges` | 已登录 + CSRF | 创建模拟充值申请，201，返回 PENDING 申请；不增加余额 |
| GET | `/points/withdrawals` | 已登录 | 我的提现申请，默认 `page=1,size=10` |
| POST | `/points/withdrawals` | 已登录 + CSRF | 创建模拟提现申请，201；校验额度并冻结到 FROZEN |
| GET | `/admin/points/recharges` | ADMIN | 充值申请分页；`status/keyword/page/size`，默认 `size=20`；keyword 匹配用户昵称或邮箱 |
| POST | `/admin/points/recharges/{id}/review` | ADMIN + CSRF | 审核充值申请：`{decision, reason}`；通过记 `RECHARGE`，驳回不记账 |
| GET | `/admin/points/withdrawals` | ADMIN | 提现申请分页；筛选参数同充值审核 |
| POST | `/admin/points/withdrawals/{id}/review` | ADMIN + CSRF | 审核提现申请：通过记 `WITHDRAW_SETTLE`，驳回记 `WITHDRAW_UNFREEZE` |

阶段一、二、三接口合计 34 条（12 + 12 + 10）。

### 3.1 请求/响应字段

```text
AmountRequest          { amount, clientRequestId? }
ReviewRequest          { decision, reason? }
PointsSummaryView      { available, frozen, total, withdrawable, settledIncome,
                         pendingRecharge, pendingWithdraw, demoMode }
LedgerEntryView        { bucket, amount, balanceAfter }
PointsTransactionView  { id, txnNo, type, amount, memo, referenceType,
                         referenceId, createdAt, entries: LedgerEntryView[] }
PointsRequestView      { id, userId, userNickname, userEmail, amount, status,
                         rejectReason, reviewedBy, reviewedAt, createdAt }
```

- `amount` 必须是 1–100000 的整数。积分数量以 `long` 表示；请求 DTO 的 `@Min/@Max` 做基础校验，Service 再做一次演示模式与边界校验。
- `clientRequestId` 可选、最多 80 字符；对同一用户、同一类申请重复提交相同请求编号和相同金额时，返回已有申请而不重复创建；金额不同返回 409。
- `decision` 为 `APPROVE` 或 `REJECT`；`REJECT` 时 `reason` 必填且最多 300 字。
- `PointsSummaryView` 中 `total = available + frozen`；`pendingRecharge` 是 PENDING 充值申请的金额合计，`pendingWithdraw` 是 PENDING 提现申请的金额合计；`settledIncome` 是已结算模拟销售所得；`demoMode` 来自 `app.demo-mode`。
- `PointsTransactionView.entries` 只返回当前用户（USER）的账户分录，不泄露平台账户；每条分录包含桶、变动金额和变动后余额。
- 新注册用户默认积分账户余额均为 0；`/auth/register` 成功后即创建其 AVAILABLE/FROZEN 账户。

### 3.2 主要错误与状态码

| 场景 | 状态码 | 说明 |
| --- | --- | --- |
| 未登录访问 `/points/**` | 401 | 由 Security 输出统一 JSON |
| 普通用户访问 `/admin/points/**` | 403 | ROLE_ADMIN 限制 |
| 缺 CSRF、越权或自审 | 403 | 不能审核自己的充值/提现申请 |
| 金额非法、`clientRequestId` 过长、缺驳回原因、超可提现额度 | 400 | 中文错误消息；超出可提现额度为“可提现积分不足；充值积分不可提现” |
| 申请/商品不存在 | 404 | 例如“充值申请不存在”“提现申请不存在” |
| 同请求号不同金额、重复审核、可用余额不足、幂等键冲突 | 409 | 包括“该充值申请已处理”“该提现申请已处理”等 |
| 每类 PENDING 申请达到 5 条 | 429 | “待审核的积分申请过多，请稍后再试” |
| `app.demo-mode=false` 时提交/审核模拟充提 | 503 | “模拟积分功能仅在演示模式下开放” |

## 4. 数据库与复式账本

### 4.1 V3 迁移

V1、V2 保持原样；新增 [V3__init_points_and_requests.sql](../backend/src/main/resources/db/migration/V3__init_points_and_requests.sql)。运行 `local` 后数据库共有 12 张表。

| 表 | 关键字段/约束 |
| --- | --- |
| `points_accounts` | `id, owner_type, owner_id, bucket, balance, created_at, updated_at`；唯一 `(owner_type, owner_id, bucket)`；`CHECK (bucket='ISSUE' OR balance >= 0)`；按 owner 建索引 |
| `points_transactions` | `id, txn_no(唯一), txn_type, amount(>0), idempotency_key(唯一), reference_type, reference_id, memo, created_at` |
| `points_ledger_entries` | `id, transaction_id, account_id, amount(非 0), balance_after, created_at`；唯一 `(transaction_id, account_id)`；双外键 |
| `recharge_requests` | `id, user_id, amount(1–100000), status, reject_reason, reviewed_by, reviewed_at, client_request_id, created_at`；唯一 `(user_id, client_request_id)`；金额 CHECK；用户/审核人外键；状态和时间索引 |
| `withdraw_requests` | 字段与充值申请相同；用户、金额、状态、驳回原因、审核信息、请求号、时间 |

V3 还插入平台的两个账户：`PLATFORM/0/ISSUE` 与 `PLATFORM/0/ESCROW`，并为 V3 运行时已有的每个用户回填 `USER/AVAILABLE` 和 `USER/FROZEN` 两个账户（余额 0）。

### 4.2 账户与分录模型

- `PointsOwnerType`：`USER`、`PLATFORM`。平台账户的 `owner_id` 固定为 0。
- `PointsBucket`：`AVAILABLE`（可用）、`FROZEN`（冻结）、`ESCROW`（托管，给后续订单阶段预留）、`ISSUE`（发行/平台对手账户，可透支，其余桶不得为负）。
- `PointsTransactionType`：`DEMO_FUNDING`、`DEMO_SALE_SETTLE`、`RECHARGE`、`WITHDRAW_FREEZE`、`WITHDRAW_SETTLE`、`WITHDRAW_UNFREEZE`、`ORDER_SETTLE`（下一阶段预留）。
- `PointsRequestStatus`：`PENDING`、`APPROVED`、`REJECTED`；审核决定复用阶段二的 `ReviewDecision` 枚举（`APPROVE`、`REJECT`）。

| 业务动作 | 交易类型 | 借方（负）→ 贷方（正） |
| --- | --- | --- |
| 本地演示资金种子 | `DEMO_FUNDING` | PLATFORM ISSUE 100000 → PLATFORM ESCROW 100000 |
| 本地演示销售结算 | `DEMO_SALE_SETTLE` | PLATFORM ESCROW 200 → alice AVAILABLE 200 |
| 管理员通过模拟充值 | `RECHARGE` | PLATFORM ISSUE → USER AVAILABLE |
| 提交模拟提现申请 | `WITHDRAW_FREEZE` | USER AVAILABLE → USER FROZEN |
| 管理员通过模拟提现 | `WITHDRAW_SETTLE` | USER FROZEN → PLATFORM ISSUE |
| 管理员驳回模拟提现 | `WITHDRAW_UNFREEZE` | USER FROZEN → USER AVAILABLE |
| 下一阶段订单结算预留 | `ORDER_SETTLE` | 预留（由订单完成/托管结算触发，本阶段不产生） |

### 4.3 记账服务规则

`PointsLedgerService.post(idempotencyKey, type, amount, referenceType, referenceId, memo, postings)` 是唯一的记账入口：

1. 查找幂等键：已存在且交易类型、金额、引用相同则返回已有交易；类型/金额/引用不同则 409。
2. 校验 `amount > 0`、每条 posting 金额非 0、无重复账户、`sum(amount) == 0`、所有 USER 桶为 AVAILABLE 或 FROZEN 且 `ownerId > 0`，平台只能是 ESCROW 或 ISSUE 且 `ownerId=0`。
3. 对涉及的用户确保有积分账户（幂等创建 AVAILABLE/FROZEN）。
4. 按 `accountId` 升序调用 `selectByIdForUpdate` 进行 `SELECT ... FOR UPDATE` 行锁，计算新余额；非 ISSUE 桶若为负立即抛 409“积分账户余额不足”。
5. 在同一 `@Transactional` 事务中插入 `points_transactions`、逐账户写入 `points_ledger_entries`（含 `balance_after`）并更新 `points_accounts.balance`。交易号形如 `PT` + 32 位十六进制 UUID。

因为所有余额变动都经同一入口，积分账本可按交易检查“分录和为 0、各账户余额等于其流水累计、非 ISSUE 账户非负”；阶段三测试每步后都会执行 `assertLedgerBalanced()`。

### 4.4 充值与提现规则

**模拟充值**

- 用户 POST 创建 PENDING 申请：余额不变，仅出现一条待审核申请。
- 管理员 APPROVE：调用 `ledger.post("RECHARGE_REQUEST:<id>", RECHARGE, ...)`，ISSUE 减少、用户 AVAILABLE 增加；写入申请审核人/时间与 `admin_audit_logs`（`actionType=RECHARGE_REVIEW`、目标类型 `RECHARGE_REQUEST`），然后更新申请状态为 APPROVED。
- 管理员 REJECT：不记账，保存原因、审核人和时间，写审计日志（detail 为 `REJECT: 原因`）。
- 重复审核（申请已不是 PENDING）返回 409；管理员不能审核自己的申请；驳回原因必填。
- 每用户每类最多 5 条待审申请。模拟充值在 `READ_COMMITTED` 事务中先锁定申请人，再查重、统计待审数量并插入新申请。已有 4 条时，两个会话同时提交不同请求，只有一个能占用最后的名额，另一个返回 429。
- 可选的 `clientRequestId` 按用户和申请类型区分。重试相同请求号和金额时返回原申请，即使待审已满也不会新增记录。相同请求号换金额返回 409。

**模拟提现**

- **接入订单后的现行规则**：累计销售所得 `settledIncome` 只统计 `ORDER_SETTLE` 和 `DEMO_SALE_SETTLE` 的入账。可提现额度 `withdrawable` 只计算当前可用余额里尚未消费、冻结或提取的销售所得。历史销售所得花完后，再充值不会恢复额度。
- `WithdrawalQuota` 按同一用户 AVAILABLE 分录的主键升序回放。支付优先消耗充值积分，支付用掉的销售所得为 `max(0, 支付前剩余销售所得 - 支付后可用余额)`。按订单 ID 记录这部分金额，退款时只恢复该订单实际用掉的销售所得，退款顺序不影响结果。
- 创建申请在 `READ_COMMITTED` 事务中锁定用户 AVAILABLE 账户，重新校验额度与可用余额，插入 PENDING 申请后立即调用 `WITHDRAW_FREEZE`：AVAILABLE 减、FROZEN 加；之后 `available` 和 `withdrawable` 都减少。
- 管理员 APPROVE：`WITHDRAW_SETTLE`，FROZEN 减、ISSUE 加；管理员 REJECT：`WITHDRAW_UNFREEZE`，FROZEN 减、AVAILABLE 加，原因必填并写审计日志。
- 审核通过前会按申请 ID 复核冻结时的来源。旧版若误冻充值积分，审核通过会返回 409，管理员可驳回。解冻时全额返还可用积分，仅恢复原先占用的销售所得。历史上已经通过的申请仍计入累计提现上限，不改写原分录。
- 举例：先结算 200，再充值 100，支付 150 后可用与可提现均为 150。再充值 80 后可用 230、可提现 150。原订单退款后可用 380、可提现 200，累计销售所得始终为 200。
- 这套规则直接读取现有账本，无需迁移。查摘要、提交提现和审核通过时各读取一次该用户的可用账户历史，时间与内存开销随分录数线性增长。演示规模下优先保留可追溯性，较大规模可改为在同一事务内维护来源余额和订单扣减明细。

## 5. 后端设计

### 5.1 新增类

- `PointsAccountService`：确保/查找/锁定积分账户（AVAILABLE、FROZEN 等），`ensureUserAccounts(userId)` 幂等创建用户两个基础账户。
- `PointsLedgerService`：上述复式记账与分录一致性校验。
- `PointsService`：积分摘要、按交易查流水、用户自己的充值/提现申请列表与创建、可提现额度、演示模式检查、DTO 组装。
- `AdminPointsService`：管理员分页查询、审核充值与提现、行锁、自审防护、重复审核处理、审计日志。
- `PointsController`、`AdminPointsController`：见第 3 节。
- 实体：`PointsAccount`、`PointsTransaction`、`PointsLedgerEntry`、`RechargeRequest`、`WithdrawRequest`；Mapper：`PointsAccountMapper`（行锁）、`PointsTransactionMapper`（按用户关联交易分页）、`PointsLedgerEntryMapper`（已结算收入求和）、两个申请 Mapper（行锁）。
- `AuthService.register` 在插入用户后调用 `ensureUserAccounts`；V3 迁移为已有用户回填账户。
- `DemoDataInitializer` 在演示种子启用时幂等写入：`DEMO_SEED:FUNDING:V1`（ISSUE -100000，ESCROW +100000）与 `DEMO_SEED:SALE:ALICE:200`（ESCROW -200，alice AVAILABLE +200），并为三个演示账号确保积分账户。
- `SpaController` 新增 `/points`、`/admin/points` 前端路由转发；安全配置无需新增规则：`/points/**` 在 `/api/**` 之下需要登录，`/admin/points/**` 在 `/api/v1/admin/**` 之下需要 ADMIN。

### 5.2 权限、安全与演示模式

- 所有用户访问 `/api/v1/points/**`；管理员功能在 `/api/v1/admin/points/**`，同时有类级 `@PreAuthorize("hasRole('ADMIN')")`。
- 所有写请求沿用 Cookie/Header 双提交 CSRF（`X-XSRF-TOKEN`）。
- 审核人不能审核自己的充值/提现申请（403）；管理员自己的申请会出现在列表，但没有通过/驳回操作。
- `app.demo-mode=false` 时，提交充值/提现、管理员审核返回 503；只读历史查询不因此禁用（历史数据只在演示环境产生）。
- 申请状态、审核原因、审核人、时间均持久化；审核动作写入 `admin_audit_logs`。
- 用户申请列表默认每页 10 条，积分流水默认每页 12 条，管理员申请列表默认每页 20 条；各列表均对页码和大小做范围限制，管理员列表按创建时间倒序。

## 6. 前端设计

### 6.1 路由与入口

- 新增 `/points`（`points`，需登录）与 `/admin/points`（`admin-points`，需管理员）；路由守卫沿用阶段二。
- `App.vue` 登录后导航新增“积分账户”；`HomeView.vue` 更新为阶段三（进度 3/5，阶段三功能卡、演示账号提示和验证路径）。
- `AdminUsersView`、`AdminItemsView`、`ProfileView` 增加“积分审核”入口；`NotFoundView` 更新范围说明。

### 6.2 积分账户页

- 概览卡：可用积分、冻结积分、可提现额度、累计模拟销售所得；下方显示账户合计、待审核充值金额、待审核提现金额。
- 模拟充值卡：金额输入 1–100000（默认 100，快捷值 100/300/500），说明“提交后待审，管理员通过后发放模拟积分，不产生真实扣款”；提交前取 CSRF，带 `clientRequestId`。
- 模拟提现卡：金额输入默认 20（快捷值 50 / 全额可提现），说明“申请时冻结，审核通过视为模拟提现完成，驳回则解冻”；前端校验不超过可提现额度，确认框后提交。
- 列表：我的模拟充值申请、我的模拟提现申请（状态、提交/审核时间、驳回原因），以及积分流水（时间、类型、本人分录、变动后余额、交易说明与交易号）。每张表的分页分别读取接口返回的 page/size/total。
- 申请状态与交易类型有统一的中文标签；`demoMode=false` 时按钮禁用并提示。
- 页面明确展示：充值积分不可提现、仅演示销售所得可提现、用户间不能转账、当前阶段暂不接订单支付。

### 6.3 管理员积分审核页

- 两个标签：“模拟充值审核”“模拟提现审核”；切换时重置筛选与页码。
- 状态筛选（全部/待审核/已通过/已驳回）、关键词搜索（用户昵称或邮箱）、分页（10/20/50，默认 20）。
- 表格：申请人（昵称、#id、邮箱）、申请积分、状态、提交时间、审核时间、驳回原因、操作。
- PENDING 且非本人：通过（确认框）或驳回（对话框，原因必填且 ≤300 字）；本人申请显示“当前账号申请”并禁用审核操作；非 PENDING 显示“—”。
- 401 清空登录态并跳转登录；403 提示无管理员权限。

### 6.4 样式与响应式

新增 `frontend/src/styles/stage3.css`（由 `main.js` 在 `stage2.css` 后引入），复用 `main.css` 的变量和 `.card`、`.note-box`、`.table-card`、`.empty-state` 等通用类：

- 积分摘要卡 4 列 → 900px 2 列 → 560px 1 列；充值/提现操作区 2 列 → 900px 1 列。
- 积分请求表/流水表/管理员表在窄屏可横向滚动，外层 `.points-table-wrap`；管理员积分表最小宽度 960px，固定操作列不遮挡驳回原因。
- 主导航在 1180px/1040px 下压缩间距并隐藏次要文字；1024px 下 8 个导航链接保持在 header 内，无页面横向溢出。

## 7. 测试

### 7.1 后端测试

`StageThreeIntegrationTest` 使用 `@SpringBootTest`、`@AutoConfigureMockMvc`、`@ActiveProfiles("test")` 与真实 Cookie/CSRF/Session，五个测试：

1. `newUserStartsEmptyAndSeededDemoLedgerIsBalanced`：新用户摘要为 0；alice 演示种子 200/0/200/200；账本总分录和为 0、各账户余额等于自身分录累计、非 ISSUE 非负。
2. `rechargeIsCreditedOnlyAfterAdminApprovalAndNotWithdrawable`：充值待审不入账；管理员通过后入账但仍不可提现；提现被 400 拦截。
3. `withdrawalFreezesThenRejectUnfreezesAndApprovalSettles`：申请冻结、驳回解冻、重新申请并结算；检查余额、冻结、额度、流水类型和审计。
4. `rechargeReviewIdempotencyPermissionsAndSelfReviewAreEnforced`：充值幂等、非管理员 403、无 CSRF 403、管理员自审 403。
5. `withdrawalIdempotencyQuotaAndPendingLimitAreEnforced`：提现幂等、非法金额、超额度、每类 5 条待审上限、无销售所得用户不可提现。

测试通过 `PointsLedgerService` 以 `DEMO_SALE_SETTLE` 给测试用户发放模拟销售所得，并在每步后调用 `assertLedgerBalanced()`。全量结果 16 个测试全部通过（1 个上下文 + 阶段一 5 + 阶段二 5 + 阶段三 5）；`mvnw.cmd test` 时 Flyway 在 H2 上应用三个迁移。测试环境警告：H2 2.5.252 高于 Flyway 已验证的 2.3.232、Mockito self-attaching、控制台中文日志可能乱码，但不影响通过。

### 7.2 浏览器验收

临时 Playwright 脚本在干净 local H2 上验证了 2.1 的流程，并增加了 1024px 响应式断言；共 62 项断言通过、pageErrors=0、意外 console error=0，4 条预期 401 来自首次未登录 `/auth/me` 探测。脚本与测试数据按约定不进入仓库；可用 README 6.5 的手动验收路径复现同样流程。截图与结果可参考 `docs/screenshots/stage3-*.png`。

## 8. 已知限制（阶段三范围）

- 这是仅演示的模拟账本：没有真实支付渠道、真实款项、真实提现结算；所有金额都是模拟积分。不要将其用作现实支付或储值。
- 可提现额度目前只来自本地演示种子 `DEMO_SALE_SETTLE`（alice 200），普通用户没有销售结算入账前可提现为 0；`ORDER_SETTLE` 只有下一阶段订单完成/托管结算后才会使用。
- 没有任意冻结/解冻 API 或线下兑付；提现申请是冻结与解冻的唯一入口。没有多级审核、审核超时/自动处理、批量审核和撤回申请功能（可在驳回后重新申请）。
- 没有积分流水筛选/导出、对账报表页面；管理员没有单独的积分审计日志查询页面；平台账户只在后台记账中使用。
- 相关余额、流水、幂等键均在 H2 单实例上测试；尚未在 MySQL 8.4 或多实例下验证行锁/并发行为，也没有数据库备份恢复流程。限流为 Caffeine 进程内计数。
- 前端仍整包引入 Element Plus，主 JS chunk 有 >500 kB 警告。
- 截图/测试数据为本地演示合成数据；`localhost` 演示不代表任何真实上线合规性。
- 当前没有订单、评价、举报、通知；商品详情页仍不显示交易按钮。

## 9. 下一阶段

阶段 4（订单、积分支付、托管、确认收货、取消/退款、评价等按总路线图）将复用本阶段的 `PointsLedgerService`、`ESCROW` 账户与 `ORDER_SETTLE` 交易类型：

- 买家下单时用 AVAILABLE 积分冻结/托管到 ESCROW 或平台账户；
- 订单完成时把托管积分结算给卖家 AVAILABLE，形成可提现的 `ORDER_SETTLE` 收入；
- 取消/退款时按订单状态解冻回买家 AVAILABLE；评价与举报在后续阶段继续。

实现前需要再次核对订单状态机、权限、幂等与资金路径；当前阶段不提前提供交易按钮或真实资金概念。

## 10. 事实与待核验

**确定事实（本机本次验证）**

- 截至本版本：16 个后端测试全部通过（阶段三新增 5 个）；阶段三临时浏览器验收 62 项断言通过；`local` profile 运行时 Flyway 应用 V1+V2+V3。
- 本机 Windows、JDK 21.0.11、Node 24.21.0、Spring Boot 4.2.1、Spring Security 7.2.1、MyBatis-Plus 3.5.19、H2 2.5.252、Vue 3.5.48、Vite 8.4.4。
- 阶段三的模拟充值不会产生真实扣款；模拟提现和审核不会产生真实打款；`app.demo-mode=false` 时模拟充提提交/审核接口返回 503。

**需要自行验证或会变化的信息**

- 依赖的新版本与 Spring Boot 4 / MyBatis-Plus 兼容性；Flyway 对较新 H2 的 WARN。
- 真实 MySQL 8.4 profile、多实例并发与备份恢复；当前未验证。
- 部署平台（Railway/Render 等）的免费额度、休眠、持久卷、域名、国内 ICP 备案与访问条件。
- 未来若真实上线，涉及支付业务许可、预付卡/单用途卡、资金存管、ICP/EDI、税务、卖家实名、个人信息保护（含跨境）、反洗钱与消费者保护等要求，需律师/主管部门确认；本文件不是法律意见。
