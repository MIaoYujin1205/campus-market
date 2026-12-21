# 校园集市 · 校园二手物品交易平台

> **一个以后端为重点、面向实习求职的全栈作品集项目**  
> **在线演示**：<https://campus-market-production-755241d2.up.railway.app/>（Railway Free；空闲后会休眠，首次打开可能需要等待唤醒） · **源码**：<https://github.com/MIaoYujin1205/campus-market><br>
> 当前进度：**阶段 8 / 8（已上线）**（完整源码、测试、部署、简历、面试与演示材料）<br>
> 本次验证时间：2026-12-20（本地回归于 2026-12-19 至 2026-12-20 完成；线上验收于 2026-12-20 完成）

> **演示声明：本项目仅用于学习和求职展示，不接入真实支付通道，不处理真实资金。**  
> 当前已实现的“积分充值”“积分提现”、订单积分支付/托管、确认结算与退款审核，以及阶段五的评价、举报、通知与信用分规则，都是模拟/沙箱或本地演示流程，不会产生真实扣款、打款、真实信用记录或真实投诉处理；界面和文档会持续保留这一声明。阶段六做前端工程化、测试与 CI；阶段七新增部署配置、部署文档与本地验证；阶段八更新首页上线状态、补充线上验收记录与简历/面试/演示材料；这些阶段都不改变业务数据、资金边界或上述演示性质。

## 1. 项目简介与当前状态

「校园集市」面向高校学生之间的二手物品交易场景，规划以**模拟积分**作为交易媒介，覆盖商品发布、订单、积分、评价、举报和管理后台。项目按 8 个阶段推进，每个阶段都交付可运行代码、测试与验收记录，而不是先堆出一个无法运行的“大而全”仓库。

阶段一先解决交易平台最底层、也最能体现后端基本功的问题：**账号、登录态、接口防护、隐私边界、模拟校园认证和用户管理**。阶段二补上商品主线：**分类、带图片的商品发布、搜索与详情、上下架、编辑删除、管理员审核与我的商品**。阶段三再补上积分主线：**复式积分账户与流水、模拟充值申请与后台审核、模拟提现申请（先冻结，审核通过后结算或驳回解冻）以及管理员审核**。阶段四把这些主线接通为交易流程：**下单锁库存、模拟积分支付到平台托管、交付确认后结算、取消与退款审核、状态日志与超时维护**。阶段五补上信任与反馈闭环：**双向交易评价、演示信用分与流水、举报与管理员人工审核、站内通知和管理后台数据总览**。阶段六是工程化收口：**前端单元测试、路由按需加载、GitHub Actions CI 与交付文档完善**，不改变业务数据模型。阶段七完成部署准备：**单容器镜像、deploy profile、单一持久卷、HTTPS Cookie 与 Railway/Render 部署说明**。阶段八完成线上验收与求职材料：**首页状态更新、部署后事实校验、简历项目描述、面试讲稿和演示脚本**。商品只有经过管理员审核才会上架；编辑后重新进入待审核；即使通过审核，卖家被冻结后商品也不会出现在公开结果里。

当前仓库是**阶段一至阶段八的完整作品集版本**（进度 8 / 8），已打通从商品上架、下单、积分支付托管、交付确认、退款审核到评价、举报审核、站内通知与信用分记录的演示闭环，并补齐前端单元测试、路由懒加载、CI、部署配置以及[简历、面试与演示材料](docs/stage-8.md)。项目已由用户通过 GitHub 与 Railway 账号公开部署：**在线演示 <https://campus-market-production-755241d2.up.railway.app/>**，当前 GitHub Actions 设有四项任务，覆盖 H2、MySQL 8.4、独立部署恢复演练、前端单测与构建、Chromium 首页体积和交易回归。2026-12-20 对线上站点完成了 19 项 HTTP 验收（HTTPS 跳转、健康检查、首页/静态资源/SPA 路由、7 个分类、Secure Cookie、管理员登录/退出与后台统计等），记录见[阶段七上线补记](docs/stage-7.md#10-上线验收补记2026-12-20)。后续增加首页与匿名 401 响应的 CSP 和 Referrer-Policy 检查，共 23 项。首次验收时为初始空库（3 个演示账号、0 商品、0 订单），而且尚未重启实例复测卷持久化；所有订单、积分与评价/举报数据都只改变演示数据库，不接入真实支付。

### 阶段一已完成

- 注册、登录、退出：邮箱 + 密码；密码 BCrypt 存储；登录失败统一提示并按邮箱限流
- 登录态：Spring Security + HttpSession；修改操作要求 CSRF token
- 个人资料与联系方式：编辑昵称、学校、专业、年级、简介；存储微信、QQ、手机号
- 公开主页：公开接口只返回昵称、校园认证状态、学校、专业、年级、简介、信用分等展示信息，不返回邮箱、学号、联系方式或账号状态
- 模拟校园认证：学号 + 6 位邮箱验证码；验证码和学号只落库 HMAC 哈希与掩码；包含过期、重发和尝试次数限制
- 管理后台起点：管理员分页搜索用户、封禁/解封普通用户；禁止修改自己和管理员账号；写入审计日志；封禁后旧 Session 立即失效
- 前端基础：Vue 3 + Vite + Element Plus + Pinia + Vue Router；首页、登录、注册、个人中心、校园认证、用户管理、404 页面

### 阶段二已完成

- **分类**：V2 迁移预置 7 个分类（数码电子、图书教材、生活用品、服饰鞋包、运动户外、学习文具、其他）；当前分类在数据库中维护，没有分类管理后台
- **发布与编辑**：标题（≤80 字）、描述（≤2000 字）、分类、积分价（1–1,000,000）、成色（全新 / 几乎全新 / 成色良好 / 有使用痕迹）、可选交易地点；新建或编辑保存后进入“待审核”
- **图片上传**：每条商品 1–5 张 JPG/PNG，单张 ≤5MB、最大 4096px 边长、最多 1600 万像素；以文件头魔数判断格式而不是信任扩展名；按用户每小时最多 30 次上传；本地保存并用 `/uploads/**` 提供访问，第一张或手动“设为封面”的图片作为封面
- **搜索与详情**：关键词（标题/描述）、分类、最低/最高积分、排序（最新发布 / 积分从低到高 / 积分从高到低）、分页；公开查询只返回 `ON_SALE` 且卖家为 ACTIVE 的商品，公开详情不暴露邮箱、学号和联系方式
- **状态流转与权限**：PENDING → ON_SALE / REJECTED；ON_SALE → OFF_SHELF；OFF_SHELF / REJECTED → PENDING；编辑后回到 PENDING；任意非 DELETED 状态可由卖家软删除（阶段四新增的交易中 `RESERVED` / 已售出 `SOLD` 除外，二者不能编辑或删除）；越权、非法状态和非法图片归属分别返回 403 / 409 / 400
- **管理审核**：管理员只能审核 PENDING 商品；驳回必须填写原因；管理员不能审核自己发布的商品；每次通过/驳回写入 `admin_audit_logs`；管理员可查看包含 DELETED 在内各状态的商品
- **前端**：商品广场、商品详情（主图/缩略图切换）、发布商品、编辑商品、我的商品、商品审核；管理员用户管理页与商品审核页互相提供入口
- **测试**：新增 StageTwoIntegrationTest 5 个集成测试（阶段二交付时全仓库 11 个后端测试全部通过）
- **本地浏览器验收**：阶段二交付时用临时 Playwright 脚本执行 53 项断言，全部通过，结果见 [docs/stage-2.md](docs/stage-2.md)；脚本未纳入仓库

### 阶段三已完成

- **积分账户与复式账本**：V3 迁移新增 `points_accounts`、`points_transactions`、`points_ledger_entries`、`recharge_requests`、`withdraw_requests` 五张表；账户桶为可用（AVAILABLE）、冻结（FROZEN）、托管（ESCROW）和发行（ISSUE），用户与平台分账户记账
- **强制平账**：每笔交易至少两条分录、分录金额之和必须为 0；账户按 id 排序加行锁并在同一事务中更新余额；非 ISSUE 账户余额不得为负；交易有唯一交易号和幂等键
- **模拟充值**：用户提交申请后为 PENDING，余额不变；管理员通过时记 `RECHARGE`（ISSUE -amount → 用户 AVAILABLE +amount）；驳回需原因且不记账；重复审核 409；管理员不能审核自己的充值申请；审核写入审计日志
- **模拟提现**：只有已结算的模拟销售所得可提现（`DEMO_SALE_SETTLE` 或 `ORDER_SETTLE` 的贷方正额）；充值积分不计入可提现额度。申请先冻结 AVAILABLE → FROZEN；管理员通过记 `WITHDRAW_SETTLE`（FROZEN → ISSUE）；驳回记 `WITHDRAW_UNFREEZE`（FROZEN → AVAILABLE）并给出原因；不能审核自己的申请
- **防重复与防套现**：可选 `clientRequestId` 保持创建申请幂等；每用户每类最多 5 条 PENDING 申请；同一幂等键重放不会重复记账；用户之间没有直接转账接口；`app.demo-mode=false` 时所有模拟充提提交/审核接口返回 503
- **演示种子**：仅在演示模式启用种子数据时，为 alice 预置 200 模拟销售所得（来源为本地演示结算，无真实订单）、为平台预置演示托管资金 100000；新注册用户余额为 0，先充值再申请提现会被可提现额度拦下
- **前端**：新增“积分账户”页面（余额、充值/提现申请、完整流水、演示边界声明）与“积分审核”后台页（充值/提现两个标签、状态筛选、关键词搜索、通过/驳回对话框）；导航、首页阶段说明与各管理页互链更新
- **测试**：新增 StageThreeIntegrationTest 5 个集成测试；阶段三交付时全仓库 16 个后端测试全部通过；阶段三浏览器验收 62 项断言全部通过
- **演示说明**：积分和流水都是本地演示数据，不接支付通道、不扣真实款项、不打真实资金；具体规则和验收见 [docs/stage-3.md](docs/stage-3.md)

### 阶段四已完成

- **订单与状态机**：V4 新增 `orders` 与 `order_status_logs` 两张表；订单状态为 `CREATED → PAID → DELIVERED → COMPLETED`，未支付可 `CANCELLED`，支付后/交付后可进入 `REFUNDING → REFUNDED` 或回到原状态。下单立即把商品置为 `RESERVED`，完成后为 `SOLD`，取消或退款成功后恢复 `ON_SALE`
- **模拟积分支付与平台托管**：支付时 `ORDER_PAY` 从买家 `AVAILABLE` 记入平台 `ESCROW`；买家确认收货（或交付满 7 天自动确认）时 `ORDER_SETTLE` 从 `ESCROW` 结算给卖家 `AVAILABLE`；退款通过时 `ORDER_REFUND` 从 `ESCROW` 退回买家 `AVAILABLE`。全部经由 `PointsLedgerService` 的幂等记账入口，在事务内锁定订单并记录状态日志
- **取消、退款与审核**：买家可在 15 分钟内支付、取消待支付订单；支付后（`PAID` / `DELIVERED`）可申请退款并填写 1–300 字原因；卖家可同意退款或填写原因驳回；管理员可审核任意自己未参与的退款申请，审核写入 `ORDER_REFUND_REVIEW` 审计日志；管理员不能审核自己是买家或卖家的订单
- **超时与自动维护**：超过 15 分钟未支付的 `CREATED` 订单由定时任务取消并释放商品；`DELIVERED` 满 7 天由定时任务自动确认收货并结算。任务默认每 60 秒运行一次，首次延迟与间隔可用环境变量覆盖
- **权限与隐私**：买家、卖家、管理员可查看的范围受订单参与关系和角色控制；仅订单买卖双方且状态在 `PAID / DELIVERED / REFUNDING / COMPLETED` 时，详情与列表才返回双方联系方式；未支付、取消、退款后及管理员非参与方不返回联系方式。卖家只在支付后看到该订单买家的联系方式，公开商品页不展示联系方式
- **前端**：新增“我的订单”页面（买家/卖家标签、状态筛选、订单卡片、支付/取消/交付/确认/申请退款/退款审核、双方联系方式、状态日志）和“订单管理”后台（状态与订单号筛选、展开详情、退款审核）；商品详情、我的商品、商品审核和管理后台均增加订单相关入口与 `RESERVED` / `SOLD` 状态处理
- **测试**：新增 `StageFourIntegrationTest` 5 个集成测试；阶段四交付时全仓库 21 个后端测试全部通过；阶段四临时浏览器验收 140 项断言全部通过（1 条预期匿名会话 401 console error 已明确排除）
- **演示说明**：订单支付、托管、提现、退款与审核全部只在本地数据库中记模拟积分，不调用真实支付渠道；具体规则、字段与验收见 [docs/stage-4.md](docs/stage-4.md)

### 阶段五已完成

- **评价**：V5 新增 `reviews`、`credit_score_logs`、`reports`、`notifications` 四张表。只有 `COMPLETED` 订单的买家与卖家可以互评；每条订单每人只能评价对方一次，评分 1–5 星、文字可选（≤300 字）；订单视图返回 `buyerReviewed` / `sellerReviewed`，防止前端重复入口。
- **信用分**：初始 100，范围 0–150；收到 4–5 星 +1、3 星 0、1–2 星 −2，举报成立 −5；每次调整锁用户行并写 `credit_score_logs`（变动前/后、原因、业务幂等键），`REVIEW:<id>` / `REPORT:<id>` 确保同一业务不重复调整。信用分仅是演示规则，不是真实征信。
- **举报与人工审核**：登录用户可举报公开在售的商品或正常用户，选择原因并填写 5–500 字说明；不能举报自己或自己的商品，同一对象有待处理举报时不可重复提交，每人每天最多 5 条。管理员在“举报处理”查看详情，选择成立/不予成立并填写说明；不能处理与自己相关的举报；成立时扣被举报对象所属用户 5 分、记 `REPORT_REVIEW` 审计并通知举报人，不自动下架或封禁。
- **站内通知**：覆盖订单支付、交付、完成、退款申请/审核、超时取消、模拟充提审核、收到评价、举报处理等事件。通知只能由本人查看/标记已读；顶栏显示未读数，`/notifications` 支持全部/未读筛选、单条已读和全部标为已读；不发送短信或邮件。
- **管理后台与统计**：新增 `/admin` 总览与 `GET /api/v1/admin/stats`，实时聚合用户、商品、订单、用户可用/冻结积分与平台托管、待办审核、评价均分/数量、举报数量和近 7 天新增趋势；原管理页保留并新增“总览”“举报处理”入口。
- **前端**：新增信用记录、消息通知、用户公开主页、提交举报、管理后台总览、举报处理 6 个页面，以及订单评价对话框、商品“举报商品”/卖家主页入口、通知未读角标；首页更新为阶段五进度 5 / 6。
- **测试与验收**：新增 `StageFiveIntegrationTest` 6 个集成测试；阶段五交付时全仓库 27 个后端测试全部通过；阶段五临时浏览器验收 91 项断言通过、页面错误 0、2 条预期匿名会话 401 console error 单独排除。
- **演示说明**：评价、信用分、举报处理和通知均为本地演示流程，不代表真实征信、真实投诉处理或真实通知；详见 [docs/stage-5.md](docs/stage-5.md)。

### 阶段六已完成

