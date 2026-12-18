# 阶段四交付说明：订单、模拟积分托管与退款

> **演示声明：本项目仅用于学习和求职展示，不接入真实支付通道，不处理真实资金。** 本阶段所有“支付”“托管”“退款”“结算”都只改变本地演示数据库里的模拟积分记录；没有真实扣款、打款或可提现余额。

- 验证时间：2026-12-19
- 当前进度：4 / 8（阶段四）
- 上一阶段：[阶段三交付说明](stage-3.md)
- 总体说明：[README](../README.md)

## 1. 本阶段目标与范围

阶段一至阶段三已经打通账号、商品、积分账户和模拟充提。阶段四把它们接成一条可演示的交易主线：

```text
浏览在售商品 → 下单（商品 RESERVED）→ 用模拟积分支付到平台 ESCROW
→ 卖家交付 → 买家确认（或交付满 7 天自动确认）→ 托管积分结算给卖家
                         ↘ 支付/交付后申请退款 → 卖家或管理员审核 → 原路退回买家
```

本阶段实现：

- 订单创建、详情、我的订单（买家/卖家双视角）和管理员订单列表
- 待支付订单的 15 分钟支付窗口与主动取消
- 模拟积分支付：买家 `AVAILABLE` → 平台 `ESCROW`
- 卖家标记交付、买家确认收货、交付满 7 天自动确认
- 确认后结算：平台 `ESCROW` → 卖家 `AVAILABLE`
- 支付后/交付后申请退款；卖家审核；管理员审核并写审计日志
- 订单状态日志、超时未支付自动取消
- 商品状态联动：`ON_SALE → RESERVED → SOLD`，取消/退款成功后恢复 `ON_SALE`
- 订单相关的联系方式访问控制
- 前端“我的订单”“订单管理”页面与商品详情购买入口

本阶段**不做**：真实支付/退款、真实物流单号、部分退款、购物车、多商品合并订单、评价、举报、通知、信用分计算。评价/举报/通知/信用分与数据统计属于阶段 5；CI 与部署属于阶段 6–7。

## 2. 变更概览

后端（`backend/src/main/java/com/campusmarket/`）：

- `domain/Order.java`、`domain/OrderStatusLog.java`，枚举 `OrderStatus`
- `domain/ItemStatus.java` 增加 `RESERVED`、`SOLD`；`PointsTransactionType.java` 增加 `ORDER_PAY`、`ORDER_REFUND`
- `dto/OrderDtos.java`：`CreateOrderRequest`、`RefundRequest`、`RefundReviewRequest`、`OrderView`、`OrderLogView`、`ContactView`
- `mapper/OrderMapper.java`（含 `selectByIdForUpdate`）、`mapper/OrderStatusLogMapper.java`
- `service/OrderService.java`：订单状态机、托管结算、退款审核、自动维护
- `service/ItemService.java`：`RESERVED` / `SOLD` 商品禁止编辑和删除
- `controller/OrderController.java`、`controller/AdminOrderController.java`
- `config/OrderMaintenanceScheduler.java` 与 `CampusMarketApplication` 上的 `@EnableScheduling`
- `config/SpaController.java` 增加 `/orders`、`/admin/orders` 的 SPA 转发
- `/admin/orders` 路由与菜单入口

数据库：

- 迁移 [V4__init_orders.sql](../backend/src/main/resources/db/migration/V4__init_orders.sql)
- 新表：`orders`、`order_status_logs`

前端（`frontend/src/`）：

- 新增 `views/OrdersView.vue`、`views/AdminOrdersView.vue`、`styles/stage4.css`
- `utils/labels.js` 增加订单状态、动作、`RESERVED` / `SOLD`、`ORDER_PAY` / `ORDER_REFUND` 的展示文案
- `router/index.js`：`/orders`（需登录）、`/admin/orders`（需管理员）
- `App.vue`：登录后导航增加“我的订单”
- `views/ItemDetailView.vue`：在售商品“用 X 积分购买”入口、确认与跳转订单；显示 `RESERVED` / `SOLD`
- `views/MyItemsView.vue`、`views/AdminItemsView.vue`：交易中/已售出状态与操作限制
- `views/AdminUsersView.vue`、`views/AdminPointsView.vue`、`views/ProfileView.vue`：订单管理互链
- `views/HomeView.vue`：阶段四首页文案与演示路径

