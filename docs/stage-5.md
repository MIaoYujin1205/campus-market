# 阶段五交付说明：评价、演示信用分、举报审核、通知与管理统计

> **演示声明：本项目仅用于学习和求职展示。** 本阶段的信用分、评价、举报与通知都是本地演示流程：不接入真实征信、风控、投诉、支付或短信/邮件通道，不代表任何真实信用或法律评价。

- 验证时间：2026-12-19
- 当前进度：5 / 8（阶段五）
- 上一阶段：[阶段四交付说明](stage-4.md)
- 总体说明：[README](../README.md)

## 1. 本阶段目标与范围

阶段四让交易走完了“下单 → 模拟积分托管 → 交付确认 → 结算/退款”。阶段五补上交易之后的信任与反馈闭环：

```text
买家/卖家在 COMPLETED 订单互评（每单每人一次）
        ↓
信用分规则（4–5 星 +1 / 3 星 0 / 1–2 星 −2）+ 写 credit_score_logs → 通知被评价人

用户举报 ITEM 或 USER → PENDING → 管理员审核
        ├─ UPHELD：目标用户信用 −5、写审计、通知举报人
        └─ DISMISSED：不扣分、写审计、通知举报人

业务事件（订单、充提审核、评价、举报） → 站内 notifications → 顶栏未读角标 → 已读

管理员总览 /admin：实时聚合账户、商品、订单、积分、待办、评价与举报、近 7 天趋势
```

本阶段实现：

- 已完成订单的双向评价、每订单每人一次、公开评价列表与平均分
- 演示性信用分规则与信用流水（初始 100，区间 0–150，幂等键）
- 对商品或用户的举报、每日次数限制、管理员人工审核与审计日志
- 站内通知：未读数、列表、单条已读、全部已读、只读未读筛选
- 管理员总览：待办、核心数据、评价与举报汇总、近 7 天趋势
- 6 个新前端页面、顶栏通知入口、订单评价对话框、个人中心与管理页入口

本阶段**不做**：真实征信/风控评分、真实投诉处理或法律认定、举报的自动下架/封禁、申诉/附件、评价修改或删除、短信/邮件/实时推送、管理员发送全员通知、统计导出或历史快照。

## 2. 变更概览

后端（`backend/src/main/java/com/campusmarket/`）：

- `domain/` 新增 `Review`、`CreditScoreLog`、`Report`、`Notification` 及枚举 `ReportTargetType`、`ReportReason`、`ReportStatus`、`ReportDecision`、`NotificationType`、`CreditReason`
- `dto/` 新增 `ReviewDtos`、`ReportDtos`、`NotificationDtos`、`AdminStatsDtos`；`OrderDtos.OrderView` 增加 `buyerReviewed`、`sellerReviewed`
- `mapper/` 新增 `ReviewMapper`、`CreditScoreLogMapper`、`ReportMapper`（含 `selectByIdForUpdate`）、`NotificationMapper`；`UserMapper` 增加 `selectByIdForUpdate`
- `service/` 新增 `ReviewService`、`CreditService`、`ReportService`（含管理员审核）、`NotificationService`、`AdminStatsService`
- `controller/` 新增 `ReviewController`、`CreditController`、`ReportController`、`AdminReportController`、`NotificationController`、`AdminStatsController`
- `service/OrderService`：为订单事件追加通知，并为 `OrderView` 计算评价标记
- `service/AdminPointsService`：为充提审核结果追加通知
- `config/SecurityConfig`：放行公开的 `GET /api/v1/users/{id}/reviews`
- `config/SpaController`：增加 `/admin`、`/admin/reports`、`/notifications`、`/users/{id}`、`/credit`、`/reports/new` 的 SPA 转发

数据库：

- 迁移 [V5__init_reviews_reports_notifications.sql](../backend/src/main/resources/db/migration/V5__init_reviews_reports_notifications.sql)
- 新表：`reviews`、`credit_score_logs`、`reports`、`notifications`；全库共 18 张表

前端（`frontend/src/`）：