- **前端单元测试**：引入 Vitest 5.1.2，新增 `labels.test.js`、`access.test.js`、`notifications.test.js` 三个测试文件共 14 个测试；覆盖标签回退与时间格式、路由访问决策和通知未读 store。`npm test` 全部通过。
- **路由懒加载与权限抽离**：22 个页面视图改为 `() => import(...)` 路由级懒加载（23 条路由复用这 22 个视图），把 `beforeEach` 的登录/管理员/guestOnly 判断抽成纯函数 `resolveNavigation`，原行为不变；`access.test.js` 覆盖匿名、普通用户、管理员、带 query 的 redirect 等分支。
- **构建结果**：`npm run build` 成功，生成 22 个业务页面异步 chunk（约 0.9–21.3 kB）；入口 JS 从阶段五约 1.29 MB 降到约 1.09 MB，但 Element Plus 仍整包引入，主 JS 仍触发 Vite >500 kB 警告（gzip 约 357 kB），如实保留为已知限制。
- **CI**：初版新增 [`.github/workflows/ci.yml`](.github/workflows/ci.yml)：push / pull_request 到 main 以及手动触发的两个 job——后端 Java 21 用 Maven Wrapper 跑 `./mvnw -B test`，前端 Node 24 跑 `npm ci` → `npm test` → `npm run build`；后端测试失败时上传 Surefire 报告。阶段六仅完成本地 YAML 校验；阶段七推送到 GitHub 后，[Actions run 50481124566](https://github.com/MIaoYujin1205/campus-market/actions/runs/50481124566) 的两个 job 已实际运行成功，见下面的上线补记。
- **回归验证**：在全新 local H2 上启动拆包后的后端并用临时 Playwright 脚本做 25 项路由 smoke（公开页、登录表单、管理员总览/管理页、通知、信用记录、个人中心、校园认证、举报页、卖家路由），0 pageerror；4 条匿名会话探测 `/auth/me` 的 401 console 已单独归类。临时脚本未纳入仓库；27 个后端自动化测试保持通过。
- **文档**：新增 [docs/stage-6.md](docs/stage-6.md)，记录 Vitest、路由拆包、CI 配置、验证命令与未在远端验证的限制。

### 阶段七已完成

- **部署 profile**：新增 `backend/src/main/resources/application-deploy.yml`：监听平台注入的 `PORT`（默认 8080）；H2 文件数据库放在 `${APP_DATA_DIR:/data}/campusmarket`，上传目录用 `${APP_UPLOAD_DIR:/data/uploads}`；`APP_COOKIE_SECURE` 默认 `true` 并同时保护 Session 与 CSRF Cookie，设置 `forward-headers-strategy=native`、20 秒优雅关闭窗口；Actuator 只暴露 `/actuator/health` 且不显示细节。
- **容器与本地编排**：新增根目录 `Dockerfile`（Node 24 构建前端 → Maven + Temurin 21 打包 → Temurin 21 JRE 运行；entrypoint 修好卷权限后用 UID 65534 运行 Java）、`docker-entrypoint.sh`、`docker-compose.yml`（本机 HTTP 单服务 + `campus-data:/data` 卷）和 `.dockerignore`；`.env.example` 补充 deploy 变量说明，并提醒公网 HTTPS 不能沿用本地 `APP_COOKIE_SECURE=false`。没有添加已被官方标记为弃用的 `railway.json`。
- **本地验证**：最终重新执行前端生产构建与 `mvnw package`，jar 被重新打包以包含 `PORT` 配置；用 `PORT=18080` + `SPRING_PROFILES_ACTIVE=deploy` + 临时外部数据目录运行 jar。第一轮 HTTP（`APP_COOKIE_SECURE=false`）35 项检查通过；同一数据目录重启并设 `APP_COOKIE_SECURE=true` 后 19 项检查通过（H2 用户和上传图片持久化、`XSRF-TOKEN` 带 Secure、仅暴露 health 等）。**当时没有 Docker build/compose，也没有部署到 Railway 或 Render，仅是本地验证；2026-12-20 已随后实际上线，见下一节。**
- **部署方案与文档**：推荐 Railway Free 单服务 + `/data` 卷（默认域名、目标 ¥0；免费资源/休眠/卷上限需以平台最新界面为准），Render Free 因免费 Web 没有持久盘只宜作临时预览；未购买域名，国内访问与 ICP 等问题需按实际部署地和接入商自行核验。新增 [docs/stage-7.md](docs/stage-7.md)，写明文件、环境变量表、Railway 主步骤、Render 限制、HTTPS/Cookie、验证记录和官方来源。

### 阶段七上线验收补记（2026-12-20）

- **GitHub 与 CI**：仓库 <https://github.com/MIaoYujin1205/campus-market> 已公开，首次验收时 `main` 指向 `e15fb7c`；[Actions run 50481124566](https://github.com/MIaoYujin1205/campus-market/actions/runs/50481124566) 完成状态为 success，`Backend · Java 21` 与 `Frontend · Node 24` 两个 job 均成功。此前“CI 未在远端运行”的表述由这次真实运行结果更新。
- **Railway 实际上线**：用户按阶段七文档在自己账号中完成 GitHub → Railway 部署，Railway deployment `8690950680` 的最新状态为 success，公开默认域名为 <https://campus-market-production-755241d2.up.railway.app/>。
- **线上验收 19 / 19**（临时 Node 脚本只读查询并登录/退出，没有写入商品、订单或用户，脚本不提交）：`http://` → `https://` 301；`/actuator/health` 返回 `UP`，带 HSTS、`X-Content-Type-Options: nosniff`、`X-Frame-Options: DENY`；首页 HTML、入口 `/assets/index-DPmobpIA.js`（1,092,365 bytes）、favicon、`/orders` 与 `/admin` SPA fallback 均为 200；`/api/v1/categories` 返回 7 个正确中文分类；`/api/v1/items?page=1&size=5` 返回 0 条（空库）；匿名 `/api/v1/auth/me` 与 `/api/v1/admin/stats` 为 401；`XSRF-TOKEN` 为 `Secure=true, HttpOnly=false, SameSite=Lax`；README 公开管理员账号登录成功，`JSESSIONID` 为 `Secure=true, HttpOnly=true, SameSite=Lax`，`/auth/me` 为 ADMIN，`/admin/stats` 显示 users=3、items=0、orders=0，退出后 `/auth/me` 回到 401。
- **首次上线时的边界**：未重启或重新部署线上实例来复测卷持久化；`/actuator/env` 未暴露但 `Content-Security-Policy` 与 `Referrer-Policy` 当时未设置，本轮已添加；线上未验证 MySQL，本机也没有执行 Docker 构建或 compose（Railway 的远端构建已成功）；线上数据为空，如需演示请先按 README 步骤准备合成数据。详细记录与后续核验项见 [docs/stage-7.md](docs/stage-7.md)。

### 阶段八已完成

- **首页状态更新**：`frontend/src/views/HomeView.vue` 从阶段五文案更新为阶段八上线版：展示“已上线演示”、八阶段 8 / 8 进度、4 张核心功能卡（复式积分账本、托管交易与退款、评价信用与治理、可验证工程交付）、上线状态标签、面向托管交易的 3 分钟验证路径、GitHub 源码入口与公开演示数据/休眠边界提醒。
- **线上事实追更**：README、`docs/stage-7.md` 与 `docs/compliance.md` 的“未上线/CI 未远端”旧表述更新为实际 GitHub Actions、Railway 部署与 19 项线上验收结果；明确线上是公开演示、空库、未重启验持久化等首次上线时的边界。后续优化已加入 MySQL CI、CSP 与 Referrer-Policy。
- **求职材料**：新增 [docs/stage-8.md](docs/stage-8.md)，包含方向建议、后端/全栈两份简历项目描述、面试 90 秒介绍与技术追问提纲、5 分钟线上/本地演示脚本、投递检查清单和可核验数据口径。
- **验证与文档**：更新阶段八首页截图，重新跑前端单元测试与生产构建、后端 27 项测试、文档链接检查并核对 Git 差异；不改变业务 API、数据库迁移或演示数据模型。

### 交付结论与后续可选改进

八个阶段路线图见 [路线图](#9-路线图)，现已全部完成。项目处于“可公开展示、不可承载真实资金业务”的状态：后续可选改进（跨库迁移与备份、上传内容安全、扩展浏览器测试、更多部署平台验证）列在 [docs/stage-8.md](docs/stage-8.md) 与第 8 节；任何真实充值、提现或交易结算都不在本项目范围内。

## 2. 功能截图（最近一次界面改版：阶段八首页）

截图来自本地 `local` profile。页面顶部的演示声明、演示账号、管理后台的审计提示和“演示边界”说明都在界面中；商品配图是本地测试用合成图片。阶段五截图中的买家“许知夏”、4 件成交商品、1 件待审商品、3 笔已完成订单、4 条评价、1 条已成立举报以及信用分变化来自阶段五浏览器验收临时数据，不是仓库种子；删除 `backend/data` 后重新启动只会有演示账号、分类与内置的 alice 演示积分。订单、积分、评价和举报数据不对应真实交易或真实资金。阶段六和阶段七不改界面，沿用阶段五正式验收截图；阶段八更新首页状态后，重新生成了下方阶段八首页截图，其余功能截图仍沿用阶段五。

<table>
  <tr>
    <td align="center" width="50%"><strong>阶段八首页：全流程已上线与 8 / 8 进度</strong><br/><img src="docs/screenshots/stage8-home.png" alt="阶段八首页" width="560"></td>
    <td align="center" width="50%"><strong>我的订单：已完成订单的双向评价入口与已评价状态</strong><br/><img src="docs/screenshots/stage5-orders-review.png" alt="订单评价" width="560"></td>
  </tr>
  <tr>
    <td align="center" width="50%"><strong>管理后台总览：待办、核心数据与近 7 天趋势</strong><br/><img src="docs/screenshots/stage5-admin-dashboard.png" alt="管理后台总览" width="560"></td>
    <td align="center" width="50%"><strong>信用记录：演示信用分、规则与不可变变动流水</strong><br/><img src="docs/screenshots/stage5-credit.png" alt="信用记录" width="560"></td>
  </tr>
</table>

更多阶段五截图：[消息通知（初始 7 条未读与顶栏角标）](docs/screenshots/stage5-notifications.png)、[订单评价弹窗](docs/screenshots/stage5-review-dialog.png)、[举报提交成功](docs/screenshots/stage5-report.png)、[管理员举报处理详情](docs/screenshots/stage5-admin-reports.png)、[匿名访问用户公开主页（评价均分与信用分）](docs/screenshots/stage5-public-user.png)。完整阶段五验收见 [docs/stage-5.md](docs/stage-5.md)。阶段五临时 Playwright 脚本（未纳入仓库）的 91 项断言全部通过，页面错误 0，2 条预期匿名会话 401 console error 已被单独归类。

<details>
<summary>查看阶段四截图：订单托管、交付确认与退款审核</summary>

<table>
  <tr>
    <td align="center" width="50%"><strong>阶段四首页：订单托管、积分支付与退款审核</strong><br/><img src="docs/screenshots/stage4-home.png" alt="阶段四首页" width="560"></td>
    <td align="center" width="50%"><strong>我的订单：多状态订单、联系方式与状态日志</strong><br/><img src="docs/screenshots/stage4-orders.png" alt="我的订单" width="560"></td>
  </tr>
  <tr>
    <td align="center" width="50%"><strong>商品详情：用模拟积分购买</strong><br/><img src="docs/screenshots/stage4-item-buy.png" alt="商品详情积分购买" width="560"></td>
    <td align="center" width="50%"><strong>订单管理：状态筛选、退款审核与订单号搜索</strong><br/><img src="docs/screenshots/stage4-admin-orders.png" alt="订单管理" width="560"></td>
  </tr>
</table>

阶段四截图里的 4 件商品、买家“周予安”及其 6 笔订单来自阶段四浏览器验收临时数据，不是仓库种子；管理员展开退款订单的详情与状态日志见 [stage4-admin-detail.png](docs/screenshots/stage4-admin-detail.png)。完整阶段四验收见 [docs/stage-4.md](docs/stage-4.md)。阶段四浏览器验收的 140 项断言全部通过，1 条预期匿名会话 401 console error 已明确排除。

</details>

<details>
<summary>查看阶段三截图：积分账本与模拟充提</summary>

<table>
  <tr>
    <td align="center" width="50%"><strong>阶段三首页：积分账本与模拟充提</strong><br/><img src="docs/screenshots/stage3-home.png" alt="阶段三首页" width="560"></td>
    <td align="center" width="50%"><strong>积分账户：余额概览、模拟充提、申请与流水</strong><br/><img src="docs/screenshots/stage3-points.png" alt="积分账户" width="560"></td>
  </tr>
  <tr>
    <td align="center" width="50%"><strong>积分审核：充值/提现申请、状态与驳回原因</strong><br/><img src="docs/screenshots/stage3-admin-points.png" alt="积分审核" width="560"></td>
    <td align="center" width="50%"><strong>驳回模拟充值申请：驳回原因必填</strong><br/><img src="docs/screenshots/stage3-admin-reject.png" alt="驳回模拟充值申请" width="560"></td>
  </tr>
</table>

</details>

<details>
<summary>查看阶段二截图：发布商品、详情、我的商品与审核</summary>

<table>
  <tr>
    <td align="center" width="50%"><strong>阶段二首页</strong><br/><img src="docs/screenshots/stage2-home.png" alt="阶段二首页" width="560"></td>
    <td align="center" width="50%"><strong>商品广场：筛选、搜索与分页</strong><br/><img src="docs/screenshots/stage2-items.png" alt="商品广场" width="560"></td>
  </tr>
  <tr>
    <td align="center" width="50%"><strong>商品详情：图片切换、公开信息与隐私提示</strong><br/><img src="docs/screenshots/stage2-item-detail.png" alt="商品详情" width="560"></td>
    <td align="center" width="50%"><strong>发布商品：信息填写与图片上传</strong><br/><img src="docs/screenshots/stage2-item-form.png" alt="发布商品" width="560"></td>
  </tr>
  <tr>
    <td align="center" width="50%"><strong>编辑被驳回的商品：原因提示与重新提交</strong><br/><img src="docs/screenshots/stage2-item-edit.png" alt="编辑商品" width="560"></td>
    <td align="center" width="50%"><strong>我的商品：在售、驳回与待审核状态</strong><br/><img src="docs/screenshots/stage2-my-items.png" alt="我的商品" width="560"></td>
  </tr>
  <tr>
    <td align="center" width="50%"><strong>商品审核：待审核行的通过/驳回操作</strong><br/><img src="docs/screenshots/stage2-admin-review.png" alt="商品审核待处理" width="560"></td>
    <td align="center" width="50%"><strong>商品审核：审核结果与驳回原因</strong><br/><img src="docs/screenshots/stage2-admin-items.png" alt="商品审核结果" width="560"></td>
  </tr>
</table>

</details>

阶段一界面截图保留在 `docs/screenshots/stage1-*.png`，对应说明见 [阶段一交付说明](docs/stage-1.md)；阶段二和阶段三详细交接见 [阶段二交付说明](docs/stage-2.md) 与 [阶段三交付说明](docs/stage-3.md)。

## 3. 技术选型

| 层次 | 选型 | 本次验证版本 | 选择原因 |
| --- | --- | --- | --- |
| 语言 | Java 21 LTS | 21.0.11 | 目标方向是后端/全栈；Java 后端岗位需求大，适合展示工程能力。已学过的 C/C++、SQL 课程基础有助于理解类型、SQL 和内存/并发，但需要补 JVM 生态 |
| 后端框架 | Spring Boot | 4.2.1 | 主流 Java Web 框架，安全、校验、测试生态完整；演示事务、统一响应和分层结构 |
| 认证/安全 | Spring Security | 7.2.1 | 不自写登录鉴权；使用成熟的 Session、CSRF、密码编码与访问控制 |
| ORM | MyBatis-Plus | 3.5.19 | SQL 和表结构清晰可见，适合数据库基础展示；Boot 4 使用专用 `mybatis-plus-spring-boot4-starter` |
| 数据库迁移 | Flyway | Spring Boot 托管 | 表结构有版本记录；V2 增量迁移接入商品与图片表，V3 增量迁移接入积分账本与充提申请表，V4 增量迁移接入订单与状态日志，V5 增量迁移接入评价、信用分流水、举报与通知 |
| 本地数据库 | H2（MODE=MySQL） | 2.5.252 | 本地启动零外部依赖，适合没有 Docker/MySQL 的 Windows 环境 |
| 兼容性测试 | MySQL | 8.4 | CI 启动临时服务，使用 `mysql` profile 执行 Flyway 迁移及完整后端测试 |
| 文件存储 | 本地磁盘 + `/uploads/**` 静态映射 | 本地 `./data/uploads`；deploy 默认 `/data/uploads` | 跑通上传校验、权限和审核闭环；阶段七 deploy profile 与 `docker-compose` 已把上传目录放进 `/data` 单一持久卷，2026-12-20 已随服务在 Railway 上线；仍是单机单卷演示，受 Railway Free 0.5GB 卷上限约束，未重启复测线上持久化 |
| 前端 | Vue 3 + Vite + Element Plus + Pinia + Vue Router + Axios | Vue 3.5.48 / Vite 8.4.4 / Element Plus 2.14.10 / Pinia 4.1.1 / Vue Router 5.7.6 / Axios 1.22.0 | 能展示完整产品，又不会把学习重点全部压在复杂前端工程上；当前使用 JavaScript |
| 积分记账 | 自研复式记账服务（MyBatis-Plus 事务 + 行锁） | 无额外依赖 | 用交易、分录、账户余额三表展示事务、幂等和账户一致性；不引入外部账务系统或消息队列 |
| 测试（后端） | JUnit Jupiter + MockMvc + Spring Security Test | 43 个后端测试通过 | 用真实 Cookie/CSRF/Session 流程验证鉴权、隐私、图片校验、商品状态流转、充提审核、提现冻结/解冻、订单托管与退款、双向评价与信用分、举报审核、通知隔离和统计接口，以及每步账本平衡，而不是只测方法返回值 |
| 测试（前端） | Vitest 5.1.2 | 3 个测试文件、14 个单元测试通过 | Node 环境覆盖标签回退/时间格式、路由访问决策与通知未读 store；前端逻辑不依赖真实浏览器也能回归 |
| 构建与工具 | Maven Wrapper、npm、Git、Vite 8（Rolldown） | Maven Wrapper 3.3.4 / Node ≥ 22.12.0；本机 Node 24.21.0 | 不依赖本机安装的 Maven；Windows 环境已验证；Vite 8 支持路由异步 chunk |
| 持续集成 | [GitHub Actions](.github/workflows/ci.yml) | H2 与恢复演练、MySQL 8.4、前端单测与构建、Chromium 三条用例 | push / PR 到 main 或手动触发，失败时保留 Surefire 报告或 Playwright 跟踪文件 |
| 部署（已上线） | Railway Free 默认域名；单服务 + `/data` 卷为主，Render Free 仅临时预览 | `Dockerfile` + `backend/src/main/resources/application-deploy.yml`；2026-12-20 Railway 远端构建/部署成功，线上验收 19 / 19；本地 deploy jar 冒烟 35 + 19 项通过；MySQL 与线上重启持久化未复测 | 0 元预算优先；`PORT`、卷内 H2 + uploads、HTTPS 下默认 Secure Cookie 已配置并在线上验证 301/HSTS/Secure Cookie。具体计划、免费额度、休眠、卷上限/有效期与国内访问需按账号和平台最新政策核验 |

**为什么主投后端/全栈，而不是纯前端？** 目标岗位还未最终确定，但后端与全栈方向能配合已有的 C/C++、SQL、数据结构、网络和操作系统课程基础，也更能用一个项目讲清楚数据一致性、权限、事务和部署。前端在本项目中负责把流程完整呈现出来，后续如果求职方向偏前端，这个项目也可以扩展为完整全栈展示，但当前阶段不追求前端技术堆砌。

**刻意的取舍：**

- 不引入 Redis、Elasticsearch、消息队列、微服务、JWT，现阶段用单进程模块化单体就能把问题讲清楚
- 本地默认 H2 而不是强制 Docker/MySQL，降低启动门槛；阶段七 deploy 也用单卷内 H2 文件库，不为免费演示引入外部 MySQL，独立的 MySQL 8.4 服务仅用于 CI 回归
- 登录态使用 Session 而不是 JWT：单体同源应用更容易做到服务端立即失效（暂停/封禁账号后旧会话马上失效）
- 图片先落本地磁盘并通过 `/uploads/**` 提供访问，接口保持为 `FileAssetService` / `file_assets` 表；阶段七把它放进 `/data` 持久卷单实例演示，未接对象存储
- 商品状态流转使用数据库行锁（`SELECT ... FOR UPDATE`）保证同一商品的审核/编辑/上下架不并发覆盖；暂不引入版本号、事件总线等更复杂的机制
- 订单在事务内锁订单行并约束商品状态；下单锁商品并置为 `RESERVED`，支付、退款和确认结算复用积分账本的幂等键（如 `ORDER_PAY:<orderId>`）避免重复入账；15 分钟未支付取消和交付满 7 天自动确认由应用内 `@Scheduled` 任务执行，没有引入消息队列
- 评价与举报审核在事务内锁定订单行或举报行；信用分调整另锁用户行，并用 `REVIEW:<reviewId>`、`REPORT:<reportId>` 幂等键写入 `credit_score_logs`，重复请求不会重复加减分；通知写 `notifications` 表，管理统计实时聚合，不引入外部消息队列或搜索引擎
- 前端路由按页面 `import()` 拆成异步 chunk，把 `beforeEach` 登录/管理员/guestOnly 判断抽成纯函数 `resolveNavigation` 以便单测；Element Plus 按需引入，Playwright 对首页资源总量、成交与退款做回归
- 积分采用复式记账：每笔交易写入 `points_transactions`，每个账户的变动写入 `points_ledger_entries`（含变动后余额），并在同一事务中更新 `points_accounts`；分录之和必须为 0，账户按 id 升序加锁，交易/审核使用唯一幂等键避免重复入账
- “可用积分”与“可提现额度”是两套约束：订单支付优先使用充值积分，再扣销售所得。可提现额度只包含可用余额中剩余的销售所得。充值不增加额度，退款按原订单的积分来源恢复，提现申请先冻结，驳回后解冻
- 先写集成测试和验收脚本，再继续增加功能；每阶段能运行、能演示、能解释

**预算约束：** 学习和演示流程以 0 元为目标，不购买域名或付费服务；阶段七按 2026-12-19 的官方文档核对了 Railway Free（主方案，单服务 + `/data` 卷）和 Render Free（免费 Web 无持久盘，只宜临时预览），并已使用 Railway 默认域名上线。具体账号的计费计划、免费额度、休眠、卷/数据库有效期、国内访问与备案等仍以控制台和最新官方信息为准。

> **版本时效性：** 上述版本是在 2026-12-19 的 Windows 开发环境实际验证过的组合。Spring Boot 4.x 与部分旧教程/旧 starter 不兼容，升级前请先查官方支持矩阵；阶段七的部署平台信息按 2026-12-19 官方文档核对，并于 2026-12-20 在 Railway 实际部署验证；免费额度、平台条款、Docker 基础镜像与国内备案政策均可能变化，使用前请重新核验。

## 4. 架构与关键流程

当前是**模块化单体**：一个 Spring Boot 进程同时提供 `/api/v1` 接口、构建后的 Vue 静态页面和 `/uploads/**` 图片访问；开发时 Vite 运行在 5173，并把 `/api` 与 `/uploads` 代理到 8080。

```mermaid
flowchart LR
    Browser["浏览器<br/>Vue 3 + Element Plus"]
    subgraph BE["Spring Boot 应用"]
        Static["静态前端 / SPA 路由"]
        Security["Spring Security<br/>Session + CSRF"]
        API["REST API /api/v1"]
        Service["Service / 事务 / 状态机"]
        PointsService["PointsService<br/>积分摘要 / 模拟充提 / 审核"]
        OrderService["OrderService<br/>订单状态机 / 托管支付 / 退款"]
        Scheduler["OrderMaintenanceScheduler<br/>超时取消 / 自动确认"]
        ReviewService["ReviewService<br/>双向评价 / 信用分规则"]
        ReportService["ReportService<br/>举报 / 管理员审核"]
        CreditService["CreditService<br/>信用分 / 幂等流水"]
        NotificationService["NotificationService<br/>站内通知 / 未读"]
        StatsService["AdminStatsService<br/>实时统计 / 近7天趋势"]
        Ledger["PointsLedgerService<br/>复式账本 / 行锁 / 幂等"]
        Mapper["MyBatis-Plus Mapper"]
        FileService["FileAssetService<br/>格式/尺寸校验、落盘"]
        Uploads["WebConfig<br/>/uploads/** 静态映射"]
        Flyway["Flyway 迁移"]
    end
    DB[("H2（local）<br/>MySQL（mysql profile）")]
    Disk[("本地磁盘<br/>./data/uploads")]
    Browser -->|"GET / 和静态资源"| Static
    Browser -->|"GET /uploads/**"| Uploads
    Browser -->|"JSON + Cookie"| Security
    Security --> API
    API --> Service
    API --> PointsService
    API --> OrderService
    Service --> Mapper
    PointsService --> Ledger
    PointsService --> Mapper
    OrderService --> Ledger
    OrderService --> Mapper
    API --> ReviewService
    API --> ReportService
    API --> NotificationService
    API --> StatsService
    ReviewService --> CreditService
    ReviewService --> NotificationService
    ReportService --> CreditService
    ReportService --> NotificationService
    CreditService --> Mapper
    NotificationService --> Mapper
    StatsService --> Mapper
    Scheduler --> OrderService
    Ledger --> Mapper
    Mapper --> DB
    Service --> FileService
    FileService --> Mapper
    FileService --> Disk
    Uploads --> Disk
    Flyway --> DB
```

登录/CSRF 流程（阶段一，简化示意）：

```mermaid
sequenceDiagram
    participant B as 浏览器
    participant S as Spring Security
    participant A as AuthController
    participant D as users 表
    B->>S: GET /api/v1/auth/csrf
    S-->>B: Set-Cookie XSRF-TOKEN
    B->>S: POST /api/v1/auth/login<br/>Header: X-XSRF-TOKEN
    S->>A: CSRF 校验通过
    A->>D: 按邮箱查询用户
    A->>A: BCrypt 校验 + 登录失败计数
    A-->>B: Set-Cookie JSESSIONID（HttpOnly）+ UserMe
```

商品状态机（阶段二基础 + 阶段四交易状态，简化示意；`RESERVED` / `SOLD` 不能编辑或删除）：

```mermaid
stateDiagram-v2
    [*] --> PENDING: 发布 / 编辑保存
    PENDING --> ON_SALE: 管理员通过
    PENDING --> REJECTED: 管理员驳回（原因必填）
    ON_SALE --> OFF_SHELF: 卖家下架
    OFF_SHELF --> PENDING: 重新提交 / 编辑保存
    REJECTED --> PENDING: 重新提交 / 编辑保存
    ON_SALE --> PENDING: 编辑保存
    ON_SALE --> RESERVED: 买家下单
    RESERVED --> ON_SALE: 取消 / 退款通过
    RESERVED --> SOLD: 确认收货 / 自动确认
    SOLD --> [*]
    PENDING --> DELETED: 卖家软删除
    ON_SALE --> DELETED: 卖家软删除
    OFF_SHELF --> DELETED: 卖家软删除
    REJECTED --> DELETED: 卖家软删除
  DELETED --> [*]
```

模拟充提流程（阶段三，简化示意）：

```mermaid
sequenceDiagram
    participant U as 用户
    participant P as PointsService
    participant A as 管理员
    participant L as PointsLedgerService
    U->>P: 提交模拟充值或提现申请
    Note over P: 充值只登记 PENDING<br/>提现先冻结 AVAILABLE → FROZEN
    P-->>U: 申请已进入待审核，余额不变或已冻结
    A->>P: 审核通过或驳回并填写原因
    P->>L: 写入对应交易与分录
    Note over L: 每笔分录之和为 0<br/>同一事务内更新账户余额
    L-->>P: 交易、分录与余额更新完成
```

订单状态与托管结算（阶段四，简化示意）：

```mermaid
stateDiagram-v2
    [*] --> CREATED: 买家下单（商品 RESERVED）
    CREATED --> PAID: 买家支付 ORDER_PAY 买家AVAILABLE→ESCROW
    CREATED --> CANCELLED: 买家取消 / 15 分钟超时
    PAID --> DELIVERED: 卖家标记交付
    DELIVERED --> COMPLETED: 买家确认收货 / 交付满7天自动确认 ORDER_SETTLE ESCROW→卖家AVAILABLE
    PAID --> REFUNDING: 买家申请退款
    DELIVERED --> REFUNDING: 买家申请退款
    REFUNDING --> REFUNDED: 卖家或管理员同意 ORDER_REFUND ESCROW→买家AVAILABLE
    REFUNDING --> PAID: 驳回（未交付）
    REFUNDING --> DELIVERED: 驳回（已交付）
    CANCELLED --> [*]
    COMPLETED --> [*]
    REFUNDED --> [*]
```

每次状态变化都会写入 `order_status_logs`（操作者、动作、前后状态与备注）；下单时商品置为 `RESERVED`，取消或退款成功后恢复 `ON_SALE`，完成时商品变为 `SOLD`。自动维护由 `OrderMaintenanceScheduler` 定时调用；管理员审核退款时还会写入 `admin_audit_logs`。

阶段五评价、举报、信用分与通知（简化示意）：

```mermaid
flowchart LR
    O["COMPLETED 订单"] -->|"买卖双方各评价对方一次<br/>1–5 星，文字 0–300 字"| R["ReviewService"]
    R -->|"4–5 星 +1 / 3 星 0 / 1–2 星 −2"| C["CreditService<br/>锁用户行 + 幂等键"]
    C --> CL["credit_score_logs / users.credit_score"]
    R -->|"REVIEW_RECEIVED"| N["NotificationService / notifications"]
    P["POST /reports（PENDING）"] --> A["管理员审核<br/>/admin/reports/{id}/review"]
    A -->|"UPHELD：目标用户 −5 分"| C
    A -->|"写 REPORT_REVIEW 审计"| AUDIT["admin_audit_logs"]
    A -->|"REPORT_HANDLED"| N
    O -->|"支付 / 交付 / 完成 / 退款等事件"| N
    A -->|"DISMISSED：不扣分，也保存处理说明"| N
```

评价只允许已完成订单的买卖双方互评，每笔订单每人一次评分；举报由管理员人工审核，不自动下架或封禁；通知只面向接收者本人；`/admin/stats` 实时汇总各类待办与近 7 天趋势。信用分仅用于演示规则，不是征信评分或平台处罚决定。

关键安全/隐私设计：

- **CSRF 双提交 Cookie**：Session Cookie 为 `HttpOnly`、`SameSite=Lax`；CSRF Cookie `XSRF-TOKEN` 需要由前端 JS 读取，所以不设为 HttpOnly，前端把值放进 `X-XSRF-TOKEN` 请求头。无 token 的写请求返回 403。
- **密码**：BCrypt 哈希；登录失败统一使用“邮箱或密码错误，或账号不可用”，避免通过错误文案枚举账号。
- **登录限流**：同一邮箱 15 分钟内最多 5 次失败，超过后返回 429；防刷状态使用 Caffeine 内存缓存。
- **学号隐私**：学号先规范化（去空格/连字符、转大写），再用带 pepper 的 HMAC-SHA256 存储；页面只显示首尾掩码。相同学号只能绑定一个账号。
- **邮箱验证码**：6 位数字，HMAC 绑定“用户 + 学号哈希 + 验证码”；10 分钟有效、最多 5 次尝试、60 秒重发限制、同一 IP 每小时最多 30 次。**演示模式下验证码直接返回给页面，不发送真实邮件**；`demo-mode=false` 时发送接口会明确返回 503，避免误以为有真实邮箱能力。
- **封禁立即生效**：`ActiveUserFilter` 对每个已认证请求回查账号状态，BANNED 账号的旧 Session 立即失效。管理员不能封禁自己或管理员账号，变更写入 `admin_audit_logs`。
- **商品可见性**：公开搜索只查 `ON_SALE` 且卖家 ACTIVE 的商品；公开详情只对在售商品展示，卖家本人可查看自己的未删除商品，管理员可查看全部状态（含 DELETED）；被封禁卖家的商品自动从公开结果隐藏。
- **商品权限与审核**：写接口除 CSRF 外还要求登录；编辑、下架、重新提交和删除只允许卖家本人；管理员接口要求 ROLE_ADMIN。管理员只能审核 PENDING 商品，不能审核自己发布的商品；驳回必须填写原因；每次审核写入 `admin_audit_logs`。
- **图片上传边界**：仅 JPG/PNG，按文件头魔数识别，单张大小/边长/像素数上限、每用户每小时上传次数限制、每商品最多 5 张；原文件名会清洗，磁盘使用 UUID 文件名，落库失败会删除已写入的文件。`/uploads/**` 是公开静态地址，当前不做病毒扫描、EXIF 清理或内容审核。
- **积分一致性与权限**：积分账户按用户/平台与桶区分；每次记账在单个事务中插入交易、写入各账户分录并更新余额，账户按 id 升序加行锁；分录和为 0、金额必须为正、除 ISSUE 外账户余额不得为负。交易幂等键唯一，重复审核遇到非 PENDING 申请返回 409，不会二次入账。
- **模拟充提与防套现**：充值申请只有经管理员通过才把模拟积分从 ISSUE 记入用户 AVAILABLE；提现锁定可用账户后，按分录顺序核算剩余销售所得并冻结，审核通过后从 FROZEN 结算，驳回则解冻回 AVAILABLE；充值积分不计入可提现额度，不提供用户间转账；管理员不能审核自己的充值/提现申请，审核原因与动作写入 `admin_audit_logs`。
- **演示模式边界**：模拟充提的提交与审核接口只在 `app.demo-mode=true` 时可用，且不调用支付渠道、不收集银行卡、不产生真实扣款或打款；`app.demo-mode=false` 时模拟充提提交/审核返回 503（历史记录的只读查询不因此禁用）。演示种子给 alice 的 200 积分是本地演示销售所得（无真实订单），不是真实收入。
- **公开主页与公开商品的最小化返回**：公开主页不返回邮箱/学号/联系方式/账号状态；公开商品详情只返回卖家公开资料，不返回联系方式。
- **订单权限、审核与联系方式**：我的订单列表只返回本人作为买家或卖家的订单；详情仅订单参与者和管理员可看；写动作按角色与当前状态守卫（支付/取消/确认仅买家，交付仅卖家，退款申请仅买家，卖家审核仅该订单卖家，管理员审核要求 ROLE_ADMIN 且不能审核自己参与的订单）。只有订单状态在 `PAID / DELIVERED / REFUNDING / COMPLETED` 时，详情和列表才向买家、卖家返回双方联系方式；未支付、取消、退款后及管理员非参与方不返回，公开商品页永不返回联系方式。
- **评价与信用分**：只有 `COMPLETED` 订单的买卖双方可评价对方，每订单每人一次；评分 1–5 星、文字 ≤300 字。信用分计算完全在服务端完成，按 `REVIEW:<reviewId>` / `REPORT:<reportId>` 幂等写 `credit_score_logs`，并限制在 0–150；前端只展示结果，信用分只是演示规则，不是真实征信。
- **举报与审核**：只能举报公开在售且卖家正常的商品或正常用户，目标不可见时统一返回 404，不能举报自己或自己的商品；同一举报人对同一对象已有 PENDING 举报时返回 409，每日最多提交 5 条（超出 429）。管理员接口要求 ROLE_ADMIN，且不能处理自己提交或目标归属自己的举报；仅 UPHELD 时扣目标用户 5 分并写 `REPORT_REVIEW` 审计，DISMISSED 不扣分但同样记录处理说明，二者都通知举报人。举报成立不自动下架或封禁。
- **通知与统计隐私**：通知列表、未读数、标为已读都只按当前登录用户过滤，访问他人通知返回 404；公开评价列表只返回公开资料，不含邮箱、学号或联系方式；`/api/v1/admin/reports` 与 `/api/v1/admin/stats` 仅管理员可访问。
- **统一错误与校验**：请求校验、401/403、400 参数/上传错误、409 冲突、404、429 和 500 都返回统一 JSON 结构；生产环境隐藏白标错误页和堆栈。

> 上述机制中，MockMvc 集成测试已验证：CSRF、登录/注册、资料与隐私、校园验证码、管理员权限/封禁/审计、重复登录失败限流、图片上传校验/越权/重复图片、商品状态流转、公开搜索与卖家隐私、管理员不能审核自己的商品、被封禁卖家的商品隐藏，阶段三的新用户零余额、演示种子、充值审核、提现冻结/解冻/结算、重复审核防护、幂等、额度限制与账本平衡，阶段四的下单锁商品、订单状态/权限守卫、支付托管、交付确认结算、卖家/管理员退款审核与自审拦截、审计日志、未支付余额不足、超时取消和自动确认，以及阶段五的双向评价与信用分、重复评价拦截、举报每日限额与自审拦截、举报成立扣分/审计/通知、通知隔离与已读状态、管理员统计权限和趋势字段。

## 5. 数据库与 API

### 5.1 当前数据库表（Flyway V1–V5）

迁移文件：

- [V1__init_users_and_campus.sql](backend/src/main/resources/db/migration/V1__init_users_and_campus.sql)
- [V2__init_items_and_media.sql](backend/src/main/resources/db/migration/V2__init_items_and_media.sql)
- [V3__init_points_and_requests.sql](backend/src/main/resources/db/migration/V3__init_points_and_requests.sql)
- [V4__init_orders.sql](backend/src/main/resources/db/migration/V4__init_orders.sql)
- [V5__init_reviews_reports_notifications.sql](backend/src/main/resources/db/migration/V5__init_reviews_reports_notifications.sql)

| 表 | 用途 | 关键约束/字段 |
| --- | --- | --- |
| `users` | 用户、角色、账号状态、校园认证状态、资料、联系方式、信用分 | `email` 唯一、`student_id_hash` 唯一；密码只存哈希 |
| `campus_verification_requests` | 每次发送验证码的记录 | `user_id` 外键；存学号哈希/掩码、验证码哈希、状态、尝试次数、过期时间、请求 IP |
| `admin_audit_logs` | 管理员操作审计 | `admin_id` 外键；`action_type`、目标类型/ID、详情、时间 |
| `categories` | 商品分类（V2 预置 7 条） | `name` 唯一；`sort_order`、`enabled` |
| `file_assets` | 上传图片的元数据 | `uploader_id` 外键、`storage_key` 唯一、原始名、类型、大小、创建时间 |
| `items` | 商品主体与审核状态 | `seller_id` / `category_id` 外键；`price_points > 0`；状态、驳回原因、审核管理员、审核时间、创建/更新时间 |
| `item_images` | 商品与图片的关联 | `item_id` / `file_asset_id` 外键；排序；唯一约束（item, file） |
| `points_accounts` | 积分账户与余额桶 | `owner_type`（USER / PLATFORM）、`owner_id`、`bucket`（AVAILABLE / FROZEN / ESCROW / ISSUE）、`balance`；三类字段唯一；除 ISSUE 外余额不得为负；平台账户 `owner_id=0` |
| `points_transactions` | 每笔积分交易的头 | `txn_no` 唯一、`idempotency_key` 唯一、交易类型、正数金额、引用类型/ID、备注、时间 |
| `points_ledger_entries` | 每笔交易对单个账户的分录 | `transaction_id` / `account_id` 外键；有符号 `amount`、`balance_after`；交易+账户唯一；非零金额 |
| `recharge_requests` | 模拟充值申请与审核 | 用户、金额 1–100000、PENDING/APPROVED/REJECTED、驳回原因、审核人与时间、`client_request_id`；用户+请求号唯一 |
| `withdraw_requests` | 模拟提现申请与审核 | 字段同充值申请；申请时把 AVAILABLE 冻结到 FROZEN，审核通过后记入 ISSUE，驳回则解冻回 AVAILABLE |
| `orders` | 订单、托管状态与时间戳 | `order_no` 唯一；`buyer_id` / `seller_id` / `item_id` 外键；`amount > 0`；`status`；取消/退款原因、审核备注与各状态时间戳 |
| `order_status_logs` | 订单状态变更日志 | `order_id` 外键；`from_status`（首次可空）、`to_status`、`operator_id`（系统动作可空）、`action`、`note`、`created_at` |
| `reviews` | 订单的买卖双方双向评价 | `order_id`、`reviewer_id`、`reviewee_id` 外键；`rating` 1–5 的 CHECK；`content` ≤300；唯一 `(order_id, reviewer_id)` 保证每订单每人只评一次 |
| `credit_score_logs` | 演示信用分变动流水 | `user_id` 外键；`delta`、`score_before`、`score_after`、原因、引用类型/ID、`idempotency_key` 唯一、说明、时间 |
| `reports` | 对商品/用户的举报及管理员处理 | 举报人、对象类型/ID 与归属用户；原因、说明 5–500 字、状态 `PENDING/UPHELD/DISMISSED`、处理说明/处理人/时间 |
| `notifications` | 站内通知与已读状态 | `user_id` 外键；类型、标题、内容、跳转链接、`read_at`（未读为 NULL）、创建时间 |

当前共有这 18 张表。V3 的积分账本采用“账户 + 交易头 + 账户分录 + 申请单”的复式结构：`points_accounts.balance` 是随交易原子更新的余额，`points_ledger_entries` 记录每个账户的有符号变动和变动后余额，同一交易的分录之和必须为 0；账户按 id 升序加行锁，非 ISSUE 桶不得为负。V4 的订单采用“订单 + 状态日志”：`orders` 保存买卖双方、商品、金额、当前状态、原因与各阶段时间戳，`order_status_logs` 追加记录每次状态变化（谁通过什么动作从哪个状态到了哪个状态）；订单视图中的商品标题/封面来自当前商品及首图，不是历史快照。V5 的评价、举报、通知和信用分流水均为独立增量表：`reviews` 以 `(order_id, reviewer_id)` 唯一约束防重复评价，`credit_score_logs` 以幂等键防重复加减分，`reports` 保存举报及管理员处理记录，`notifications` 保存收件人、已读时间与站内跳转链接；图片二进制不在数据库里，而是存在本地上传目录，`file_assets` 记录元数据。

### 5.2 阶段一 API（前缀 `/api/v1`）

统一响应结构为 `{ code, message, data }`；分页响应为 `{ items, page, size, total }`。除 `GET` 外的写接口需要携带 `X-XSRF-TOKEN` 请求头。

| 方法 | 路径 | 访问要求 | 说明 |
| --- | --- | --- | --- |
| GET | `/auth/csrf` | 公开 | 获取 CSRF token 与 Cookie |
| POST | `/auth/register` | 公开 + CSRF | 注册；邮箱、密码、昵称校验 |
| POST | `/auth/login` | 公开 + CSRF | 登录；设置 Session Cookie |
| POST | `/auth/logout` | 公开 + CSRF | 清理 Session |
| GET | `/auth/me` | 已登录 | 当前用户信息 |
| GET | `/users/{id}` | 公开 | 公开主页（无邮箱/学号/联系方式） |
| PATCH | `/users/me` | 已登录 + CSRF | 昵称必填，学校、专业、年级与简介传空白字符串可清空，省略或传 null 保留原值 |
| PUT | `/users/me/contact` | 已登录 + CSRF | 整体替换微信、QQ 和手机号，空白、null 或省略的字段会清空。订单再次查询时读取最新联系方式 |
| POST | `/campus/verification-codes` | 已登录 + CSRF | 发送模拟验证码（仅演示模式） |
| POST | `/campus/verify` | 已登录 + CSRF | 提交学号与验证码，完成模拟认证 |
| GET | `/admin/users` | ADMIN | 分页搜索用户 |
| PATCH | `/admin/users/{id}/status` | ADMIN + CSRF | 封禁/解封普通用户 |

### 5.3 阶段二商品 API（前缀 `/api/v1`，新增 12 条）

| 方法 | 路径 | 访问要求 | 说明 |
| --- | --- | --- | --- |
| GET | `/categories` | 公开 | 返回启用的商品分类 |
| GET | `/items` | 公开 | 搜索商品；`keyword/categoryId/minPoints/maxPoints/sort/page/size`，默认 `page=1&size=12`；只返回 ON_SALE 且卖家 ACTIVE 的商品 |
| GET | `/items/mine` | 已登录 | 我的商品分页；排除 DELETED，按最近更新排序 |
| GET | `/items/{id}` | 公开 / 可选登录 | 公开只返回 ON_SALE；卖家本人可看自己的未删除商品；管理员可看全部状态；管理员和卖家不会在公开接口拿到他人联系方式 |
| POST | `/files/images` | 已登录 + CSRF | 上传单张图片（multipart，part 名 `file`）；201 返回 `FileAssetView`；JPG/PNG、单张 ≤5MB、最多 4096px/1600 万像素、每用户每小时最多 30 次 |
| POST | `/items` | 已登录 + CSRF | 新建商品（JSON，`imageIds` 1–5 个本人上传的图片），201 返回 `ItemDetail`；进入 PENDING |
| PUT | `/items/{id}` | 卖家本人 + CSRF | 编辑商品；仅本人、非 DELETED；保存后回到 PENDING，并清空旧审核信息 |
| POST | `/items/{id}/off-shelf` | 卖家本人 + CSRF | 下架；只允许 ON_SALE → OFF_SHELF |
| POST | `/items/{id}/submit` | 卖家本人 + CSRF | 重新提交审核；只允许 OFF_SHELF / REJECTED → PENDING |
| DELETE | `/items/{id}` | 卖家本人 + CSRF | 软删除；进入 DELETED，返回 `data=null` |
| GET | `/admin/items` | ADMIN | 管理后台分页查询；`status/keyword/page/size`，默认 `page=1&size=20`；不传 status 时排除 DELETED；关键词只匹配标题 |
| POST | `/admin/items/{id}/review` | ADMIN + CSRF | 审核 PENDING 商品；请求字段为 `decision`（`APPROVE` 或 `REJECT`）和 `reason`；驳回必须填写原因；管理员不能审核自己发布的商品；写入审计日志 |

阶段一、阶段二接口合计 24 条（阶段一 12 条 + 阶段二 12 条），另有 `/actuator/health` 和 `/uploads/**` 静态图片访问。完整请求/响应字段、错误状态、状态机和验收记录见 [docs/stage-2.md](docs/stage-2.md)；阶段一字段见 [docs/stage-1.md](docs/stage-1.md)。

### 5.4 阶段三积分 API（前缀 `/api/v1`，新增 10 条）

| 方法 | 路径 | 访问要求 | 说明 |
| --- | --- | --- | --- |
| GET | `/points/me` | 已登录 | 积分摘要：`available/frozen/total/withdrawable/settledIncome/pendingRecharge/pendingWithdraw/demoMode` |
| GET | `/points/transactions` | 已登录 | 按交易分页，默认 `page=1&size=12`；`entries` 只包含本人账户的分录与变动后余额 |
| GET | `/points/recharges` | 已登录 | 我的模拟充值申请，分页默认 `size=10` |
| POST | `/points/recharges` | 已登录 + CSRF | 创建模拟充值申请（201，PENDING，不增加余额）；`amount` 1–100000，可选 `clientRequestId` ≤80 用于幂等 |
| GET | `/points/withdrawals` | 已登录 | 我的模拟提现申请，分页默认 `size=10` |
| POST | `/points/withdrawals` | 已登录 + CSRF | 创建模拟提现申请（201）；校验可提现额度并冻结 AVAILABLE → FROZEN；`amount` 1–100000，可选 `clientRequestId` |
| GET | `/admin/points/recharges` | ADMIN | 管理员分页查询充值申请；`status/keyword/page/size`，默认 `size=20`；关键词匹配用户昵称或邮箱 |
| POST | `/admin/points/recharges/{id}/review` | ADMIN + CSRF | 审核充值申请；请求 `{decision,reason}`，通过记 ISSUE → USER AVAILABLE，驳回不记账；驳回原因必填；不能审核自己；写审计日志 |
| GET | `/admin/points/withdrawals` | ADMIN | 管理员分页查询提现申请；筛选参数同充值审核 |
| POST | `/admin/points/withdrawals/{id}/review` | ADMIN + CSRF | 审核提现申请；通过记 FROZEN → ISSUE（模拟提现完成），驳回记 FROZEN → USER AVAILABLE（解冻）；不能审核自己；写审计日志 |

阶段一至阶段三接口合计 34 条（阶段一 12 条 + 阶段二 12 条 + 阶段三 10 条），另有 `/actuator/health` 和 `/uploads/**` 静态图片访问。完整请求/响应字段、错误状态、状态机、账本规则和验收记录见 [docs/stage-3.md](docs/stage-3.md)；阶段一、阶段二字段分别见 [docs/stage-1.md](docs/stage-1.md)、[docs/stage-2.md](docs/stage-2.md)。

### 5.5 阶段四订单 API（前缀 `/api/v1`，新增 11 条）

| 方法 | 路径 | 访问要求 | 说明 |
| --- | --- | --- | --- |
| GET | `/orders` | 已登录 | 我的订单分页；`role=buyer\|seller`（默认 buyer）、可选 `status`、`page=1&size=10`（最大 100）；只返回本人作为买家或卖家的订单 |
| GET | `/orders/{id}` | 买家 / 卖家 / ADMIN | 订单详情与状态日志；非参与方且非管理员 403；管理员非参与方不返回联系方式 |
| POST | `/orders` | 已登录 + CSRF | 下单，body `{itemId}`，201 返回 `OrderView`；仅 `ON_SALE` 商品、不能购买自己的商品；订单 CREATED 且商品 RESERVED |
| POST | `/orders/{id}/pay` | 买家本人 + CSRF | 15 分钟内待支付订单可支付；`ORDER_PAY` 从买家 AVAILABLE 转入平台 ESCROW；写 PAID 与日志 |
| POST | `/orders/{id}/cancel` | 买家本人 + CSRF | 仅未支付订单可取消；写 CANCELLED，商品恢复 ON_SALE；不改变积分 |
| POST | `/orders/{id}/deliver` | 卖家本人 + CSRF | 仅已支付订单可标记交付；PAID → DELIVERED，写日志并记录交付时间 |
| POST | `/orders/{id}/confirm` | 买家本人 + CSRF | 仅已交付订单可确认收货；`ORDER_SETTLE` 从 ESCROW 结算给卖家 AVAILABLE；订单 COMPLETED、商品 SOLD |
| POST | `/orders/{id}/refund-request` | 买家本人 + CSRF | 仅 PAID / DELIVERED 可申请；body `{reason}` 1–300 字；订单进入 REFUNDING，写退款申请日志 |
| POST | `/orders/{id}/refund-review` | 该订单卖家 + CSRF | 审核自己订单上的退款；body `{decision: APPROVE\|REJECT, reason?}`；APPROVE 走 `ORDER_REFUND`（ESCROW → 买家 AVAILABLE）并恢复商品 ON_SALE；REJECT 必须填原因并回到 PAID / DELIVERED；写日志 |
| GET | `/admin/orders` | ADMIN | 管理员订单分页；`status`、`keyword`（只匹配订单号）、`page=1&size=20`；未参与订单的管理员不返回联系方式 |
| POST | `/admin/orders/{id}/refund-review` | ADMIN + CSRF | 管理员审核退款，body 同上；不能审核自己作为买家或卖家的订单；写入 `ORDER_REFUND_REVIEW` 审计日志 |

阶段一至阶段四接口合计 45 条（阶段一 12 条 + 阶段二 12 条 + 阶段三 10 条 + 阶段四 11 条），另有 `/actuator/health` 和 `/uploads/**` 静态图片访问。完整请求/响应字段、状态机、托管规则、权限隐私与验收记录见 [docs/stage-4.md](docs/stage-4.md)。

### 5.6 阶段五评价、举报、通知与统计 API（前缀 `/api/v1`，新增 11 条）

| 方法 | 路径 | 访问要求 | 说明 |
| --- | --- | --- | --- |
| POST | `/orders/{orderId}/review` | 该订单买家或卖家 + CSRF | 订单 COMPLETED 后评价对方；body `{rating: 1–5, content?}`，文字 ≤300；每订单每人一次；同步信用分与站内通知，返回 ReviewView |
| GET | `/users/{userId}/reviews` | 公开 | 用户收到的评价分页（`page=1&size=10`）；返回 `reviewCount`、`averageRating` 与 `items`，不含联系方式 |
| GET | `/users/me/credit` | 已登录 | 本人信用分与信用变动流水分页（`page=1&size=20`） |
| POST | `/reports` | 已登录 + CSRF | 提交举报（201）；body `{targetType: ITEM\|USER, targetId, reason, description}`；说明 5–500 字；不能举报自己或自己的商品；目标不可见返回 404，同一举报人对该对象已有 PENDING 时返回 409；每用户每天最多 5 条（超出 429） |
| GET | `/admin/reports` | ADMIN | 管理员举报列表分页；`status`、`targetType` 可选，`page=1&size=20` |
| POST | `/admin/reports/{id}/review` | ADMIN + CSRF | 审核举报；body `{decision: UPHELD\|DISMISSED, note}`，处理说明必填 ≤300；不能处理与自己相关的举报；UPHELD 扣目标用户 5 分、写审计并通知举报人；不自动下架/封禁 |
| GET | `/notifications` | 已登录 | 本人通知分页；`unreadOnly=false`、`page=1&size=20`；只返回当前用户的通知 |
| GET | `/notifications/unread-count` | 已登录 | 当前用户未读数 `{count}` |
| POST | `/notifications/{id}/read` | 通知所属用户 + CSRF | 将本人一条通知标为已读并返回通知；他人通知 404 |
| POST | `/notifications/read-all` | 已登录 + CSRF | 将本人全部未读通知标为已读，返回更新条数 `{updated}` |
| GET | `/admin/stats` | ADMIN | 管理后台总览：用户/商品/订单/积分/待办/评价/举报汇总与最近 7 天新增趋势 |

当前 `/api/v1` 接口合计 56 条（阶段一 12 条 + 阶段二 12 条 + 阶段三 10 条 + 阶段四 11 条 + 阶段五 11 条），另有 `/actuator/health` 和 `/uploads/**` 静态图片访问。阶段五的完整字段、业务规则、权限隐私与验收记录见 [docs/stage-5.md](docs/stage-5.md)。

## 6. 快速启动

### 6.1 环境要求

- **JDK 21**（本次验证：21.0.11）。项目使用 Maven Wrapper，不需要单独安装 Maven。
- **Node.js ≥ 22.12.0**（本次验证：24.21.0）和 npm。
- 现代浏览器（推荐 Chrome）。
- 可选：MySQL 8.4（CI 提供临时服务，本地默认 H2 不需要它）。
- 可选：Docker（仅用于 `docker compose` 或自行构建阶段七镜像）。本机验证环境没有 Docker，因此 `Dockerfile`/compose 未在本机实际构建；同一份 Dockerfile 已由 Railway 在云端构建并运行成功，本机 `docker compose` 仍未验证。无 Docker 也能按 6.2 或 6.8 的本地 jar 方式运行。

本机默认 `java` 可能是更高版本。请先把 `JAVA_HOME` 指向 JDK 21，并把它的 `bin` 放到 PATH 前面：

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"   # 改成你的 JDK 21 安装目录
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
java -version                                      # 应显示 21.x
```

> Windows PowerShell 下如果 `npm` 报 `npm.ps1` 无法加载/执行策略错误，把命令中的 `npm` 换成 `npm.cmd`。本仓库在 Windows 上使用 `npm.cmd` 验证通过。

### 6.2 方式 A：单端口运行（推荐给只看效果）

在仓库根目录依次执行（PowerShell）：

```powershell
# 1. 构建前端；产物会写入 backend/src/main/resources/static
cd frontend
npm.cmd install
npm.cmd run build
cd ..

# 2. 构建并启动后端
cd backend
.\mvnw.cmd -DskipTests package
java -jar .\target\campus-market-0.0.1-SNAPSHOT.jar --spring.profiles.active=local
```

打开 <http://localhost:8080>。默认使用 `local` profile：H2 文件库、自动执行 Flyway **V1–V5**、创建演示账号、7 个商品分类和积分演示数据；数据文件在启动目录下的 `data/`（本节命令在 `backend` 目录启动，即 `backend/data/`），上传图片默认在 `backend/data/uploads/`。停止应用后删除该目录即可同时恢复数据库和上传文件；再次启动会重新 seed 演示账号、分类与演示积分。**local 不会预置商品、订单、评价、举报或通知**，需要在页面上完成交易后才能评价、举报或触发通知；评价和举报流量数据也不是种子。积分方面，alice 预置 200 模拟销售所得（无真实订单，仅用于演示提现），其余演示账号初始积分为 0；所有余额和流水都是模拟积分。

> 说明：`backend/src/main/resources/static/` 是前端构建产物，默认被 `.gitignore` 忽略；从 GitHub 克隆后要先执行上面的前端构建。Linux/macOS 将 `npm.cmd` 换成 `npm`、`.\mvnw.cmd` 换成 `./mvnw`。

### 6.3 方式 B：开发模式（前后端热更新）

```powershell
# 终端 1：后端
cd backend
.\mvnw.cmd spring-boot:run

# 终端 2：前端（Vite 会在 5173 启动，并把 /api 与 /uploads 代理到 8080）
cd frontend
npm.cmd install
npm.cmd run dev
```

打开 <http://localhost:5173>。Vite 开发模式和本端口代理基于仓库里的 `frontend/vite.config.js`；阶段二至阶段五验收均使用单端口构建产物进行浏览器验证。

### 6.4 演示账号

当 `local`/`test` profile 且 `seed-demo-data=true`（默认如此），或 deploy 显式设置 `APP_SEED_DEMO_DATA=true` 时创建。2026-12-20 的线上空库已确认存在这 3 个演示账号。线上是公开的合成数据演示，口令完全公开，**不要把演示账号用于承载真实资料或真实资金的环境**。

| 角色 | 邮箱 | 密码 | 初始状态 | 用途 |
| --- | --- | --- | --- | --- |
| 管理员 | `admin@demo.edu.cn` | `Admin@123456` | 已认证，学号 `20200001`，管理员 | 登录后的“管理后台”是 `/admin` 总览（统计、待办、近 7 天趋势）；可进入用户管理/商品审核/积分审核/订单管理/举报处理。包括搜索/封禁/解封用户、审核商品与模拟充提、查看订单并审核退款、处理举报（不能处理与自己相关的举报） |
| 已认证同学 | `alice@demo.edu.cn` | `Alice@123456` | 已认证，学号 `20230001`，普通用户；演示种子预置 200 模拟销售所得 | 发布带图片商品、编辑、下架、重新提交、删除（交易中/已售出除外）；作为卖家在“我的订单”标记交付、处理退款；在“积分账户”提交模拟充值与提现申请，查看冻结、解冻、审核原因和流水；完成订单后评价买家、查看信用记录与公开主页，也可举报违规商品或用户 |
| 未认证同学 | `bob@demo.edu.cn` | `Bob@123456` | 未认证，普通用户，初始积分 0 | 先体验模拟校园认证（学号 `20230002`），认证后也可以发布商品；可提交模拟充值并经管理员通过后有积分，再在商品详情使用积分购买；完成订单后可评价卖家并使用通知/信用记录；新用户没有模拟销售所得时可提现额度为 0 |

模拟校园认证流程：用 bob 登录 → “校园认证” → 输入 `20230002` → 发送演示验证码 → 页面直接显示 6 位演示码 → 填入并确认 → 个人中心显示“已认证”。**这是演示流程，验证码不通过真实邮件发送。**

商品演示需要自己创建数据：用 alice 登录 → “发布商品” → 填写信息并上传 1–5 张 JPG/PNG（每张 ≤5MB）→ 提交后商品变为“待审核”；用 admin 登录 → “管理后台” → “商品审核” → 通过或驳回并填写原因；“商品广场”只展示已通过且卖家未被封禁的商品。管理员不能审核自己发布的商品。

积分演示：用 alice 登录 → “积分账户”。初始可用 200、可提现 200（仅来自演示种子，无真实订单）；提交 100 积分“模拟充值申请”后，余额不变、待审核充值 +100。用 admin 登录 → “管理后台” → “积分审核”通过充值，alice 可用变为 300，可提现仍为 200。再提交 50 积分模拟提现申请，可用 250、冻结 50；admin 驳回需填写原因，驳回后可用恢复 300、冻结归零；重新申请并审核通过后，冻结减少、模拟提现完成。充值积分不计入可提现额度，用户之间不能直接转账；界面与流水均标明“演示”。

订单演示（模拟积分）：用 alice 发布并保留至少一件在售商品（管理员审核通过）。用 bob 登录 → “积分账户” → 提交模拟充值（如 200）→ admin 在“积分审核”通过；bob 回到“商品广场”打开该商品 → “用 X 积分购买” → 确认下单，页面跳转“我的订单”并高亮新订单 → 点“支付积分”并确认；订单变为“已支付”，此时买卖双方才看到对方联系方式，买家可用积分减少。卖家 alice 进入“我的订单” → “我卖出的” → “标记已交付”；bob 再“确认收货”（或等交付满 7 天后由定时任务自动确认），订单“已完成”，托管积分结算给卖家。未支付订单可“取消订单”并释放商品；支付后/交付后可“申请退款”，卖家可同意或填写原因驳回，admin 可在“订单管理”审核非本人参与的退款申请。支付前/取消后不显示联系方式，管理员订单页不显示非参与订单的联系方式。完整操作与状态见 [docs/stage-4.md](docs/stage-4.md)。

阶段五演示（评价、举报、通知与信用分）：先用上面的流程让一笔订单进入“已完成”。买家在“我的订单”→“我买到的”对已完成订单点“评价卖家”，选择 1–5 星并填写不超过 300 字的文字后提交；卖家切到“我卖出的”可以评价买家。每笔订单每位交易方只能评价一次，提交后按钮变为“已评价卖家/已评价买家”。评价后可在“个人中心”进入“信用记录”（或 `/credit`）查看演示信用分与流水；点击订单中的对方昵称、公开用户主页链接或 `/users/{id}` 查看平均分和评价。

举报：在在售商品详情点“举报商品”，或在公开用户主页点“举报该用户”，选择原因并填写 5–500 字说明后提交。管理员在“举报处理”（`/admin/reports`）展开查看并选择“举报成立/驳回”；成立时填写处理说明并确认，会扣目标用户 5 分并发送站内通知（举报商品时扣该商品卖家），但不会自动下架或封禁；管理员不能处理与自己相关的举报。通知：登录后顶栏“通知”显示未读数，进入 `/notifications` 可只看未读、标为已读或全部标为已读，并可从通知跳转相关订单/用户/积分页面。管理员在“管理后台”总览（`/admin`）可查看待办、核心指标、评价与举报汇总及近 7 天趋势。以上信用分、举报处理与通知都是本地演示流程，不是真实征信、投诉或通知渠道；完整说明见 [docs/stage-5.md](docs/stage-5.md)。

### 6.5 测试与重置

```powershell
# 后端集成测试（test profile 的 H2 内存库）
cd backend
.\mvnw.cmd test

# 前端单元测试与生产构建（另开终端，位于仓库根目录）
cd ..\frontend
npm.cmd ci
npm.cmd test
npm.cmd run build
```

本轮实际结果：`Tests run: 43, Failures: 0, Errors: 0, Skipped: 0`（1 个数据库连接与类型校验 + 阶段一至阶段五分别 9 / 5 / 7 / 9 / 12 个集成测试；StageOneIntegrationTest 新增响应头校验、资料清空、并发封禁与信用分保护，StageFourIntegrationTest 补充清空联系方式后的订单回读、消费后充值、混合支付退款、并发支付与提现、旧版异常冻结审核；StageTwoIntegrationTest 覆盖上传校验、状态流转、搜索筛选分页、权限/隐私、管理员禁止自审和封禁卖家商品隐藏；StageThreeIntegrationTest 覆盖新用户零余额与演示种子、充值审核入账、并发充值限额与重试、提现冻结/驳回解冻/通过结算、幂等、自审防护、待审上限、账本平衡与审计日志；StageFourIntegrationTest 覆盖下单与支付托管、交付确认结算、卖家退款同意/驳回、管理员退款审核与自审拦截、权限/状态守卫、余额不足与超时自动取消/自动确认；StageFiveIntegrationTest 覆盖双向评价与演示信用分规则/幂等、举报可见性、并发去重、每日限额与下架后审核、管理员举报审核的信用/审计/通知/自审防护、通知隔离与已读、管理员统计与权限）。本地默认使用 `test` profile 的 H2 内存库和 `./target/test-uploads/` 上传目录，不会修改 `local` 的数据。

阶段六前端验证：`npm.cmd test` 为 3 个测试文件、14 个测试全部通过（`labels.test.js` 4 项、`access.test.js` 6 项、`notifications.test.js` 4 项，Node 环境，不启动浏览器）；`npm.cmd run build` 通过，入口 JS 约 1.09 MB、22 个页面异步 chunk，仍有 Vite >500 kB 警告。在全新 `local` H2 上启动后端并用临时 Playwright 脚本做 25 项生产构建 smoke（路由懒加载后的公开页、管理后台各页、通知、信用、举报、订单/商品发布入口与登录表单）通过，0 pageerror，4 条匿名 `/auth/me` 401 console 单独归类；测试方法、局限与 CI 说明见 [docs/stage-6.md](docs/stage-6.md)。

阶段二至阶段五本地浏览器验收使用临时 Playwright 脚本（未纳入仓库）：阶段二 53 项、阶段三 62 项、阶段四 140 项、阶段五 91 项断言全部通过，页面错误 0、意外 console error 0；预期 401 来自首次探测 `/auth/me`（阶段四单独记录并排除 1 条，阶段五记录并排除 2 条）。记录见 [docs/stage-2.md](docs/stage-2.md)、[docs/stage-3.md](docs/stage-3.md)、[docs/stage-4.md](docs/stage-4.md) 与 [docs/stage-5.md](docs/stage-5.md)。若要重新验收，需要先保证 local 数据是干净初始状态；阶段二脚本依赖 3 件新商品，阶段三脚本依赖 alice 初始演示种子 200，阶段四脚本会注册 `buyer.demo@demo.edu.cn` 买家、通过模拟充值审核并创建 4 件商品和 6 笔订单；阶段五脚本会注册 `buyer5@demo.edu.cn` 买家、模拟充值 500、创建 4 件在售商品与 1 件待审商品，并完成 3 笔订单作为评价、举报、通知、信用分和统计验收的准备数据。

手动验收路径（阶段二）：

1. **发布**：用 alice 登录 → “发布商品” → 填写标题、描述、分类、积分价、成色、可选地点，上传 1–5 张 JPG/PNG → 提交；在“我的商品”应看到“待审核”，公开“商品广场”暂时看不到它。
2. **审核**：用 admin 登录 → “管理后台” → “商品审核”；对待审核商品执行通过/驳回。驳回不填原因应被拦截；通过后商品出现在公开广场，驳回后 alice 的“我的商品”显示原因。
3. **搜索与隐私**：退出后在“商品广场”按关键词、分类、最低/最高积分、排序筛选；打开商品详情检查主图/缩略图切换。公开详情不应出现邮箱、学号或联系方式；在售商品对已登录买家显示“用 X 积分购买”入口。
4. **卖家操作**：用 alice 登录，在“我的商品”编辑被驳回的商品并保存，状态应回到“待审核”；在售商品可下架、重新提交审核；删除为软删除，管理员可在“已删除”筛选中看到它。
5. **权限边界**：管理员自己的商品不显示通过/驳回；被封禁卖家的商品会从公开搜索和详情中消失；未登录访问发布/我的商品入口应跳到登录页并带 `redirect`。

手动验收路径（阶段三）：

1. **初始余额**：用 alice 登录 → “积分账户”；摘要应显示可用 200、冻结 0、可提现 200、累计模拟销售所得 200（仅演示种子，无真实订单）。
2. **模拟充值**：提交 100 积分充值申请；申请进入“待审核”，待审核充值 +100，可用余额仍为 200。用 admin 登录 → “积分审核” → “模拟充值审核”通过该申请；alice 可用变为 300、可提现仍为 200，流水出现“模拟充值到账”。
3. **提现冻结与驳回解冻**：alice 申请提现 50，可用 250、冻结 50、可提现 150；admin 在“模拟提现审核”驳回（原因必填），alice 可用恢复 300、冻结 0、可提现 200，用户端显示驳回原因并出现“提现驳回解冻”分录。
4. **模拟提现通过**：alice 再申请提现 30（可用 270、冻结 30），admin 通过后可用 270、冻结 0、可提现 170；流水出现“模拟提现完成”，累计销售所得仍为 200。
5. **边界检查**：充值 50 后被驳回不增加到账余额；直接以普通用户访问 `/admin/points` 应返回 403；管理员对自己提交的申请不能通过/驳回；无可用额度或超过可提现额度时，提现提交被前端/后端拦截。

手动验收路径（阶段四）：

1. **准备与下单**：在干净的 local 数据上，用 alice 发布至少一件商品并由 admin 审核通过；用 bob（或新注册买家）登录 → “积分账户”提交模拟充值 → admin 在“积分审核”通过，使买家有足够可用积分。买家在“商品广场”打开在售商品 → “用 X 积分购买” → 确认下单；页面跳到“我的订单”并高亮新订单，状态“待支付”，商品变为“交易中”。
2. **支付与交付**：买家在“我的订单”点“支付积分”；确认后状态变为“已支付”，此时才显示双方联系方式，买家可用积分减少；卖家 alice 切到“我卖出的” → “标记已交付”，买家点“确认收货”；状态变为“已完成”，卖家可用积分增加，商品变为“已售出”，展开状态日志应依次包含创建、支付、交付、确认。
3. **取消**：再下一笔未支付订单，点“取消订单” → 状态“已取消”，商品恢复“在售”，积分不变；取消后不能再支付。
4. **退款审核**：让另一笔订单支付（或交付）后由买家“申请退款”并填写原因；卖家可在“我的订单”点“同意退款”或“驳回退款”（驳回必须填写原因，空原因应被后端拦截）；管理员可在 `/admin/orders` 的“订单管理”按状态筛选、按订单号搜索、展开状态日志，并审核自己未参与的退款申请。退款同意后商品恢复在售、买家积分退回；被驳回的订单回到 `PAID` / `DELIVERED`。
5. **超时维护**：应用运行期间，超过 15 分钟未支付的订单会被定时任务自动取消；交付满 7 天会被自动确认并结算。验收超时逻辑的确定性测试见 `StageFourIntegrationTest`（通过回填时间，不需要实际等待 15 分钟/7 天）。
6. **权限隐私**：未登录访问 `/orders` 或 `/admin/orders` 会跳登录；普通用户直接访问 `/admin/orders` 应被拒绝；非订单参与者访问订单详情应返回 403；管理员订单管理页不显示其非参与订单的买家/卖家联系方式；未支付、已取消、已退款订单不向买家/卖家返回联系方式。

手动验收路径（阶段五）：

1. **准备**：在干净的 local 数据上按阶段四流程让至少一笔订单进入“已完成”。订单卡会出现“评价卖家/评价买家”按钮；另准备一件在售商品用于举报。
2. **双向评价**：买家在“我的订单”→“我买到的”对已完成订单点“评价卖家”，选 1–5 星并填写不超过 300 字的文字后提交；卖家切到“我卖出的”可以评价买家。提交后按钮变为“已评价卖家/已评价买家”，再提交应被拒绝。进入“信用记录”（`/credit`）查看交易评价产生的分数与流水（4–5 星 +1、3 星 0、1–2 星 −2）；点击订单对方昵称或 `/users/{id}` 查看平均分和评价。
3. **举报提交**：用另一个登录账号打开在售商品详情点“举报商品”，或在公开用户主页点“举报该用户”，选择原因、填写 5–500 字说明并提交，成功页显示举报编号。同一对象已有 PENDING 举报再次提交应提示已举报；每用户每天最多提交 5 条。
4. **管理员审核**：admin 从“管理后台”总览进入“举报处理”（`/admin/reports`），展开查看说明；点“举报成立”，填写处理说明并确认后状态变为已处理。目标用户信用 −5，`/credit` 流水出现“举报处理成立”，举报人收到站内通知；“举报成立”不自动下架商品或封禁用户。驳回必须填写说明且不扣分；管理员不能处理与自己相关的举报（显示“参与举报，不能处理”）。
5. **通知**：登录后顶栏“通知”显示未读数；打开 `/notifications`，可按“只看未读”筛选、单条标为已读或“全部标为已读”；点击“查看相关页面”会跳到相关订单、用户或积分页面。通知只对本人可见，公开接口不返回他人的通知。
6. **后台统计与隐私**：admin 打开 `/admin` 查看用户/商品/订单/积分、评价与举报汇总、近 7 天趋势及待办入口（待办随审核减少）。匿名打开 `/users/{id}` 能看到公开资料、评分和评价，但看不到邮箱、学号、联系方式或通知；未登录直接访问 `/credit` 或 `/notifications` 会跳登录。

阶段一的回归验收路径（CSRF、注册、资料隐私、模拟校园认证、封禁立即生效）见 [docs/stage-1.md](docs/stage-1.md) 的 5.2 节“本地浏览器验收”。

#### 首页加载与浏览器回归

[Vite 配置](frontend/vite.config.js)采用 [Element Plus 按需引入](https://element-plus.org/en-US/guide/quickstart.html)，自动解析模板组件、指令和对应样式。消息和确认框由脚本调用，单独导入样式。[入口](frontend/src/main.js)用 [Config Provider](https://element-plus.org/en-US/guide/i18n.html) 保持中文界面。没有调整 Vite 警告阈值。

| 生产构建指标（十进制 kB） | 优化前 `d378633` | 本轮 | 减少 |
|---|---:|---:|---:|
| 入口 JS | 1,092.4 | 264.9 | 75.8% |
| 匿名首页全部 JS | 1,102.0 | 274.6 | 75.1% |
| 匿名首页全部 CSS | 426.3 | 118.7 | 72.1% |
| 全部路由 JS 文件合计 | 1,298.0 | 755.1 | 41.8% |

[首页用例](frontend/e2e/home.spec.js)在新 Chromium 上下文打开打包后的页面，按 Resource Timing 的 `decodedBodySize` 合计同源脚本和样式，包括异步页面依赖。JS 超过 350 kB 或 CSS 超过 160 kB 会使 CI 失败。表中体积均按解压后的字节计算，不能据此推算网络耗时或首屏渲染提速比例。

[Playwright 用例](frontend/e2e/market.spec.js)通过买家、卖家、管理员三个独立会话，实际上传合成图片、发布、审核、下单并支付。成交路径验证卖家收款及可提现额度，退款路径验证买家积分恢复与商品重新在售。两条路径均检查浏览器策略违规和未捕获的页面错误。

在仓库根目录执行以下命令，使用 Java 21 和 Node 24。Windows 请将 `./mvnw` 换为 `.\mvnw.cmd`。

```sh
cd frontend
npm ci
npm run build
npx playwright install chromium --only-shell
cd ../backend
./mvnw -B package
cd ../frontend
npm run test:e2e
```

[测试配置](frontend/playwright.config.js)自动启动打包后的应用，限定 `127.0.0.1:18089`，使用独立 H2 内存库和 `backend/target/e2e-uploads`，拒绝复用已启动的服务。本机已有 Chrome 时可跳过浏览器安装，在 PowerShell 设置 `$env:PLAYWRIGHT_CHANNEL='chrome'`。CI 使用 [Playwright 的 Chromium](https://playwright.dev/docs/ci)。

[Spring Security](https://docs.spring.io/spring-security/reference/servlet/exploits/headers.html) 统一发送 CSP 与 `Referrer-Policy: no-referrer`。脚本和网络请求仅限同源，禁止插件、嵌入本站和改写基准地址。样式保留 `'unsafe-inline'` 以兼容 Element Plus，图片允许同源、data 和 blob。策略由 Spring Boot 返回，单独访问 Vite 开发服务器不会获得相同页面响应头。

#### 部署重启与冷备恢复

在 `backend` 目录独立执行 `./mvnw -B -Dtest=DeployRecoveryIT test`（Windows 用 `.\mvnw.cmd`）。[部署恢复测试](backend/src/test/java/com/campusmarket/DeployRecoveryIT.java)使用 `deploy` 配置、临时 H2 文件库和回环随机端口，关闭演示种子。CI 在 H2 任务里单独执行它，与两种数据库共用的 43 个测试分开统计。

1. 注册合成卖家、上传 PNG、创建商品，然后关闭应用。冷备同时复制数据库文件和上传目录。
2. 从原目录重新启动，核对登录、商品、价格、状态与图片，再改名改价，模拟备份后的新数据。
3. 将备份复制到全新目录并启动。确认读到备份时的商品，且 HTTP 取回的图片与原图逐字节一致。

对自管的演示实例做冷备时，先停写并正常关停服务。把 `APP_DATA_DIR` 下的 `campusmarket.mv.db` 与同一时点的完整 `APP_UPLOAD_DIR` 成组复制到受限的独立存储，记录应用版本。上传目录位于数据目录外时需单独复制。保留对应环境配置与密钥，密钥分开保管。恢复时使用新目录和对应版本，先隔离检查登录、商品、图片与积分再切换，保留原目录用于回退。不要用运行中的数据库文件做普通文件拷贝。

此项验证覆盖本机和 CI 临时目录。Railway 的卷挂载、线上图片重启保留、定时异地备份和灾难恢复仍需独立验证。

### 6.6 可选：MySQL profile

`application-mysql.yml` 已预留 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD`，数据库需要是 MySQL 8.x 并提前创建 `campus_market`（utf8mb4）。示例：

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/campus_market?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "your-password"
$env:APP_SEED_DEMO_DATA = "true"   # 仅演示环境；公网部署请设为 false
java -jar .\target\campus-market-0.0.1-SNAPSHOT.jar --spring.profiles.active=mysql
```

**事实与限制：** [GitHub Actions 服务容器](https://docs.github.com/en/actions/tutorials/use-containerized-services/use-docker-service-containers)在每次运行创建空的 MySQL 8.4 库。测试通过 `-Dspring.profiles.group.test=mysql -Dexpected.database=MySQL` 组合配置，检查 JDBC 元数据以防误跑 H2。测试会写入种子与交易数据，只能使用隔离空库。Railway 继续使用单卷 H2，未做数据搬迁。H2 2.5.252 高于 Flyway 已验证的 2.3.232，测试中有 WARN，但迁移和测试通过。图片仍保存到本地 `app.storage.upload-dir`，不会因为切换 MySQL 而变成对象存储。

### 6.7 环境变量模板

仓库提供 [.env.example](.env.example)，列出 `APP_*` 和 `DB_*` 变量名与安全默认值，不包含任何真实密钥。**Spring Boot 不会自动加载 `.env` 文件**：本地 `local` profile 不需要它；部署平台或后续 Docker Compose 可以直接使用其中的变量名注入环境。部署前必须替换 `APP_STUDENT_ID_PEPPER`、`APP_VERIFICATION_CODE_PEPPER`。阶段二新增 `APP_UPLOAD_DIR` 控制本地图片目录（默认 `./data/uploads`，相对路径以启动进程工作目录为基准；该目录不纳入 Git）。阶段三没有新增环境变量；阶段四新增可选的 `ORDER_MAINTENANCE_INITIAL_DELAY_MS` 与 `ORDER_MAINTENANCE_FIXED_DELAY_MS`（默认 60000 毫秒；15 分钟支付超时与 7 天自动确认是 `OrderService` 的代码常量）。阶段五没有新增环境变量：评价、举报、信用分、通知与管理统计复用现有数据库和演示种子配置。阶段六没有新增环境变量或运行时密钥：CI 只使用 GitHub 自动提供的 `GITHUB_TOKEN` 读取仓库，不访问真实支付或外部服务。阶段七新增部署相关变量：`SPRING_PROFILES_ACTIVE=deploy`、`PORT`、`APP_DATA_DIR`（默认 `/data`）、`APP_UPLOAD_DIR`（deploy 默认 `/data/uploads`）与 `APP_COOKIE_SECURE`（deploy 默认 `true`）；`docker-compose.yml` 只为本机 HTTP 覆盖为 `false` 并显式启用演示种子，详见 [docs/stage-7.md](docs/stage-7.md)。`APP_DEMO_MODE=true` 时模拟充提和演示验证码可用；公开演示也必须保留醒目的演示声明、只用合成数据，绝不能把它当成真实资金业务上线。`APP_SEED_DEMO_DATA=true` 会启用固定演示账号 admin/alice/bob（口令在源码中公开），只适用于公开的合成数据沙箱。

### 6.8 部署：单容器 + 持久卷（阶段七）

阶段七新增 [Dockerfile](Dockerfile)、[docker-compose.yml](docker-compose.yml)、[docker-entrypoint.sh](docker-entrypoint.sh)、[.dockerignore](.dockerignore) 与 [application-deploy.yml](backend/src/main/resources/application-deploy.yml)；完整说明、环境变量表、免费额度来源与限制见 [docs/stage-7.md](docs/stage-7.md)。推荐 **Railway Free 单服务 + 挂载到 `/data` 的 Volume**（0 元预算内、默认平台域名）：镜像以 `SPRING_PROFILES_ACTIVE=deploy` 启动，deploy profile 读取平台注入的 `PORT`（默认 8080），把 H2 数据放到 `${APP_DATA_DIR:/data}/campusmarket`、上传文件放到 `${APP_UPLOAD_DIR:/data/uploads}`，HTTPS 下默认开启 Session/CSRF Cookie 的 Secure 并开启 forwarded headers 与优雅关闭。**这些云端步骤已由用户在 2026-12-20 实际执行成功并上线**：<https://campus-market-production-755241d2.up.railway.app/>；下面保留复现与排障说明。Render Free 因免费 Web 不能挂持久盘，只适合临时预览，不是推荐的长期演示方案。

1. 把仓库推到你自己的 GitHub，新建 Railway 项目并从仓库部署；平台自动读取根目录 `Dockerfile`。免费计划/试用/额度以创建时控制台为准（2026-12-19 官方文档：Free 月含 $5 资源额度、有休眠与 0.5GB 卷等限制；新账户先有 30 天 Trial）。
2. 在服务的 Variables 设置 `APP_STUDENT_ID_PEPPER` 与 `APP_VERIFICATION_CODE_PEPPER`（各自随机长串，绝不使用仓库开发默认值）；公开合成数据演示设 `APP_DEMO_MODE=true`、`APP_SEED_DEMO_DATA=true`（启用固定演示账号 admin/alice/bob，管理员口令公开）、`APP_COOKIE_SECURE=true`。`APP_DATA_DIR=/data`、`APP_UPLOAD_DIR=/data/uploads` 与 `SPRING_PROFILES_ACTIVE=deploy` 是镜像默认值；**不要手工设置 `PORT`**，deploy profile 会监听 Railway 注入的 `PORT`。
3. 添加 Volume 并挂载到 **`/data`**；生成默认的 Railway 域名。如控制台要求目标端口，以服务日志/面板显示的实际监听端口为准（未覆盖 `PORT` 时默认 8080）；Healthcheck Path 用 `/actuator/health`。本项目没有 `railway.json`（官方已将其标记为弃用），在控制台配置。
4. 打开域名检查首页、登录、商品、图片与健康端点；触发重启或重新部署（不删卷）确认刚注册用户、商品与图片仍存在。删除/重建卷可恢复初始种子。0.5GB 卷由 H2 与 uploads 共用，不要放真实用户数据或联系方式。

Render Free 的临时预览可用 Web Service + Docker + Free 实例；15 分钟空闲休眠，下次请求约 1 分钟唤醒。本地容器（有 Docker 的读者；本轮未实际执行）用 `docker compose up --build`，打开 <http://localhost:8080>；停止用 `docker compose down`，加 `-v` 会同时清空演示卷。compose 的 `APP_COOKIE_SECURE=false` 仅适用于本机 HTTP，不能照搬公网。

不装 Docker 时，本机 `deploy` profile jar 冒烟的方式：先在 `frontend` 执行 `npm.cmd run build`，在 `backend` 执行 `.\mvnw.cmd -q -DskipTests package`；设置 `SPRING_PROFILES_ACTIVE=deploy`、`PORT=18080`、`APP_DATA_DIR`（如 `backend\target\deploy-smoke-data` 这类可清理目录）、`APP_UPLOAD_DIR`（同一目录下 `uploads`）、`APP_DEMO_MODE=true`、`APP_SEED_DEMO_DATA=true`，本机 HTTP 临时设 `APP_COOKIE_SECURE=false`，再 `java -jar .\target\campus-market-0.0.1-SNAPSHOT.jar`。本轮实际这样跑了两轮 35 + 19 项检查；真实 HTTPS 下保持 `APP_COOKIE_SECURE=true`（deploy 默认）。默认 Railway/Render 平台域名的国内访问体验未实测；本项目不买域名，境内服务器/域名相关的 ICP 等要求按接入商和主管部门规定自行确认。

## 7. 安全、隐私与合规

已实现的安全措施见第 4 节。与合规的关系需要单独强调：

- 当前仓库**没有任何真实支付通道、真实资金账户、真实积分发行、真实充值扣款或真实提现打款接口**。阶段三的模拟充值、提现与审核，阶段四的订单积分支付、平台托管与退款审核，以及阶段五的信用分变动、举报处理与站内通知，都只改变演示数据库中的数据；`app.demo-mode=false` 时模拟充提的提交/审核接口返回 503；所有积分、托管余额、“可提现额度”和信用分都是演示数据。
- 阶段七新增的是部署配置和安全默认值，不是真实上线或合规证明：deploy profile 在无 `APP_COOKIE_SECURE=false` 覆盖时对 Session/CSRF Cookie 默认开启 Secure，并由 `forward-headers-strategy=native` 读取平台转发协议头。2026-12-20 线上已验证 `http://` → `https://` 301、HSTS 与安全的会话/CSRF Cookie，以及管理员登录/退出；后续已配置 `Content-Security-Policy` 与 `Referrer-Policy`，HTTPS 反代行为只按本次实际域名测试覆盖，不能外推到所有平台。公开演示开启 `APP_SEED_DEMO_DATA=true` 时管理员口令是公开的，只能放合成演示数据，不能放任何真实个人信息；更不得借部署配置开展真实充值、提现或资金结算。
- **图片是用户生成内容。** 本地存储的图片通过 `/uploads/**` 公开 URL 访问，当前只做格式/大小/尺寸/上传频率校验，不做病毒扫描、EXIF 清理、内容审核或浏览器端的访问控制。演示阶段只使用本地合成的商品图片；真实上线需要更完整的内容安全、存储隔离和访问控制方案。
- 阶段三至阶段五已按以下边界实现：**仅模拟/沙箱**、界面和接口明确标注演示用途、充值积分不进入可提现额度、提现只针对已结算的模拟销售所得（已完成订单的结算或本地演示种子）并经过管理员审核、禁止用户之间直接转账、订单积分支付先进入平台 ESCROW 托管、所有积分变化留双分录流水。阶段五的信用分只是记录交易评价与举报处理的演示性学习规则（初始 100、区间 0–150），不是征信、风控或金融评分；举报仅由管理员人工审核并影响演示信用分与站内通知，不构成真实投诉或举报处理。这些是产品设计约束，**不等于真实上线就合规**。
- 阶段四中，普通用户的模拟销售所得来自订单完成后的 `ORDER_SETTLE`（从平台 ESCROW 转入卖家 AVAILABLE）；支付中使用的销售所得及待审、已通过的提现都会占用额度。系统按用户可用账户的历史分录回放，计算成本随该用户的分录数量线性增长。local 中 alice 的 200 积分仍是演示种子，不是由真实订单产生；管理员不能审核自己作为买家或卖家参与的订单。
- 阶段五增加了用户评价、举报等用户生成文字和站内通知。真实上线时需要内容审核、申诉、未成年人保护、个人信息删除与保存期限等制度；当前仅做长度/空值校验和人工审核，不能替代这些合规机制。
- 如果未来真实上线涉及用户充值、余额、提现、平台代收代付或代卖家结算，可能涉及支付业务许可、预付卡/单用途卡、资金存管、平台主体责任、ICP/EDI 等许可与备案、税务、个人信息保护、卖家实名等条件。本项目不会实现个人收款码、私户结算、虚构订单、站外交易等规避监管的方式。
- **本项目不是法律意见。** 真实上线前应请律师和主管部门确认；具体要求可能随时间和业务模式变化。

详细说明与参考法规链接见 [docs/compliance.md](docs/compliance.md)。该文档仅用于说明风险与设计边界，不构成合规承诺或法律建议。

## 8. 已知不足

**范围与功能限制**

- 目前包含阶段一至阶段八：用户、模拟校园认证、个人资料/联系方式、管理员用户管理、商品与图片审核、积分账户/复式流水、模拟充提、订单托管/交付确认/退款与订单管理后台、双向评价、演示信用分、举报审核、站内通知和后台数据总览，以及阶段六前端单测/CI、阶段七部署配置和阶段八求职/演示材料。项目已在 Railway 公开演示上线，所有功能仍只接受合成数据。
- 订单只支持单件商品的整单流程，没有购物车、多商品合并下单、部分退款、退货物流/仲裁客服或优惠券；订单视图中的商品标题/封面取当前商品及首图，而不是下单时的历史快照；管理员不能强制取消订单，只能审核退款申请。
- 积分功能是仅演示的模拟账本：没有真实支付通道，充值不扣真实款项，提现不产生真实打款；可提现额度只来自已完成订单的模拟销售结算或本地演示种子（alice 200），新用户在没有订单结算前可提现为 0；`ORDER_SETTLE` 已在阶段四的确认收货/自动确认中实际使用（仅模拟记账）。
- 没有任意积分转账、冻结/解冻接口或线下兑付；提现申请会冻结积分，审核通过只是记账状态变化，不是资金结算。
- 积分流水仅支持按交易分页查看，没有筛选/导出；管理员审核列表支持状态与用户关键词，没有单独的积分审计查询页；平台账户仅用于记账与演示种子，没有对账报表。
- 校园认证是**模拟实现**，没有接学校系统、没有真实邮件或 SSO；验证码直接返回给页面，仅用于演示。`demo-mode=false` 时会禁用验证码发送，当前还没有真实邮箱适配器。
- 信用分是演示性学习规则（初始 100、区间 0–150；4–5 星 +1、3 星 0、1–2 星 −2、举报成立 −5），不是征信或风控评分，不参与提现、授信或真实资金决策；评分变动有流水和幂等保护，但规则故意保持简单。
- 举报处理由管理员人工审核：不能举报自己或自己的商品，同一对象存在待处理举报时不可重复提交，每个用户每天最多 5 条；举报成立只扣 5 分、写审计并通知举报人，不自动下架商品或封禁用户，不通知被举报人，也没有申诉、补充证据、附件或处理时限。
- 评价只对 `COMPLETED` 订单的交易双方开放，每笔订单每人一次，提交后不能修改、删除或追加回复；没有评价图片、追评、商家回复或对评价的举报。通知仅站内展示，不发送短信/邮件或实时推送，用户不能主动删除通知；管理统计是按当前数据库实时聚合的演示数据，没有历史快照、导出或自定义时间范围（趋势固定为近 7 天含今天）。
- 联系方式目前只在订单支付后向该订单交易双方展示（状态 `PAID / DELIVERED / REFUNDING / COMPLETED`）；未支付、已取消、已退款订单以及管理员非参与方不返回；公开商品/主页接口不返回联系方式。
- 商品分类来自 V1/V2 预置数据，没有分类管理后台；管理员只能审核 PENDING 商品，不能直接强制下架已上架的 ON_SALE 商品（卖家可以自行下架）；审计日志已写入数据库，但还没有审计日志查询页面。

**图片与搜索限制**

- 图片存储是单机本地磁盘 + 公开 `/uploads/**` 映射；阶段七 deploy profile 已把图片放到 `/data` 卷，但仍是单实例单卷演示，未接对象存储，无自动备份、清理、配额告警或多实例共享；免费平台卷被重置或超限时会丢失数据。
- 商品软删除不会删除图片文件；上传后没有关联到商品的图片、以及被替换的旧图片也没有自动清理任务，可能留下孤儿文件。
- 图片只支持 JPG/PNG；没有压缩、缩略图、病毒扫描、EXIF 清除或图像内容审核；当前本地测试图片是合成素材。
- 商品搜索使用 SQL `LIKE`/简单筛选，没有全文索引、Elasticsearch 或高级相关度排序；只适合演示规模的数据量。
- 上传频率限制和登录限流一样使用进程内 Caffeine，重启会清空，多实例不能共享。

**验证与运维限制**

- 本机没有 Docker/MySQL，MySQL 8.4 测试在 CI 中执行；阶段七 deploy 同样使用 H2 文件库。H2 2.5.252 触发了 Flyway 的版本兼容 WARN（测试仍通过）。`Dockerfile` 已由 Railway 远端构建并成功启动，但本机 `docker compose` 与容器权限未实际验证；0.5GB RAM / 0.5GB 卷等免费规格的实际余量也未测。
- 会话、登录限流和上传限流都存在当前进程内存中：重启会清空；部署多实例时无法共享状态。当前按单实例演示设计，后续可考虑 Redis、粘性会话或外部限流。
- 尚未实现找回密码、修改密码、邮箱注册验证、图形验证码；注册接口在公开部署时有被批量注册的风险。
- 按需引入后，入口 JS 约 265 kB，原有的 500 kB 构建警告已消除。首页资源体积纳入 CI，尚未对不同网络和设备测量实际加载耗时。
- 已提供 `Dockerfile`、`docker-compose.yml`、`application-deploy.yml` 与 `docs/stage-7.md`，本地 deploy profile 的 35 + 19 项冒烟（`PORT=18080`、重启持久化、Secure Cookie 头）记录保留；后续已推送到 GitHub 并在 Railway 真实上线，Actions run `50481124566` 两个 job 成功，线上 19 项 HTTP 验收通过。仍需注意：尚未专门重启线上实例复测卷持久化；本地没有 Docker 进行 build/compose 验证，远端构建成功不等于任意主机都能构建。
- 阶段七免费方案的官方信息按 2026-12-19 官方文档记录：Railway Free 的 `$5/月` 用量、休眠、试用与 0.5GB 卷/0.5GB RAM 等、Render Free 的 15 分钟休眠/无持久盘/Postgres 30 天到期都会变化。用户账号已成功在 Railway 托管并上线，但具体计费计划、额度消耗与休眠行为未独立核验；不保证中国大陆访问，也未使用自定义域名。免费额度耗尽会停服，卷被重置会同时丢 H2 与图片。
- 阶段二至阶段六的历史浏览器脚本仅用于本地验收。当前仓库有 43 个后端测试、1 个独立部署恢复测试、14 个前端单测和 3 条浏览器用例，尚无 Vue 组件测试。
- H2 与 MySQL 集成测试覆盖账本平衡、订单状态与重复请求，并用两个事务验证资料写入不会覆盖封禁和信用分。两个独立会话同时提交的测试覆盖充值待审上限、同请求号重试、举报去重与跨目标每日限额；恢复演练使用临时 H2 文件库，未验证多实例或线上灾备。
- 订单超时取消与自动确认依赖运行中的应用进程内 `@Scheduled` 任务；应用未运行、多实例部署或重启期间的可靠性未验证。15 分钟支付超时与 7 天自动确认是 `OrderService` 代码常量，仅调度首次延迟/间隔可用环境变量调整。免费平台实例休眠时任务不运行，唤醒后的取消/确认时点可能延后。
- 页面首次打开时，未登录的 `/auth/me` 会返回 401，浏览器 DevTools 可能显示一条 401 网络记录；这是探测登录态的正常结果，前端把它处理为“未登录”，不是页面错误。

## 9. 路线图

| 阶段 | 计划内容 | 计划投入 | 状态 |
| --- | --- | --- | --- |
| 0 | 环境核对、Spring Boot 骨架、依赖兼容性验证 | 2–3 h | 已完成 |
| 1 | 用户注册登录、Session/CSRF、模拟校园认证、资料/联系方式、管理员用户管理、前端基础、测试与说明 | 15 h | 已完成 |
| 2 | 商品分类、图片上传/存储、发布、搜索、详情、上下架、编辑删除、商品审核、我的商品 | 15 h | 已完成 |
| 3 | 积分账户/双分录流水、冻结/解冻/托管、模拟充值与后台审核、模拟提现与后台审核 | 15 h | 已完成 |
| 4 | 下单、积分支付、订单状态机、确认收货、取消/退款、并发与幂等 | 15 h | 已完成 |
| 5 | 评价、举报与风控、通知、信用分、完整管理后台、数据统计 | 15 h | 已完成 |
| 6 | 前端收口、README/docs 完善、CI、测试补充 | 10 h | 已完成 |
| 7 | Railway/Render 免费部署验证、HTTPS/Cookie、环境变量与演示数据策略、图片持久化、部署文档 | 10 h | **已完成（已上线，Railway）** |
| 8 | 简历项目描述、演示脚本、面试技术亮点整理 | 5 h | **已完成** |

预计每周投入 15 小时以上；阶段七按 2026-12-19 的 Railway/Render 官方文档完成部署配置与文档：主方案是 Railway Free 单服务 + 挂载 `/data` 的 Volume（H2 与 uploads 同卷，0 元内、默认平台域名），Render Free 因免费 Web 没有持久盘只作临时预览。本地 deploy profile（`PORT=18080`、临时外部数据目录）完成两轮冒烟并清理临时数据后，用户把仓库推到 GitHub，并在 Railway 实际部署成功：公开地址 <https://campus-market-production-755241d2.up.railway.app/>，2026-12-20 完成 19 项线上 HTTP 验收。线上卷重启持久化、MySQL、具体免费额度/休眠和境内访问仍未独立核验。阶段八随后更新了首页状态、事实记录与求职材料，路线图全部完成。

阶段三至阶段五已按以下边界实现模拟充提、托管交易、评价与举报处理，后续继续遵守：

- 积分充值、提现、订单支付、平台托管与退款只做模拟/沙箱，不接真实支付通道、不处理真实资金
- 用户不能直接互相转账；提现只允许已结算的模拟销售所得，并经管理员审核
- 联系方式只在订单支付成功后向该订单交易对方展示
- 评价、信用分、举报审核与通知都只是本地演示数据；信用分不是真实征信/风控评分，举报不自动下架商品或封禁用户，站内通知只对本人可见
- 真实上线前先解决支付/预付卡/资金存管/备案/税务/个人信息保护等问题，不做规避监管的设计

## 10. 项目结构

```text
.
├─ backend/                                   Spring Boot 后端
│  ├─ src/main/java/com/campusmarket/
│  │  ├─ common/                              统一响应、异常处理、分页对象
│  │  ├─ config/                              安全配置、MyBatis-Plus、WebConfig、存储属性、演示数据、订单定时维护
│  │  ├─ controller/                          /api/v1 接口（认证、用户、校园、分类、文件、商品、积分、订单、评价、举报、通知、信用分、管理统计）
│  │  ├─ domain/                              用户/认证/审计/分类/文件/商品/积分/订单/评价/信用分/举报/通知实体与枚举
│  │  ├─ dto/                                 请求/响应 record（含 PointsDtos、OrderDtos、ReviewDtos、ReportDtos、NotificationDtos、AdminStatsDtos）
│  │  ├─ mapper/                              MyBatis-Plus Mapper（含商品/订单/用户/举报行锁、流水与信用分查询）
│  │  ├─ security/                            密码、HMAC、登录/上传限流、活跃用户过滤器
│  │  └─ service/                             用户、认证、校园认证、分类、文件、商品、积分账户、复式账本、积分审核、订单、退款、评价、信用分、举报、通知、后台统计
│  ├─ src/main/resources/
│  │  ├─ application.yml                      全局配置
│  │  ├─ application-local.yml                H2 本地 profile
│  │  ├─ application-mysql.yml                MySQL profile
│  │  ├─ application-test.yml                 测试 profile
│  │  ├─ application-deploy.yml              阶段七 deploy profile：PORT、/data 卷内 H2 + uploads、Secure Cookie、健康检查
│  │  └─ db/migration/                        V1 用户/认证/审计，V2 商品/分类/图片，V3 积分账本/充提申请，V4 订单与状态日志，V5 评价/信用分/举报/通知
│  └─ src/test/java/com/campusmarket/         43 个常规测试与 1 个独立恢复演练
├─ Dockerfile                                 阶段七三阶段镜像：Node 24 前端构建 → Maven/Temurin 21 打包 → Temurin 21 JRE 运行
├─ docker-compose.yml                         本机 HTTP 编排：单服务 + campus-data:/data 卷
├─ docker-entrypoint.sh                       创建/修正数据卷权限后以 UID 65534 运行 Java
├─ .dockerignore                              缩小构建上下文并排除密钥、数据与临时文件
├─ frontend/                                  Vue 3 前端
│  ├─ src/api/http.js                         Axios、CSRF、统一错误
│  ├─ src/components/ItemCard.vue             商品卡片
│  ├─ src/stores/auth.js                      登录态 Pinia store
│  ├─ src/stores/notifications.js             通知未读数 Pinia store（notifications.test.js 4 个测试）
│  ├─ src/router/index.js                     路由表与守卫；22 个视图按需 import，守卫调用 resolveNavigation
│  ├─ src/styles/                             main.css、stage2.css、stage3.css、stage4.css、stage5.css
│  ├─ src/utils/access.js                     resolveNavigation 纯函数（登录/管理员/guestOnly 访问决策）
│  ├─ src/utils/access.test.js                6 个路由访问决策测试
│  ├─ src/utils/labels.js                     用户/商品/积分/订单/评价/举报/通知/信用分状态、动作与交易类型文案
│  ├─ src/utils/labels.test.js                4 个标签回退/时间格式测试
│  ├─ src/views/                              22 个页面视图（新增 NotificationsView、UserPublicView、ReportCreateView、AdminReportsView、AdminDashboardView、CreditView 等）
│  ├─ e2e/                                    首页体积、成交与退款浏览器测试
│  └─ vite.config.js                          按需导入、开发代理、构建输出、Vitest 配置
├─ docs/
│  ├─ screenshots/                            阶段一至阶段五界面截图与阶段八首页截图
│  ├─ stage-1.md                              阶段一设计与验收说明
│  ├─ stage-2.md                              阶段二设计与验收说明
│  ├─ stage-3.md                              阶段三积分账本与模拟充提说明
│  ├─ stage-4.md                              阶段四订单托管、交付确认、退款审核与验收说明
│  ├─ stage-5.md                              阶段五评价、信用分、举报审核、通知与统计说明
│  ├─ stage-6.md                              阶段六前端测试、路由懒加载、CI 与验收说明
│  ├─ stage-7.md                              阶段七部署配置、免费平台方案、本地 deploy 冒烟与官方来源
│  ├─ stage-8.md                              阶段八上线事实、简历项目描述、面试提纲、演示脚本与投递清单
│  └─ compliance.md                           演示边界与真实上线风险说明
├─ .github/workflows/ci.yml                    GitHub Actions：后端测试 + 前端测试/构建
├─ .env.example                               环境变量模板（无密钥）
├─ .gitignore
└─ README.md
```

更细的目录和字段说明见 [docs/stage-1.md](docs/stage-1.md)、[docs/stage-2.md](docs/stage-2.md)、[docs/stage-3.md](docs/stage-3.md)、[docs/stage-4.md](docs/stage-4.md)、[docs/stage-5.md](docs/stage-5.md)、[docs/stage-6.md](docs/stage-6.md)、[docs/stage-7.md](docs/stage-7.md) 和 [docs/stage-8.md](docs/stage-8.md)。

## 11. 文档与版本说明

- [阶段一交付说明](docs/stage-1.md)：账号/认证、隐私、管理员用户管理、API 字段、数据库表、测试与验收记录
- [阶段二交付说明](docs/stage-2.md)：商品分类、图片上传、搜索、状态机、管理员审核、我的商品、测试与验收记录
- [阶段三交付说明](docs/stage-3.md)：复式积分账本、模拟充值/提现、冻结/解冻、后台审核、账本平衡与验收记录
- [阶段四交付说明](docs/stage-4.md)：订单与状态机、模拟积分托管、交付确认、取消/退款审核、隐私与权限、定时维护与验收记录
- [阶段五交付说明](docs/stage-5.md)：评价与演示信用分、举报与管理员审核、站内通知、后台统计、权限边界与验收记录
- [阶段六交付说明](docs/stage-6.md)：Vitest 单元测试、路由懒加载与权限抽离、GitHub Actions CI、构建与烟雾验证、已知限制与待远程验证项
- [阶段七交付说明](docs/stage-7.md)：deploy profile、单容器与 `/data` 单卷、Railway Free 主步骤、Render 临时预览、本地 deploy jar 验证（35 + 19 项）、免费额度来源、安全边界，以及 2026-12-20 实际上线验收补记
- [阶段八交付说明](docs/stage-8.md)：上线事实与边界、求职方向建议、后端/全栈简历项目描述、面试提纲、5 分钟演示脚本、投递检查清单与后续改进
- [合规与演示边界](docs/compliance.md)：各阶段的模拟/演示边界、真实上线会涉及什么
- [演示截图目录](docs/screenshots/)

本文档中的**确定事实**：本机 Windows 环境、JDK 21.0.11、Spring Boot 4.2.1、Spring Security 7.2.1、MyBatis-Plus 3.5.19、Vue 3.5.48、Node 24.21.0 等版本下的运行和测试结果；43 个后端测试与 14 个前端单元测试全部通过；阶段一至阶段五的接口和页面已在本地 H2 上验证，阶段六拆分后的生产构建通过临时 Playwright smoke（25 项检查、0 pageerror、4 条匿名 `/auth/me` 预期 401 console 单独归类）；阶段二至阶段五临时浏览器验收分别为 53、62、140、91 项断言通过（阶段四排除 1 条、阶段五排除 2 条预期匿名会话 401 console error）。阶段七的前端生产构建与后端可执行 jar 打包成功；最终 jar 在 `deploy` profile 下以 `PORT=18080` 和外部临时数据目录启动，第一轮（HTTP 本地覆盖、种子启用）通过 35 项创建/读写/权限/CSRF 检查，第二轮同一数据目录重启并启用 Secure Cookie 后通过 19 项持久化/ Cookie/健康检查，随后已停止进程并清理临时数据；这验证了 H2 与 uploads 可在进程重启后保留，且 `APP_COOKIE_SECURE` 会切换 `XSRF-TOKEN` 等 Cookie 的 Secure 属性。2026-12-20 仓库已公开推送到 <https://github.com/MIaoYujin1205/campus-market>，Actions run `50481124566` 中两个 job 均成功；Railway deployment `8690950680` 的最新状态为 success，公开站点 <https://campus-market-production-755241d2.up.railway.app/> 的 19 项 HTTP 验收全部通过（含 HTTPS 301、health UP、静态资源/SPA、7 分类、空库、匿名 401、Secure 的 XSRF/Session Cookie、管理员登录和退出）。阶段八首页文案已在本地更新并生成 [阶段八首页截图](docs/screenshots/stage8-home.png)；阶段八交付材料完成后，重新执行 27 个后端测试、14 个前端单元测试与生产构建均通过，并完成 README/docs 的本地链接与锚点检查。<br>
**需要自行验证或会变化的信息**：依赖的新版本与兼容性、Flyway 对较新 H2 的兼容性（本机是 2.5.252，出现 WARN）、MySQL 数据迁移与备份恢复、Railway/Render 的免费额度、休眠、计费计划/账单与数据库有效期、线上重启后卷持久化（本次未测）、国内访问与 ICP 备案、支付/预付卡/资金存管等法规要求；阶段五的信用分、评价与举报审核只是演示规则，不构成真实征信、风控或合规结论。本地没有 Docker，`docker-compose.yml` 和本地容器权限未验证；Railway 的远端 Dockerfile 构建成功不能外推到其他平台。线上 `Content-Security-Policy` 与 `Referrer-Policy` 已加入应用配置，更新反向代理后应复查实际响应头。所有真实上线与合规判断均须以官方最新文档、平台控制台和主管部门/律师意见为准。