## 3. 数据模型

### 3.1 `orders`

| 字段 | 说明 |
| --- | --- |
| `id` | 自增主键 |
| `order_no` | 订单号，唯一（`OD` + 32 位大写十六进制） |
| `buyer_id` / `seller_id` | 外键 → `users.id` |
| `item_id` | 外键 → `items.id` |
| `amount` | 下单时的积分价，> 0 |
| `status` | `OrderStatus` 字符串 |
| `cancel_reason` | 取消原因（买家取消或超时取消） |
| `refund_reason` | 买家退款申请原因，1–300 字 |
| `refund_review_note` | 卖家/管理员审核说明；通过可为空，驳回必填 |
| `created_at` / `updated_at` | 创建/更新时间 |
| `paid_at` / `delivered_at` / `completed_at` / `cancelled_at` / `refunded_at` | 各阶段时间戳 |

约束与索引：唯一 `order_no`；买家、卖家、商品外键；`ck_orders_amount CHECK (amount > 0)`；按买家+创建时间、卖家+创建时间、状态+创建时间、商品建立索引。

### 3.2 `order_status_logs`

日志追加写入，不覆盖旧记录。字段为 `id`、`order_id`、`from_status`（首次为 NULL）、`to_status`、`operator_id`（系统自动操作为 NULL）、`action`、`note`、`created_at`。索引为 `(order_id, id)`，用于按时间顺序展示。

常见 `action`：`CREATE`、`PAY`、`CANCEL`、`TIMEOUT_CANCEL`、`DELIVER`、`CONFIRM`、`AUTO_CONFIRM`、`REFUND_REQUEST`、`REFUND_APPROVE`、`REFUND_REJECT`、`ADMIN_REFUND_APPROVE`、`ADMIN_REFUND_REJECT`。

### 3.3 与已有表和账本的关系

- `orders.amount` 不是独立余额；真正扣款/入账仍只通过 `PointsLedgerService.post(...)` 写 `points_transactions` 和 `points_ledger_entries`，并在同一事务内更新 `points_accounts`
- 订单的托管占款不是额外“红包”：平台 `ESCROW` 账户是积分托管桶，所有账户余额变化都有对应复式分录
- `items` 的 `RESERVED` 由下单写入；`SOLD` 在确认完成时写入；取消未支付订单或退款成功时恢复 `ON_SALE`
- V4 只新增 `orders` 和 `order_status_logs` 两张表，当前共 14 张表；订单视图中的商品标题与封面读当前 `items` 及第一张 `item_images`，没有单独保存商品历史快照

## 4. 订单状态与业务规则

```mermaid
stateDiagram-v2
    [*] --> CREATED: 买家下单（商品 RESERVED）
    CREATED --> PAID: 买家支付 ORDER_PAY 买家AVAILABLE→ESCROW
    CREATED --> CANCELLED: 买家取消 / 15 分钟未支付超时
    PAID --> DELIVERED: 卖家标记交付
    DELIVERED --> COMPLETED: 买家确认 / 交付满7天自动确认 ORDER_SETTLE ESCROW→卖家AVAILABLE
    PAID --> REFUNDING: 买家申请退款
    DELIVERED --> REFUNDING: 买家申请退款
    REFUNDING --> REFUNDED: 卖家或管理员同意 ORDER_REFUND ESCROW→买家AVAILABLE
    REFUNDING --> PAID: 驳回（未交付）
    REFUNDING --> DELIVERED: 驳回（已交付）
    CANCELLED --> [*]
    COMPLETED --> [*]
    REFUNDED --> [*]
```