- 新增页面 `NotificationsView.vue`、`UserPublicView.vue`、`ReportCreateView.vue`、`AdminDashboardView.vue`、`AdminReportsView.vue`、`CreditView.vue` 与 `styles/stage5.css`
- 新增 `stores/notifications.js`（未读数）；`App.vue` 顶栏显示“通知 + 未读角标”，管理员入口改为 `/admin`
- `OrdersView.vue`：已完成订单的“评价卖家/评价买家”按钮、评价对话框、评价状态、对方主页链接
- `ItemDetailView.vue`：“举报商品”“查看卖家主页与评价”
- `ProfileView.vue`：信用记录、公开主页、总览、举报处理入口
- `AdminUsersView/AdminItemsView/AdminPointsView/AdminOrdersView`：页头加入“总览”“举报处理”
- `HomeView.vue`：阶段五文案、进度 5 / 6、27 测试；`router/index.js`、`main.js`、`utils/labels.js` 相应更新

## 3. 数据模型

### 3.1 `reviews`

| 字段 | 说明 |
| --- | --- |
| `id` | 自增主键 |
| `order_id` | 订单 ID，外键 → `orders.id` |
| `reviewer_id` / `reviewee_id` | 评价人 / 被评价人，外键 → `users.id` |
| `rating` | 1–5 星，`CHECK (rating BETWEEN 1 AND 5)` |
| `content` | 可选文字评价，最长 300 字；空白会被归一为 NULL |
| `created_at` | 创建时间 |

约束：`UNIQUE (order_id, reviewer_id)` 保证一笔订单每人只评一次；索引包括 `(reviewee_id, created_at)` 与 `order_id`。评价人和被评价人由服务端根据订单参与方确定，请求不接收被评价人 ID。

### 3.2 `credit_score_logs`

`id`、`user_id`（外键 → `users.id`）、`delta`（实际分数变化）、`score_before`、`score_after`、`reason`（`CreditReason`）、`reference_type`、`reference_id`、`idempotency_key`（唯一约束）、`note`、`created_at`。

- 幂等键：评价为 `REVIEW:<reviewId>`，举报审核为 `REPORT:<reportId>`。
- 即使分差为 0（如 3 星），也会记录一条 `delta = 0` 的流水，便于追踪。
- `delta` 记录的是截断后的实际变化；`users.credit_score` 与流水在同一事务中更新。

### 3.3 `reports`

`id`、`reporter_id`、`target_type`（`ITEM` / `USER`）、`target_id`、`target_owner_id`（商品为卖家，用户为被举报人）、`reason`（`ReportReason`）、`description`（5–500 字）、`status`（`ReportStatus`）、`handler_note`、`handled_by`、`handled_at`、`created_at`、`updated_at`。

- 外键：`reporter_id`、`target_owner_id`、`handled_by` → `users.id`；`target_id` 是多态引用，因此不设外键。
- 索引：`(status, created_at)`、`(reporter_id, created_at)`、`(target_type, target_id)`。
- 原因枚举：`FAKE_DESCRIPTION`（描述不符或虚假信息）、`PROHIBITED_ITEM`（疑似违禁物品）、`FRAUD`（疑似诈骗或诱导站外交易）、`HARASSMENT`（骚扰、辱骂或人身攻击）、`OTHER`（其他问题）。

### 3.4 `notifications`

`id`、`user_id`、`type`（`NotificationType`）、`title`（≤120 字）、`content`（≤500 字）、`link`（站内相对路径，可空）、`read_at`（未读为 NULL）、`created_at`。索引为 `(user_id, created_at)` 与 `(user_id, read_at)`。通知收件人只由服务端事件决定，接口不接受任意收件人。

## 4. 业务规则

### 4.1 评价与信用分

- 只有 **COMPLETED** 订单的买家或卖家可以评价；评价对象是该订单的另一方。
- 每笔订单每位交易方只能评价一次；评价成功后 `OrderView.buyerReviewed` / `sellerReviewed` 会相应变为 true，前端按钮显示“已评价”。
- `rating` 必填且为 1–5；`content` 选填，去除首尾空白后为空则存储 NULL，最长 300 字。
- 星级对应的信用分变化：**4–5 星 +1，3 星 0，1–2 星 −2**。信用分初始 100，区间 0–150。
- 评价写入后立即计算信用分并通知被评价人（`REVIEW_RECEIVED`，链接 `/users/{id}`）；通知和信用流水均与评价在同一事务内。
- 公开评价列表只包含当前用户作为被评价人的评价，显示评价人昵称、星级、文字、时间和订单号，不返回邮箱、学号或联系方式。
- 平均分由服务端按该用户全部评价计算，并四舍五入到两位小数；`UserReviewPage` 同时返回 `reviewCount` 与分页后的 `items`。