| 动作 | 允许者 | 前置状态 | 结果 | 积分变动 |
| --- | --- | --- | --- | --- |
| 创建订单 `POST /orders` | 登录买家 | 商品 `ON_SALE` 且卖家 ACTIVE；不能购买自己的商品 | `CREATED`、商品 `RESERVED` | 无 |
| 支付 `POST /orders/{id}/pay` | 买家本人 | `CREATED` 且创建未超过 15 分钟；余额足够 | `PAID` | `ORDER_PAY`：买家 AVAILABLE − amount，平台 ESCROW + amount |
| 取消 `POST /orders/{id}/cancel` | 买家本人 | `CREATED` | `CANCELLED`、商品 `ON_SALE` | 无 |
| 标记交付 `POST /orders/{id}/deliver` | 卖家本人 | `PAID` | `DELIVERED` | 无 |
| 确认收货 `POST /orders/{id}/confirm` | 买家本人 | `DELIVERED` | `COMPLETED`、商品 `SOLD` | `ORDER_SETTLE`：平台 ESCROW − amount，卖家 AVAILABLE + amount |
| 申请退款 `POST /orders/{id}/refund-request` | 买家本人 | `PAID` 或 `DELIVERED`，原因 1–300 字 | `REFUNDING` | 无（资金仍在 ESCROW） |
| 卖家审核退款 `POST /orders/{id}/refund-review` | 该订单卖家 | `REFUNDING` | `REFUNDED` 或恢复 `PAID` / `DELIVERED` | 同意：`ORDER_REFUND`：ESCROW − amount，买家 AVAILABLE + amount；驳回：无 |
| 管理员审核退款 `POST /admin/orders/{id}/refund-review` | ADMIN | `REFUNDING`；不能是订单买家或卖家 | 同上，并写管理员审计日志 | 同上 |
| 超时取消（定时任务） | 系统 | `CREATED` 且超过 15 分钟 | `CANCELLED`、商品 `ON_SALE` | 无 |
| 自动确认（定时任务） | 系统 | `DELIVERED` 且交付满 7 天 | `COMPLETED`、商品 `SOLD` | `ORDER_SETTLE` |

要点：

- 所有写操作按当前状态校验；不合法的重复支付、重复退款、无权限操作等返回 409 / 403 / 404 的统一 JSON，不靠前端拦截
- 幂等键：`ORDER_PAY:<orderId>`、`ORDER_SETTLE:<orderId>`、`ORDER_REFUND:<orderId>`；状态行锁 + 状态检查 + 账本幂等键共同防重复
- 退款采用**整单全额**退回托管积分，不支持部分退款；同意退款成功后商品恢复在售，驳回必须填写原因，驳回后回到退款前状态（取决于是否已交付）
- 卖家或管理员同意退款的日志动作分别为 `REFUND_APPROVE` / `ADMIN_REFUND_APPROVE`，驳回为 `REFUND_REJECT` / `ADMIN_REFUND_REJECT`
- 管理员不能审核自己是买家或卖家的订单；管理员审核写入 `admin_audit_logs`，`action_type=ORDER_REFUND_REVIEW`
- `OrderService` 中的超时窗口为 **15 分钟**，自动确认窗口为 **7 天**；`app.order.maintenance-initial-delay-ms` 和 `...fixed-delay-ms` 默认均为 60000 毫秒（`ORDER_MAINTENANCE_INITIAL_DELAY_MS` / `ORDER_MAINTENANCE_FIXED_DELAY_MS` 可覆盖）
- `OrderMaintenanceScheduler` 调用 `expireUnpaidOrders()` 与 `autoConfirmDeliveredOrders()`；测试 profile 将维护间隔设为 1 小时，避免干扰集成测试
- `ItemService.update/delete` 对 `RESERVED` / `SOLD` 商品拒绝编辑或删除（409）；商品审核、下架等仍按原有状态机

### 4.1 联系方式与隐私

- 公开商品详情/列表始终不返回卖家联系方式，也不会返回买家联系方式
- 我的订单列表与订单详情只在 `viewer` 是买家或卖家，且状态为 `PAID / DELIVERED / REFUNDING / COMPLETED` 时返回 `buyerContact` 与 `sellerContact`
- 未支付、已取消、已退款订单及管理员非参与方不返回联系方式；管理员虽可查看订单与状态日志，但不返回买/卖双方联系方式
- 管理员的参与方校验同时用于退款审核：是买家或卖家时返回 403“不能审核自己参与交易的订单”
- 订单详情仅参与者和管理员可看，其他登录用户 403；普通用户的 `/api/v1/admin/orders/**` 需要 `ROLE_ADMIN`

相关实现见 [OrderService](../backend/src/main/java/com/campusmarket/service/OrderService.java)、[OrderController](../backend/src/main/java/com/campusmarket/controller/OrderController.java) 与 [AdminOrderController](../backend/src/main/java/com/campusmarket/controller/AdminOrderController.java)。

## 5. API（前缀 `/api/v1`，新增 11 条）

| 方法 | 路径 | 访问要求 | 说明 |
| --- | --- | --- | --- |
| GET | `/orders` | 已登录 | `role=buyer\|seller`（默认 buyer）、可选 `status`、`page=1`、`size=10`（1..100）；只返回本人作为买家或卖家的订单 |
| GET | `/orders/{id}` | 买家/卖家/ADMIN | 详情含 `logs` 与按可见性剪裁的联系方式；非参与方非管理员 403 |
| POST | `/orders` | 已登录 + CSRF | body `{itemId}`；201 返回 `OrderView`，订单 `CREATED`、商品 `RESERVED` |
| POST | `/orders/{id}/pay` | 买家本人 + CSRF | 15 分钟内支付，`ORDER_PAY` 入托管，状态 `PAID` |
| POST | `/orders/{id}/cancel` | 买家本人 + CSRF | 仅 `CREATED` 可取消，释放商品，状态 `CANCELLED` |
| POST | `/orders/{id}/deliver` | 卖家本人 + CSRF | 仅 `PAID` 可标记交付，状态 `DELIVERED` |
| POST | `/orders/{id}/confirm` | 买家本人 + CSRF | 仅 `DELIVERED` 可确认，结算托管积分，状态 `COMPLETED`，商品 `SOLD` |
| POST | `/orders/{id}/refund-request` | 买家本人 + CSRF | body `{reason}`（1–300 字），仅 `PAID`/`DELIVERED` |
| POST | `/orders/{id}/refund-review` | 该订单卖家 + CSRF | body `{decision: APPROVE\|REJECT, reason?}`；驳回时 reason 必填（≤300 字） |
| GET | `/admin/orders` | ADMIN | 可选 `status`、`keyword`（只匹配订单号）、`page=1`、`size=20`（1..100） |
| POST | `/admin/orders/{id}/refund-review` | ADMIN + CSRF | 审核任意自己未参与的退款；写管理员审计日志 |

`OrderView` 返回 id、orderNo、itemId、itemTitle、itemCoverUrl、buyerId、buyerNickname、sellerId、sellerNickname、amount、status、cancelReason、refundReason、refundReviewNote、buyerContact、sellerContact、createdAt、paidAt、deliveredAt、completedAt、cancelledAt、refundedAt、updatedAt、logs（`OrderLogView[]`）。`ContactView` 字段为 wechat、qq、phone；响应中的 null 字段按项目统一配置省略。

典型失败：未登录 401；无 CSRF 403；越权/非参与方 403；商品不存在或订单不存在 404；商品当前不可购买、订单状态不合法、超时、余额不足、重复审核等 409；参数校验 400。所有写接口都需要 CSRF token；API 总计由 34 条增至 **45 条**。

## 6. 前端

- `/orders`（“我的订单”）：买家/卖家标签（`role=buyer|seller`）、状态筛选、每页 5/10/20、订单卡片（封面、标题、双方昵称、积分、状态、时间线、联系方式、可展开状态日志）
  - 买家 `CREATED`：支付积分、取消订单；`PAID`/`DELIVERED`：申请退款；`DELIVERED`：确认收货
  - 卖家 `PAID`：标记已交付；`REFUNDING`：同意退款 / 驳回退款
  - 退款申请与驳回为 1–300 字对话框；所有写操作先拿 CSRF，`401` 跳登录
  - 通知 query `?id=` 高亮定位新订单
- `/admin/orders`（“订单管理”）：状态/订单号筛选、分页 10/20/50、展开查看详情与状态日志、`REFUNDING` 行同意/驳回退款
  - 管理员本人是买家或卖家时显示“参与交易，不能审核”并阻止操作
  - 管理员无参与关系的订单不出现买家/卖家联系方式文本
  - 页头互链用户管理、商品审核、积分审核
- 商品详情：买家可“用 X 积分购买”；`RESERVED` 显示交易中、`SOLD` 显示已售出；`RESERVED`/`SOLD` 不提供编辑/删除
- 首页与导航更新到阶段四；9 项导航在 1024–1180px 下有压缩规则

缓存说明：前端是静态构建到 `backend/src/main/resources/static/`，`spring-boot:run` 运行时从 `target/classes/static` 提供；改完前端要重新 `npm.cmd run build`，若本地类目录未自动同步，需重新启动或同步该目录（README 快速启动步骤以“构建后启动/重打包”为准）。