### 4.2 举报与审核

- 新举报仅接受公开在售商品（`ON_SALE` 且卖家为 `ACTIVE`）或状态为 `ACTIVE` 的用户。目标不存在或不可见时统一返回 404，不返回标题和昵称，也不占用举报名额。不能举报自己或自己的商品。
- 提交商品举报时先锁定商品，再按用户 ID 升序锁定举报人和目标归属人。用户举报也按相同顺序锁定双方。在 `READ_COMMITTED` 事务内校验可见性、统计每日次数、查重并写入，响应复用已核验的对象。双方相互举报时按相同顺序加锁。
- 商品下架不影响管理员处理已有举报。前端会隐藏非在售商品的举报入口，提交时目标已不可见则停止显示表单。
- 说明去除首尾空白后 5–500 字；原因必须是枚举值。
- 同一举报人对同一 `targetType + targetId` 已有 **PENDING** 记录时返回 409；每个用户每天（本地日历日）最多提交 5 条举报，超过返回 429。
- 管理员通过 `/api/v1/admin/reports` 查看可选状态、对象类型过滤的列表并审核；管理员不能处理自己提交的举报，也不能处理 `targetOwner` 是自己的举报。
- 审核结果只有 `UPHELD`（举报成立）或 `DISMISSED`（不予成立）；处理说明必填且 ≤300 字。已处理举报不能再次审核。
- **举报成立**：目标用户信用分扣 5 分（同样按 0–150 截断，幂等键 `REPORT:<reportId>`），写入管理员审计日志（`actionType = REPORT_REVIEW`、`targetType = REPORT`、`detail = UPHELD: <说明>` 或 `DISMISSED: <说明>`），并给举报人发 `REPORT_HANDLED` 通知。
- **驳回**：不扣信用分，仍写审计并向举报人发通知。举报审核不会自动下架商品或封禁用户；被举报人不会收到站内通知。
- 举报状态只有 `PENDING`、`UPHELD`、`DISMISSED` 三种；已处理记录会保留处理人、时间、说明。

### 4.3 站内通知

支持的通知类型（`NotificationType`）：

- 订单：`ORDER_PAID`、`ORDER_DELIVERED`、`ORDER_COMPLETED`、`ORDER_REFUND_REQUESTED`、`ORDER_REFUND_APPROVED`、`ORDER_REFUND_REJECTED`、`ORDER_AUTO_CANCEL`
- 模拟充提审核：`RECHARGE_APPROVED`、`RECHARGE_REJECTED`、`WITHDRAW_APPROVED`、`WITHDRAW_REJECTED`
- 阶段五业务：`REVIEW_RECEIVED`、`REPORT_HANDLED`

写入时机：支付后通知卖家；交付后通知买家；完成（买家确认或自动确认）通知买卖双方；申请退款通知卖家；退款审核结果通知买家；超时自动取消通知买家；充提审核结果通知申请人；收到评价通知被评价人；举报处理完成通知举报人。

- 通知只返回给收件人本人；把他人通知标为已读返回 404。
- `unreadOnly=true` 只返回 `read_at IS NULL`；`markAllRead` 只更新当前用户自己的未读记录。
- 通知中的 `link` 只用于站内跳转，前端仅接受以 `/` 开头的路径。
- 当前为同步写库的站内通知，没有外部队列、重试、广播或短信/邮件发送。

### 4.4 管理员统计

`GET /api/v1/admin/stats` 实时聚合，不保存历史快照。`AdminStatsView` 字段：

- 用户：`userTotal`、`activeUsers`、`bannedUsers`、`verifiedUsers`、`newUsers7d`
- 商品：`itemTotal`、`onSaleItems`、`pendingItems`、`soldItems`、`newItems7d`
- 订单：`orderTotal`、`completedOrders`、`refundingOrders`、`refundedOrders`、`cancelledOrders`、`completedOrderPoints`
- 积分：`availablePoints`（用户可用合计）、`frozenPoints`（用户冻结合计）、`escrowPoints`（平台托管）
- 待办：`pendingRecharges`、`pendingWithdrawals`、`pendingReports`、`pendingRefunds`（与 `refundingOrders` 相同）
- 评价/举报：`reviewCount`、`averageRating`、`reportTotal`、`reportUpheld`
- 趋势：`trend` 固定 7 条（今天及前 6 天），每条 `date`、`newUsers`、`newItems`、`newOrders`、`completedOrders`