## 7. 测试与验收

### 7.1 后端自动化测试

`StageFourIntegrationTest` 新增 5 个集成测试：

1. `orderLifecycleMovesPointsThroughEscrowAndUpdatesItemState`：下单→锁商品/禁止编辑删除→支付入托管→交付→确认→完成/商品 SOLD/卖家到账/流水与日志；覆盖重复下单、自购、非法/越权状态
2. `sellerRefundReviewRestoresStateAndRejectsWithoutReason`：卖家同意退款退回买家且商品恢复 ON_SALE；驳回原因必填；驳回回到原状态；非卖家 403
3. `adminRefundReviewCannotAuditOwnTradeAndWritesAuditLog`：管理员审核退款写 `ORDER_REFUND_REVIEW` 审计；管理员是参与方时被拒
4. `permissionsStateGuardsAndInsufficientBalanceAreEnforced`：匿名/无 CSRF/普通用户访问管理员接口/订单参与方权限；余额不足 409；取消后不可支付/重复取消；404 与非法 role
5. `maintenanceCancelsExpiredUnpaidOrdersAndAutoConfirmsDeliveredOrders`：回填时间触发 15 分钟超时取消、7 天自动确认；验证日志动作 `TIMEOUT_CANCEL`、`AUTO_CONFIRM`、商品状态及余额

全仓库当前 **21 个后端测试**（1 上下文 + 5 stage1 + 5 stage2 + 5 stage3 + 5 stage4）全部通过；本机 `.\mvnw.cmd test` 的 Surefire 结果 `Tests run: 21, Failures: 0, Errors: 0, Skipped: 0`。测试使用 H2 内存库，不修改 local 数据。

### 7.2 本地浏览器验收（临时 Playwright 脚本，未纳入仓库）

- 准备：真实浏览器驱动通过临时 `playwright-core` 启动系统 Chrome；API 注册验收买家 `buyer.demo@demo.edu.cn` / `Buyer@123456`、昵称“周予安”，设置买卖双方联系方式；买家提交 500 积分模拟充值并由管理员通过；创建并审核 4 件商品（键盘 120、台灯 40、书 30、耳机 80 积分）。封面为 800×600 HTML 截图，验收数据和脚本在验收后清理，不属于种子或仓库
- 实际 UI 流程：商品详情下单与确认框 → 支付 → 支付后查看双方联系方式与日志 → 卖家交付 → 买家确认；书订单未支付取消、支付后卖家同意退款；台灯退款被卖家驳回（空原因被拦截）后确认收货；耳机退款由管理员在订单管理同意并写审计；第 6 单待支付取消；首页阶段四 CTA/文案；1024px 买家订单页与管理员订单页无页面横向溢出
- 结果：**`STAGE4_UI_OK checks=140 expectedConsole401=1`**；最终买家可用 340、卖家 360；订单状态：1 键盘 COMPLETED、2 书 CANCELLED、3 书 REFUNDED、4 台灯 COMPLETED、5 耳机 REFUNDED、6 书 CANCELLED；键盘/台灯 SOLD，书/耳机 ON_SALE。0 pageerror，0 非预期 console error；1 条 guest 匿名 `/auth/me` 的 401 为设计内预期并单独记录
- 验收中确认：未支付订单无联系方式区、支付后才出现；管理员订单页无买家/卖家联系方式文本；状态筛选、订单号搜索、展开详情日志、退款同意/驳回、卖家驳回原因必填均可用
- 截图见 [stage4-home.png](screenshots/stage4-home.png)、[stage4-orders.png](screenshots/stage4-orders.png)、[stage4-item-buy.png](screenshots/stage4-item-buy.png)、[stage4-admin-orders.png](screenshots/stage4-admin-orders.png)、[stage4-admin-detail.png](screenshots/stage4-admin-detail.png)；README 第 2 节有缩略展示

### 7.3 复现测试

```powershell
cd backend
$env:JAVA_HOME = "C:\Program Files\Java\latest\jdk-21"   # 换成你的 JDK 21 路径
$env:MAVEN_OPTS = "-Dfile.encoding=UTF-8"
.\mvnw.cmd test
```

本机结果：21 个测试通过。H2 2.5.252 对 Flyway 的较新版本校验给出 WARN（Flyway 验证基线 2.3.232），不影响 H2 上 V1–V4 迁移；MySQL 8.4 尚未实测（见 README）。

## 8. 本地运行与手动验收

完整启动步骤见 [README 第 6 节](../README.md#6-快速启动)。最小流程：

1. 构建前端：`cd frontend; npm.cmd install; npm.cmd run build`；再按 README 构建/启动后端或 `cd backend; .\mvnw.cmd spring-boot:run`
2. 准备交易数据：alice 发布商品 → admin 通过审核；bob 或新注册买家从“积分账户”提交模拟充值 → admin 在“积分审核”通过
3. 买家在商品详情点击“用 X 积分购买”；进入“我的订单”支付 → 双方联系方式出现、日志有 PAY
4. alice 在“我的订单”的“我卖出的”标记已交付；买家确认收货 → 订单“已完成”、卖家积分增加、商品“已售出”
5. 再下一个订单验证未支付取消；支付/交付后申请退款，分别验证卖家同意、卖家驳回（原因必填）、管理员同意/驳回（非参与订单）
6. 管理员 `/admin/orders` 可筛选、按订单号搜索、展开详情与日志，但看不到非参与订单的联系方式，也不能审核自己参与的订单
7. 自动维护：应用运行且调度开启时，15 分钟未支付自动取消、交付 7 天自动确认；本地不想等时用 `StageFourIntegrationTest` 的时间回填测试验证

验收用的 `buyer.demo@demo.edu.cn` 账号和 4 件商品是浏览器测试临时数据，不包含在仓库；local 演示种子仍只有 admin/alice/bob、7 个分类和 alice 的 200 演示积分（无真实订单）。如果误把测试数据留在 `backend/data`，停止应用后删除该目录（连同上传图片）再重启即可回到干净状态。

## 9. 当前限制与后续

- 无真实支付渠道、真实资金或真实物流；所有积分交易仅为模拟
- 没有评价、举报、通知、信用分计算、数据统计后台（阶段 5）
- 订单不支持部分退款、购物车/合并下单、物流单号、客服仲裁或强制关闭；管理员只审核退款申请
- 订单展示的标题/封面来自当前商品，未保存历史快照；商品被编辑或换封面会影响历史订单视图
- 退款是整单退回托管余额；没有人工退款/线下补偿
- 时间窗口 15 分钟/7 天是 `OrderService` 常量，不能通过环境变量调整；调度首次延迟/间隔可配
- 定时维护是单进程 `@Scheduled`，要求应用正在运行；多实例、重启漏跑、时区/服务器时间偏差未验证
- 只在本机 H2（MODE=MySQL）、单实例、测试回填时间下验证；未在 MySQL 8.4、高并发或真实支付场景验证，也无备份恢复
- `ORDER_PAY`、`ORDER_SETTLE`、`ORDER_REFUND` 的产生都以幂等键防止重复入账；订单状态和账本平衡在集成测试中逐步校验

## 10. 事实与需自行核验的信息

**确定事实（本次本地实测）**

- 2026-12-19 在 Windows、JDK 21.0.11、Node 24.21.0 下：`mvnw test` 共 21 个测试通过；V1–V4 在 H2 上迁移成功；前端 `npm.cmd run build` 成功（Vite 有 chunk >500 kB 警告）
- 140 项阶段四浏览器断言通过（guest 匿名会话探测的 1 条 401 单独记录）；截图见 `docs/screenshots/stage4-*.png`
- 无 Docker/MySQL，MySQL profile 未实测；H2 2.5.252 与 Flyway 兼容性有 WARN，但本次测试通过

**需要自行验证或会过期的信息**

- 依赖版本（Spring Boot 4.2.1、MyBatis-Plus 3.5.19、Vue 3.5.48 等）的后续版本与兼容矩阵
- 若部署到 Railway/Render：免费额度、休眠、数据库有效期、临时磁盘/持久卷、SMTP 与自定义域名政策；国内访问、ICP 备案等
- 任何真实上线涉及支付牌照、预付卡/储值、资金存管、ICP/EDI、税务、PIPL/个人信息保护、卖家实名等；本仓库不接真实支付，不提供规避监管方案；请咨询律师与主管部门

更多合规边界见 [compliance.md](compliance.md)；整体取舍与部署计划见 [README](../README.md)。