新用户/新商品/新订单按 `created_at` 所在本地日期归属，完成订单按 `completed_at` 归属；新统计范围从今天往前 6 天的 00:00 到下一天 00:00。

## 5. 阶段五 API（前缀 `/api/v1`，新增 11 条）

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/orders/{orderId}/review` | 订单参与方 + CSRF | 评价对方；rating 1–5，content ≤300；COMPLETED 且每单每人一次；同步信用分与通知 |
| GET | `/users/{userId}/reviews` | 公开 | 某用户的公开评价分页，默认 `page=1&size=10`；返回平均分/总数；用户非 ACTIVE 时 404 |
| GET | `/users/me/credit` | 已登录 | 本人信用分与流水，默认 `page=1&size=20` |
| POST | `/reports` | 已登录 + CSRF | 提交举报返回 201。targetType 为 ITEM 或 USER，description 长度为 5–500。目标不可见返回 404，达到每日 5 条上限返回 429，已有同对象待处理举报返回 409 |
| GET | `/admin/reports` | ADMIN | 举报分页；`status`、`targetType` 可选，`page=1&size=20` |
| POST | `/admin/reports/{id}/review` | ADMIN + CSRF | `{decision: UPHELD / DISMISSED, note}`；note 必填；不能处理与自己相关的举报；写信用/审计/通知 |
| GET | `/notifications` | 已登录 | 本人通知分页；`unreadOnly=false` 可选，`page=1&size=20` |
| GET | `/notifications/unread-count` | 已登录 | 本人未读数 `{count}` |
| POST | `/notifications/{id}/read` | 已登录 + CSRF | 本人通知标为已读；不存在或非本人 404；重复调用保持已读 |
| POST | `/notifications/read-all` | 已登录 + CSRF | 本人未读全部标为已读，返回 `{updated}` |
| GET | `/admin/stats` | ADMIN | 实时总览数据（上述字段） |

完整请求/响应字段见源码 DTO 与 README 的 5.6 节；接口统一返回 `{code, message, data}`，错误使用 400 / 401 / 403 / 404 / 409 / 429。

## 6. 权限、隐私与安全

- 新增公开接口仅 `GET /api/v1/users/{id}/reviews`，由 `SecurityConfig` 在 `/api/**` 登录规则之前放行；其余阶段五接口要求登录。`/api/v1/admin/**` 沿用管理员角色校验，管理员接口使用 `@PreAuthorize("hasRole('ADMIN')")`。
- 写接口都经过 Session + CSRF（`X-XSRF-TOKEN`）；认证与角色沿用阶段一。
- 评价/举报/通知 API 的用户身份取自登录主体，不信任请求体里的用户 ID。
- 公开评价列表与用户公开主页不显示邮箱、学号、联系方式、账号状态或通知；联系方式规则仍沿用订单支付后仅向交易双方展示。
- 管理员举报审核存在自审防护：既不能审核自己提交的举报，也不能审核目标属于自己（如自己的商品或自己作为用户被举报）的举报。
- 举报每日上限用数据库记录实时计数；评价每单每人唯一由数据库唯一约束 + 服务预检查共同保障；信用分幂等由唯一幂等键 + 先查已有流水实现。
- 评价、举报文本与通知标题/内容按纯文本存储和展示（Vue 插值），没有富文本、脚本渲染或 Markdown 解析。
- 发送通知的 `link` 仅由服务端生成；前端只接受以 `/` 开头的站内路径，不跳转到外部 URL。
- 本阶段没有读取/修改他人信用或他人通知的接口。

## 7. 前端

新增路由（均为 SPA 路由，由 `SpaController` 显式转发）：

| 路由 | 页面 | 访问 |
| --- | --- | --- |
| `/notifications` | 消息通知：未读筛选、单条已读、全部已读、站内跳转 | 登录 |
| `/credit` | 信用记录：当前信用分、规则、流水分页 | 登录 |
| `/users/:id` | 用户公开主页：公开资料、信用分、评价与平均分、举报入口 | 公开 |
| `/reports/new` | 提交举报：目标摘要、原因、说明、成功状态 | 登录 |
| `/admin` | 管理后台总览：待办、指标、评价/举报摘要、近 7 天趋势图 | 管理员 |
| `/admin/reports` | 举报处理：筛选、展开详情、成立/驳回弹窗 | 管理员 |

其他前端改动：

- `App.vue`：顶栏提示改为“不可兑换真实货币”，管理后台链接指向 `/admin`，登录后显示通知入口和未读角标（最多显示 `99+`）。未读数由 `stores/notifications.js` 共享并随路由/登录状态刷新。
- `OrdersView.vue`：已完成订单显示“评价卖家/评价买家”或“已评价”，提供评分与不超过 300 字评价的对话框，评价后刷新并提示；买卖双方昵称链接到公开主页。
- `ItemDetailView.vue`：登录且非卖家时显示“举报商品”；卖家卡提供“查看卖家主页与评价”。
- `ProfileView.vue`：增加“查看我的信用记录”“查看我的公开主页”；管理员增加总览与举报处理入口。
- 四个原有管理页 `AdminUsersView/AdminItemsView/AdminPointsView/AdminOrdersView` 的页头增加“总览”“举报处理”。
- `HomeView.vue` 阶段五版：进度 5 / 6、阶段五功能卡、验证路径和边界说明。
- `styles/stage5.css` 覆盖新页面样式、通知角标、订单评价链接、响应式（1180 / 1040 / 900 / 760 / 600 / 480px 等断点）。

## 8. 测试与验收

### 8.1 后端

在 `backend` 目录运行 `.\mvnw.cmd test`（JDK 21）。

最终结果：`Tests run: 27, Failures: 0, Errors: 0, Skipped: 0`：

- `CampusMarketApplicationTests` 1
- `StageOneIntegrationTest` 5、`StageTwoIntegrationTest` 5、`StageThreeIntegrationTest` 5、`StageFourIntegrationTest` 5
- `StageFiveIntegrationTest` 6：`completedOrderSupportsTwoWayReviewsAndUpdatesCredit`、`reviewRequiresCompletedOrderAndValidInput`、`reportCreationValidatesTargetAndEnforcesDailyLimit`、`adminReportReviewAppliesCreditAuditAndNotificationAndBlocksSelfReview`、`notificationsArePrivateAndTrackReadState`、`adminStatsRequiresAdminAndTracksActivityDeltas`

阶段五测试覆盖：双向评价、信用分变化/流水/幂等/评价标记、未完成与越权/输入校验、举报对象/每日限额/重复 PENDING、管理员审核的信用扣减/审计/通知/自审防护、通知隔离与已读、管理统计权限与活动增量、趋势 7 天。

> 说明：测试断言曾发现校验消息中“@NotBlank + @Size”拼接顺序不稳定；最终测试只断言状态 400 和稳定的消息片段，不依赖顺序。生产代码未因此修改。

### 8.2 浏览器验收

阶段五使用临时 Playwright 脚本（未纳入仓库，验收后已清理）在本地 H2 + 单端口构建上运行：

- 最终输出：`STAGE5_UI_OK checks=91 expectedConsole401=2`，`pageErrors = 0`；2 条 401 是匿名页面启动时探测 `/api/v1/auth/me` 的预期网络记录，测试将其单独计数并排除。
- 覆盖：顶栏通知/未读与筛选、买家给三笔订单评价（5/2/3 星）、卖家评价买家（4 星）、信用分 99→94 与 101、信用流水、商品举报提交、管理员举报审核（成立）、通知生成与已读、公开主页不泄漏隐私、管理页互链、总览指标与 7 天趋势、1024px 无页面横向溢出。
- 最终临时验收数据（非种子）：买家许知夏（`buyer5@demo.edu.cn`）可用 310；卖家 alice 可用 390；3 笔 COMPLETED 订单；4 条评价（平均 3.50）；1 条举报成立；卖家信用 94、买家 101；已读后的未读数为 0。
- 构建：`npm.cmd run build` 成功（1688 modules，约 0.6 s）；主 JS 约 1.29 MB、CSS 约 426 kB，仍有 Vite 的大 chunk 警告。

### 8.3 复现说明

仓库不提交临时浏览器脚本与临时数据。复现自动化后端测试只需在 `backend` 运行 `.\mvnw.cmd test`；复现前端验收则需要按阶段五的演示路径手工完成评价、举报、审核、通知和总览检查，或按 `docs/stage-4.md` 的方式临时安装 Playwright 并重新造数据。截图来自本地临时验收数据，不是启动种子。

## 9. 界面截图

`docs/screenshots/` 中新增 9 张阶段五正式截图（另保留阶段一至阶段四截图）：

- [阶段五首页](screenshots/stage5-home.png)：阶段五文案、功能卡、进度 5 / 6、27 项后端测试标签
- [双评后的我的订单](screenshots/stage5-orders-review.png)：3 笔已完成订单均显示“已评价卖家”
- [评价弹窗](screenshots/stage5-review-dialog.png)：5 星与文字评价输入
- [消息通知](screenshots/stage5-notifications.png)：初始 7 条未读、顶栏角标、筛选与已读按钮
- [举报成功](screenshots/stage5-report.png)：举报编号、原因与等待处理提示
- [管理后台总览](screenshots/stage5-admin-dashboard.png)：待办 5 张卡、核心指标、评价与举报、近 7 天趋势
- [举报处理](screenshots/stage5-admin-reports.png)：举报详情展开与成立/驳回操作
- [信用记录](screenshots/stage5-credit.png)：卖家信用 94、规则与 4 笔流水
- [公开用户主页](screenshots/stage5-public-user.png)：匿名可见的平均分、评价与信用分（无联系方式）

> 截图中的许知夏、`buyer5@demo.edu.cn`、3 笔订单、4 条评价和 1 条举报都是本地验收临时数据，不会在启动时由种子创建。

## 10. 手动验收

完整手动步骤见 [README 6.5 手动验收路径（阶段五）](../README.md#65-测试与重置)。

1. 在干净 local 数据上按阶段四完成一笔订单，确认订单卡出现“评价卖家/评价买家”。
2. 买家 5/2/3 星评价三单、卖家 4 星评价买家：看“已评价”状态、信用分（卖家 99、买家 101）和流水。
3. 从在售商品详情“举报商品”（或公开主页“举报该用户”）提交，管理员在 `/admin/reports` 审核成立；看卖家信用 94、举报人通知、审计以及商品**不会**自动下架。
4. 打开通知页做筛选、标为已读、全部已读和站内跳转；看顶栏未读角标变化。
5. 看 `/admin` 总览指标/待办/7 天趋势，以及 `/credit`、`/users/{id}`、`/profile` 的入口与隐私边界。

## 11. 已知限制与后续

- 信用分只是演示规则，不能用作真实征信、授信、风控或雇佣判断；评分区间截断到 0–150，可能使扣分不足 −5。
- 评价不可修改、删除或追加；没有评价审核/内容安全模型、追评、回复、图片或对评价的举报。
- 举报审核为单管理员单步处理，没有申诉、复议、附件、紧急处置、处理时限、自动下架或封禁。已处理记录不可再审。
- 举报的重复限制只看 PENDING：处理完成后的再次举报不因历史记录被拦截，但仍受每日 5 次上限约束。
- 通知仅站内；用户不能删除通知，管理员没有群发能力；没有短信/邮件/WebSocket 推送。
- 管理统计为实时聚合，没有历史快照、导出、报表或按日期范围查询；`trend` 固定 7 天。
- 测试中的加锁、唯一约束和每日上限仅在单机 H2 集成测试验证；MySQL 8.4 与多实例尚未实测。Flyway 对 H2 2.5.252 的兼容 WARN 仍存在。
- 浏览器脚本不提交仓库；仓库内可复现的自动化测试为 27 个 JUnit/MockMvc 测试。
- 已知旧问题仍在（图片本地存储、无 CI、无部署、未做找回密码等），见 README 第 8 节。

## 12. 确定事实与需自行验证的信息

**确定事实（本机 2026-12-19）**：27 个后端测试通过；StageFiveIntegrationTest 的 6 个测试覆盖上述规则；前端构建成功；临时浏览器验收 91 项通过、0 pageerror，2 条匿名 401 为预期；9 张截图来自本地 H2 的临时验收数据；本项目不接入真实支付、金融、征信、投诉或通知渠道。

**需要自行验证、可能随政策或版本变化**：依赖升级与兼容性、MySQL 8.4 profile、多实例/高并发下的统计、限流、信用分与举报并发行为、部署平台的免费额度与休眠、真实上线所涉支付/预付卡/资金存管/ICP/个人信息保护和内容治理要求。本文件不构成法律意见。
