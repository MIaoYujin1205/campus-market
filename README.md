# 校园集市 · 校园二手物品交易平台

> **一个以后端为重点、面向实习求职的全栈作品集项目**  
> 当前进度：**阶段 2 / 8**（商品发布、图片上传、搜索、审核与我的商品）<br>
> 本次验证时间：2026-12-19

> **演示声明：本项目仅用于学习和求职展示，不接入真实支付通道，不处理真实资金。**  
> 后续阶段会出现的“积分充值”“积分提现”等功能全部是模拟/沙箱流程，不会产生真实扣款或打款；界面和文档会持续保留这一声明。当前已实现的商品价格使用模拟积分，项目还没有积分账户、充值、提现、订单或支付代码。

## 1. 项目简介与当前状态

「校园集市」面向高校学生之间的二手物品交易场景，规划以**模拟积分**作为交易媒介，覆盖商品发布、订单、积分、评价、举报和管理后台。项目按 8 个阶段推进，每个阶段都交付可运行代码、测试与验收记录，而不是先堆出一个无法运行的“大而全”仓库。

阶段一先解决交易平台最底层、也最能体现后端基本功的问题：**账号、登录态、接口防护、隐私边界、模拟校园认证和用户管理**。阶段二在此基础上补上商品主线：**分类、带图片的商品发布、搜索与详情、上下架、编辑删除、管理员审核与我的商品**。商品只有经过管理员审核才会上架；编辑后重新进入待审核；即使商品已经通过了审核，卖家被冻结后商品也不会出现在公开结果里。

当前仓库是**可运行的阶段一 + 阶段二版本**（进度 2 / 8），不是完整交易平台；订单、积分账户、充值/提现、评价、举报与通知仍处于后续路线图中。商品详情页当前不展示交易按钮，避免把尚未实现的下单/积分支付误解为已可用。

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
- **状态流转与权限**：PENDING → ON_SALE / REJECTED；ON_SALE → OFF_SHELF；OFF_SHELF / REJECTED → PENDING；编辑后回到 PENDING；任意非 DELETED 状态可由卖家软删除；越权、非法状态和非法图片归属分别返回 403 / 409 / 400
- **管理审核**：管理员只能审核 PENDING 商品；驳回必须填写原因；管理员不能审核自己发布的商品；每次通过/驳回写入 `admin_audit_logs`；管理员可查看包含 DELETED 在内各状态的商品
- **前端**：商品广场、商品详情（主图/缩略图切换）、发布商品、编辑商品、我的商品、商品审核；管理员用户管理页与商品审核页互相提供入口
- **测试**：新增 StageTwoIntegrationTest 5 个集成测试；当前全仓库 11 个后端测试全部通过
- **本地浏览器验收**：阶段二用临时 Playwright 脚本执行 53 项断言，全部通过，结果见 [docs/stage-2.md](docs/stage-2.md)；脚本未纳入仓库

### 之后会做什么

完整 8 阶段路线图见 [路线图](#9-路线图)。简而言之：阶段 1、2 已完成；接下来是阶段 3 积分账本与模拟充值/提现，阶段 4 订单与托管退款，阶段 5 评价、举报、通知和管理后台，阶段 6 文档与 CI，阶段 7 免费部署，阶段 8 简历与面试材料。

## 2. 功能截图（阶段一 + 阶段二）

截图来自本地 `local` profile。页面顶部的演示声明、演示账号、管理后台的审计提示和“演示边界”说明都是界面的一部分；商品配图是本地测试用合成图片，不对应真实交易。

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

阶段一的界面截图保留在 `docs/screenshots/stage1-*.png`，对应说明见 [阶段一交付说明](docs/stage-1.md)。

## 3. 技术选型

| 层次 | 选型 | 本次验证版本 | 选择原因 |
| --- | --- | --- | --- |
| 语言 | Java 21 LTS | 21.0.11 | 目标方向是后端/全栈；Java 后端岗位需求大，适合展示工程能力。已学过的 C/C++、SQL 课程基础有助于理解类型、SQL 和内存/并发，但需要补 JVM 生态 |
| 后端框架 | Spring Boot | 4.2.1 | 主流 Java Web 框架，安全、校验、测试生态完整；演示事务、统一响应和分层结构 |
| 认证/安全 | Spring Security | 7.2.1 | 不自写登录鉴权；使用成熟的 Session、CSRF、密码编码与访问控制 |
| ORM | MyBatis-Plus | 3.5.19 | SQL 和表结构清晰可见，适合数据库基础展示；Boot 4 使用专用 `mybatis-plus-spring-boot4-starter` |
| 数据库迁移 | Flyway | Spring Boot 托管 | 表结构有版本记录；阶段二以 V2 增量迁移接入商品与图片表 |
| 本地数据库 | H2（MODE=MySQL） | 2.5.252 | 本地启动零外部依赖，适合没有 Docker/MySQL 的 Windows 环境 |
| 目标数据库 | MySQL | 8.4 LTS（规划） | 更接近真实部署；`mysql` profile 已预留，本轮尚未在真实 MySQL 上验证 |
| 文件存储 | 本地磁盘 + `/uploads/**` 静态映射 | `./data/uploads` | 先跑通上传校验、权限和审核闭环；不引入对象存储依赖。单实例临时方案，阶段 7 部署前再评估 Railway Volume 或对象存储 |
| 前端 | Vue 3 + Vite + Element Plus + Pinia + Vue Router + Axios | Vue 3.5.48 / Vite 8.4.4 / Element Plus 2.14.10 / Pinia 4.1.1 / Vue Router 5.7.6 / Axios 1.22.0 | 能展示完整产品，又不会把学习重点全部压在复杂前端工程上；当前使用 JavaScript |
| 测试 | JUnit 5 + MockMvc + Spring Security Test | 11 个后端测试通过 | 用真实 Cookie/CSRF/Session 流程验证鉴权、隐私、图片校验与商品状态流转，而不是只测方法返回值 |
| 构建与工具 | Maven Wrapper、npm、Git | Maven Wrapper 3.3.4 / Node ≥ 22.12.0 | 不依赖本机安装的 Maven；Windows 环境已验证 |
| 部署（计划） | Railway Free 为主、Render Free 为备用 | 待阶段 7 实测 | 0 元预算优先；免费额度、休眠、数据库过期和 SMTP 限制需按平台最新政策核验 |

**为什么主投后端/全栈，而不是纯前端？** 目标岗位还未最终确定，但后端与全栈方向能配合已有的 C/C++、SQL、数据结构、网络和操作系统课程基础，也更能用一个项目讲清楚数据一致性、权限、事务和部署。前端在本项目中负责把流程完整呈现出来，后续如果求职方向偏前端，这个项目也可以扩展为完整全栈展示，但当前阶段不追求前端技术堆砌。

**刻意的取舍：**

- 不引入 Redis、Elasticsearch、消息队列、微服务、JWT，现阶段用单进程模块化单体就能把问题讲清楚
- 本地默认 H2 而不是强制 Docker/MySQL，降低启动门槛；真实 MySQL 留到部署阶段验证
- 登录态使用 Session 而不是 JWT：单体同源应用更容易做到服务端立即失效（暂停/封禁账号后旧会话马上失效）
- 图片先落本地磁盘并通过 `/uploads/**` 提供访问，接口保持为 `FileAssetService` / `file_assets` 表；部署阶段再替换为持久卷或对象存储
- 商品状态流转使用数据库行锁（`SELECT ... FOR UPDATE`）保证同一商品的审核/编辑/上下架不并发覆盖；暂不引入版本号、事件总线等更复杂的机制
- 先写集成测试和验收脚本，再继续增加功能；每阶段能运行、能演示、能解释

**预算约束：** 学习和演示流程以 0 元为目标，不购买域名或付费服务；所有平台免费额度与限制（Railway/Render 的休眠、数据库有效期、国内访问与备案等）都属于阶段 7 需要重新核验的内容。

> **版本时效性：** 上述版本是在 2026-12-19 的 Windows 开发环境实际验证过的组合。Spring Boot 4.x 与部分旧教程/旧 starter 不兼容，升级前请先查官方支持矩阵；部署平台的免费额度、国内备案政策也会变化，阶段 7 会重新核验。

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
    Service --> Mapper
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

商品状态机（阶段二，简化示意；任意未删除状态都可由卖家软删为 `DELETED`）：

```mermaid
stateDiagram-v2
    [*] --> PENDING: 发布 / 编辑保存
    PENDING --> ON_SALE: 管理员通过
    PENDING --> REJECTED: 管理员驳回（原因必填）
    ON_SALE --> OFF_SHELF: 卖家下架
    OFF_SHELF --> PENDING: 重新提交 / 编辑保存
    REJECTED --> PENDING: 重新提交 / 编辑保存
    ON_SALE --> PENDING: 编辑保存
    PENDING --> DELETED: 卖家软删除
    ON_SALE --> DELETED: 卖家软删除
    OFF_SHELF --> DELETED: 卖家软删除
    REJECTED --> DELETED: 卖家软删除
    DELETED --> [*]
```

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
- **公开主页与公开商品的最小化返回**：公开主页不返回邮箱/学号/联系方式/账号状态；公开商品详情只返回卖家公开资料，不返回联系方式。联系方式仅本人接口可见。
- **统一错误与校验**：请求校验、401/403、400 参数/上传错误、409 冲突、404、429 和 500 都返回统一 JSON 结构；生产环境隐藏白标错误页和堆栈。

> 上述机制中，MockMvc 集成测试已验证：CSRF、登录/注册、资料与隐私、校园验证码、管理员权限/封禁/审计、重复登录失败限流，以及图片上传校验/越权/重复图片、商品状态流转、公开搜索与卖家隐私、管理员不能审核自己的商品、被封禁卖家的商品隐藏。

## 5. 数据库与 API

### 5.1 当前数据库表（Flyway V1 + V2）

迁移文件：

- [V1__init_users_and_campus.sql](backend/src/main/resources/db/migration/V1__init_users_and_campus.sql)
- [V2__init_items_and_media.sql](backend/src/main/resources/db/migration/V2__init_items_and_media.sql)

| 表 | 用途 | 关键约束/字段 |
| --- | --- | --- |
| `users` | 用户、角色、账号状态、校园认证状态、资料、联系方式、信用分 | `email` 唯一、`student_id_hash` 唯一；密码只存哈希 |
| `campus_verification_requests` | 每次发送验证码的记录 | `user_id` 外键；存学号哈希/掩码、验证码哈希、状态、尝试次数、过期时间、请求 IP |
| `admin_audit_logs` | 管理员操作审计 | `admin_id` 外键；`action_type`、目标类型/ID、详情、时间 |
| `categories` | 商品分类（V2 预置 7 条） | `name` 唯一；`sort_order`、`enabled` |
| `file_assets` | 上传图片的元数据 | `uploader_id` 外键、`storage_key` 唯一、原始名、类型、大小、创建时间 |
| `items` | 商品主体与审核状态 | `seller_id` / `category_id` 外键；`price_points > 0`；状态、驳回原因、审核管理员、审核时间、创建/更新时间 |
| `item_images` | 商品与图片的关联 | `item_id` / `file_asset_id` 外键；排序；唯一约束（item, file） |

当前共有这 7 张表。订单、积分账户、积分流水、充值/提现审核、评价、举报、通知等表仍在后续阶段增量迁移；积分部分会采用复式记账（账户桶 + 分录，每笔交易分录之和为 0；积分流水可追溯）而不是直接改余额，详细设计会在阶段 3 随代码一起提交。图片二进制不在数据库里，而是存在本地上传目录，`file_assets` 记录元数据。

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
| PATCH | `/users/me` | 已登录 + CSRF | 更新资料 |
| PUT | `/users/me/contact` | 已登录 + CSRF | 更新联系方式 |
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

当前 `/api/v1` 接口合计 24 条（阶段一 12 条 + 阶段二 12 条），另有 `/actuator/health` 和 `/uploads/**` 静态图片访问。完整请求/响应字段、错误状态、状态机和验收记录见 [docs/stage-2.md](docs/stage-2.md)；阶段一字段见 [docs/stage-1.md](docs/stage-1.md)。

## 6. 快速启动

### 6.1 环境要求

- **JDK 21**（本次验证：21.0.11）。项目使用 Maven Wrapper，不需要单独安装 Maven。
- **Node.js ≥ 22.12.0**（本次验证：24.21.0）和 npm。
- 现代浏览器（推荐 Chrome）。
- 可选：MySQL 8.4（当前本机没有 Docker/MySQL，`mysql` profile 未实测；本地默认 H2 不需要它）。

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

打开 <http://localhost:8080>。默认使用 `local` profile：H2 文件库、自动执行 Flyway **V1 + V2**、创建演示账号和 7 个商品分类；数据文件在启动目录下的 `data/`（本节命令在 `backend` 目录启动，即 `backend/data/`），上传图片默认在 `backend/data/uploads/`。停止应用后删除该目录即可同时恢复数据库和上传文件；再次启动会重新 seed 演示账号与分类。**local 不会预置商品**，需要在页面上发布后由管理员审核。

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

打开 <http://localhost:5173>。Vite 开发模式和本端口代理基于仓库里的 `frontend/vite.config.js`；本次阶段二验收使用单端口构建产物进行浏览器验证。

### 6.4 演示账号

仅当 `local`/`test` profile 且 `seed-demo-data=true` 时创建（默认就是如此）。**不要把演示账号用于公网生产环境。**

| 角色 | 邮箱 | 密码 | 初始状态 | 用途 |
| --- | --- | --- | --- | --- |
| 管理员 | `admin@demo.edu.cn` | `Admin@123456` | 已认证，学号 `20200001`，管理员 | 登录后进入“管理后台”，搜索/封禁/解封用户；通过“商品审核”或 `/admin/items` 通过/驳回商品 |
| 已认证同学 | `alice@demo.edu.cn` | `Alice@123456` | 已认证，学号 `20230001`，普通用户 | 发布带图片商品、编辑、下架、重新提交、删除；在“我的商品”查看审核状态 |
| 未认证同学 | `bob@demo.edu.cn` | `Bob@123456` | 未认证，普通用户 | 先体验模拟校园认证（学号 `20230002`），认证后也可以发布商品 |

模拟校园认证流程：用 bob 登录 → “校园认证” → 输入 `20230002` → 发送演示验证码 → 页面直接显示 6 位演示码 → 填入并确认 → 个人中心显示“已认证”。**这是演示流程，验证码不通过真实邮件发送。**

商品演示需要自己创建数据：用 alice 登录 → “发布商品” → 填写信息并上传 1–5 张 JPG/PNG（每张 ≤5MB）→ 提交后商品变为“待审核”；用 admin 登录 → “管理后台” → “商品审核” → 通过或驳回并填写原因；“商品广场”只展示已通过且卖家未被封禁的商品。管理员不能审核自己发布的商品。

### 6.5 测试与重置

```powershell
cd backend
.\mvnw.cmd test
```

本轮实际结果：`Tests run: 11, Failures: 0, Errors: 0, Skipped: 0`（1 个上下文加载测试 + 5 个阶段一集成测试 + 5 个阶段二集成测试；其中 StageTwoIntegrationTest 覆盖上传校验、状态流转、搜索筛选分页、权限/隐私、管理员禁止自审和封禁卖家商品隐藏）。集成测试使用 `test` profile 的 H2 内存库和 `./target/test-uploads/` 上传目录，不会修改 `local` 的数据。

阶段二本地浏览器验收使用临时 Playwright 脚本（未纳入仓库），53 项断言全部通过，页面错误 0、意外 console error 0；5 条预期 401 来自首次探测 `/auth/me`。完整记录见 [docs/stage-2.md](docs/stage-2.md)。若要重新验收，需要先保证 local 数据是干净初始状态；脚本会先创建 3 件商品并假定管理员第一次恰好看到 3 件待审核商品。

手动验收路径（阶段二）：

1. **发布**：用 alice 登录 → “发布商品” → 填写标题、描述、分类、积分价、成色、可选地点，上传 1–5 张 JPG/PNG → 提交；在“我的商品”应看到“待审核”，公开“商品广场”暂时看不到它。
2. **审核**：用 admin 登录 → “管理后台” → “商品审核”；对待审核商品执行通过/驳回。驳回不填原因应被拦截；通过后商品出现在公开广场，驳回后 alice 的“我的商品”显示原因。
3. **搜索与隐私**：退出后在“商品广场”按关键词、分类、最低/最高积分、排序筛选；打开商品详情检查主图/缩略图切换。公开详情不应出现邮箱、学号或联系方式，也不应显示交易按钮。
4. **卖家操作**：用 alice 登录，在“我的商品”编辑被驳回的商品并保存，状态应回到“待审核”；在售商品可下架、重新提交审核；删除为软删除，管理员可在“已删除”筛选中看到它。
5. **权限边界**：管理员自己的商品不显示通过/驳回；被封禁卖家的商品会从公开搜索和详情中消失；未登录访问发布/我的商品入口应跳到登录页并带 `redirect`。

阶段一的回归验收路径（CSRF、注册、资料隐私、模拟校园认证、封禁立即生效）见 [docs/stage-1.md](docs/stage-1.md) 的 5.2 节“本地浏览器验收”。

### 6.6 可选：MySQL profile（本轮未验证）

`application-mysql.yml` 已预留 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD`，数据库需要是 MySQL 8.x 并提前创建 `campus_market`（utf8mb4）。示例：

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/campus_market?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "your-password"
$env:APP_SEED_DEMO_DATA = "true"   # 仅演示环境；公网部署请设为 false
java -jar .\target\campus-market-0.0.1-SNAPSHOT.jar --spring.profiles.active=mysql
```

**事实与限制：** 本轮开发机没有 Docker/MySQL，`mysql` profile 只完成了配置和代码路径准备，尚未连接真实 MySQL 验证；阶段 7 部署前会先验证。H2 2.5.252 高于 Flyway 已验证的 2.3.232，测试中有 WARN，但迁移和测试通过。图片仍保存到本地 `app.storage.upload-dir`，不会因为切换 MySQL 而变成对象存储。

### 6.7 环境变量模板

仓库提供 [.env.example](.env.example)，列出 `APP_*` 和 `DB_*` 变量名与安全默认值，不包含任何真实密钥。**Spring Boot 不会自动加载 `.env` 文件**：本地 `local` profile 不需要它；部署平台或后续 Docker Compose 可以直接使用其中的变量名注入环境。自助部署前必须替换 `APP_STUDENT_ID_PEPPER`、`APP_VERIFICATION_CODE_PEPPER`，并把 `APP_SEED_DEMO_DATA` 设为 `false`（或仅在演示环境临时打开）。阶段二新增 `APP_UPLOAD_DIR` 控制本地图片目录（默认 `./data/uploads`，相对路径以启动进程工作目录为基准；该目录不纳入 Git）。

## 7. 安全、隐私与合规

已实现的安全措施见第 4 节。与合规的关系需要单独强调：

- 当前仓库**没有任何真实支付通道、真实资金账户、真实积分发行、充值或提现接口**；阶段二的“积分价”只是演示定价，不产生余额变动或资金流。
- **图片是用户生成内容。** 本地存储的图片通过 `/uploads/**` 公开 URL 访问，当前只做格式/大小/尺寸/上传频率校验，不做病毒扫描、EXIF 清理、内容审核或浏览器端的访问控制。演示阶段只使用本地合成的商品图片；真实上线需要更完整的内容安全、存储隔离和访问控制方案。
- 后续的积分充值与提现，设计边界是：**仅模拟/沙箱**、界面和接口明确标注演示用途、充值积分不进入可提现额度、提现只针对已完成订单的模拟销售所得并经过管理员审核、禁止用户之间直接转账、所有积分变化留双分录流水。这些是产品设计约束，**不等于真实上线就合规**。
- 如果未来真实上线涉及用户充值、余额、提现、平台代收代付或代卖家结算，可能涉及支付业务许可、预付卡/单用途卡、资金存管、平台主体责任、ICP/EDI 等许可与备案、税务、个人信息保护、卖家实名等条件。本项目不会实现个人收款码、私户结算、虚构订单、站外交易等规避监管的方式。
- **本项目不是法律意见。** 真实上线前应请律师和主管部门确认；具体要求可能随时间和业务模式变化。

详细说明与参考法规链接见 [docs/compliance.md](docs/compliance.md)。该文档仅用于说明风险与设计边界，不构成合规承诺或法律建议。

## 8. 已知不足

**范围与功能限制**

- 目前只有阶段一和阶段二：用户、模拟校园认证、个人资料/联系方式、管理员用户管理，以及分类、商品、图片上传/审核、搜索/详情/我的商品；订单、积分账户、充值/提现、评价、举报、通知仍尚未实现。
- 商品详情不提供交易按钮；下单、积分托管、退款等交易流程属于阶段 4，当前只演示商品浏览、发布、审核和卖家管理。
- 校园认证是**模拟实现**，没有接学校系统、没有真实邮件或 SSO；验证码直接返回给页面，仅用于演示。`demo-mode=false` 时会禁用验证码发送，当前还没有真实邮箱适配器。
- 信用分字段默认为 100，但信用分计算和举报风控尚未实现。
- 联系方式的“订单支付后向交易对方展示”规则尚未实现；当前只有本人可读写，公开商品/主页接口不返回。
- 商品分类来自 V1/V2 预置数据，没有分类管理后台；管理员只能审核 PENDING 商品，不能直接强制下架已上架的 ON_SALE 商品（卖家可以自行下架）；审计日志已写入数据库，但还没有审计日志查询页面。

**图片与搜索限制**

- 图片存储是单机本地磁盘 + 公开 `/uploads/**` 映射，重启/多实例/临时文件系统下可能丢失或无法共享；部署前需要持久卷或对象存储。
- 商品软删除不会删除图片文件；上传后没有关联到商品的图片、以及被替换的旧图片也没有自动清理任务，可能留下孤儿文件。
- 图片只支持 JPG/PNG；没有压缩、缩略图、病毒扫描、EXIF 清除或图像内容审核；当前本地测试图片是合成素材。
- 商品搜索使用 SQL `LIKE`/简单筛选，没有全文索引、Elasticsearch 或高级相关度排序；只适合演示规模的数据量。
- 上传频率限制和登录限流一样使用进程内 Caffeine，重启会清空，多实例不能共享。

**验证与运维限制**

- 本机没有 Docker/MySQL，`mysql` profile 和 MySQL 8.4 的完整运行未实测；H2 2.5.252 触发了 Flyway 的版本兼容 WARN（测试仍通过）。
- 会话、登录限流和上传限流都存在当前进程内存中：重启会清空；部署多实例时无法共享状态。当前按单实例演示设计，后续可考虑 Redis、粘性会话或外部限流。
- 尚未实现找回密码、修改密码、邮箱注册验证、图形验证码；注册接口在公开部署时有被批量注册的风险。
- 前端依赖手动整包引入，Vite 构建时有主 JS chunk 超过 500 kB 的警告（阶段二构建约 1.17 MB JS，gzip 378 kB）；后续可以按需引入、路由拆包。
- 还没有 GitHub Actions CI、Dockerfile、真实部署环境和自动备份；这些属于阶段 6–7。
- 浏览器自动化脚本用于本地验收后未提交到仓库；当前纳入仓库的是 11 个后端自动化测试。后续可补充 Playwright 测试套件。
- 页面首次打开时，未登录的 `/auth/me` 会返回 401，浏览器 DevTools 可能显示一条 401 网络记录；这是探测登录态的正常结果，前端把它处理为“未登录”，不是页面错误。

## 9. 路线图

| 阶段 | 计划内容 | 计划投入 | 状态 |
| --- | --- | --- | --- |
| 0 | 环境核对、Spring Boot 骨架、依赖兼容性验证 | 2–3 h | 已完成 |
| 1 | 用户注册登录、Session/CSRF、模拟校园认证、资料/联系方式、管理员用户管理、前端基础、测试与说明 | 15 h | 已完成 |
| 2 | 商品分类、图片上传/存储、发布、搜索、详情、上下架、编辑删除、商品审核、我的商品 | 15 h | **已完成（当前版本）** |
| 3 | 积分账户/双分录流水、冻结/解冻/托管、模拟充值与后台审核、模拟提现与后台审核 | 15 h | 未开始 |
| 4 | 下单、积分支付、订单状态机、确认收货、取消/退款、并发与幂等 | 15 h | 未开始 |
| 5 | 评价、举报与风控、通知、信用分、完整管理后台、数据统计 | 15 h | 未开始 |
| 6 | 前端收口、README/docs 完善、CI、测试补充 | 10 h | 未开始 |
| 7 | Railway/Render 免费部署验证、HTTPS/Cookie、环境变量与演示数据策略、图片持久化、部署文档 | 10 h | 未开始 |
| 8 | 简历项目描述、演示脚本、面试技术亮点整理 | 5 h | 未开始 |

预计每周投入 15 小时以上；阶段 6 结束后可整理出一版可投递的仓库和演示。**阶段 7 的部署计划**以 Railway Free 为主、Render 为备用：免费额度、单服务资源、休眠、临时磁盘/数据库到期、SMTP 封禁、域名和备案等限制需要在实施前重新核对平台最新政策；本项目不购买付费域名，也不默认国内云服务免费。阶段二的本地图片存储也需要在部署阶段替换为平台上的持久卷或对象存储，否则休眠/重新部署可能丢失文件。

后续阶段的产品边界继续遵守：

- 积分充值和提现只做模拟/沙箱，不接真实支付通道、不处理真实资金
- 用户不能直接互相转账；提现只允许已结算的模拟销售所得，并经管理员审核
- 联系方式只在订单支付成功后向交易对方展示（订单阶段实现）
- 真实上线前先解决支付/预付卡/资金存管/备案/税务/个人信息保护等问题，不做规避监管的设计

## 10. 项目结构

```text
.
├─ backend/                                   Spring Boot 后端
│  ├─ src/main/java/com/campusmarket/
│  │  ├─ common/                              统一响应、异常处理、分页对象
│  │  ├─ config/                              安全配置、MyBatis-Plus、WebConfig、存储属性、演示数据
│  │  ├─ controller/                          /api/v1 接口（认证、用户、校园、分类、文件、商品、管理）
│  │  ├─ domain/                              用户/认证/审计/分类/文件/商品实体与枚举
│  │  ├─ dto/                                 请求/响应 record
│  │  ├─ mapper/                              MyBatis-Plus Mapper（含商品行锁查询）
│  │  ├─ security/                            密码、HMAC、登录/上传限流、活跃用户过滤器
│  │  └─ service/                             用户、认证、校园认证、分类、文件、商品业务规则
│  ├─ src/main/resources/
│  │  ├─ application.yml                      全局配置
│  │  ├─ application-local.yml                H2 本地 profile
│  │  ├─ application-mysql.yml                MySQL profile
│  │  ├─ application-test.yml                 测试 profile
│  │  └─ db/migration/                        V1 用户/认证/审计，V2 商品/分类/图片
│  └─ src/test/java/com/campusmarket/         11 个后端测试
├─ frontend/                                  Vue 3 前端
│  ├─ src/api/http.js                         Axios、CSRF、统一错误
│  ├─ src/components/ItemCard.vue             商品卡片
│  ├─ src/stores/auth.js                      登录态 Pinia store
│  ├─ src/router/index.js                     路由与权限守卫（含 6 条商品/审核路由）
│  ├─ src/styles/                             main.css、stage2.css
│  ├─ src/utils/labels.js                     用户/商品状态与成色文案
│  ├─ src/views/                              12 个页面视图（含商品、我的商品、审核）
│  └─ vite.config.js                          开发代理（/api、/uploads）与构建输出
├─ docs/
│  ├─ screenshots/                            阶段一与阶段二界面截图
│  ├─ stage-1.md                              阶段一设计与验收说明
│  ├─ stage-2.md                              阶段二设计与验收说明
│  └─ compliance.md                           演示边界与真实上线风险说明
├─ .env.example                               环境变量模板（无密钥）
├─ .gitignore
└─ README.md
```

更细的目录和字段说明见 [docs/stage-1.md](docs/stage-1.md) 和 [docs/stage-2.md](docs/stage-2.md)。

## 11. 文档与版本说明

- [阶段一交付说明](docs/stage-1.md)：账号/认证、隐私、管理员用户管理、API 字段、数据库表、测试与验收记录
- [阶段二交付说明](docs/stage-2.md)：商品分类、图片上传、搜索、状态机、管理员审核、我的商品、测试与验收记录
- [合规与演示边界](docs/compliance.md)：为什么当前只能做模拟充提、真实上线会涉及什么
- [演示截图目录](docs/screenshots/)

本文档中的**确定事实**：本机 Windows 环境、JDK 21.0.11、Spring Boot 4.2.1、Spring Security 7.2.1、MyBatis-Plus 3.5.19、Vue 3.5.48 等版本下的运行和测试结果；11 个后端测试全部通过；阶段一与阶段二的接口和页面已在本地 H2 上验证；阶段二临时浏览器验收 53 项断言通过。<br>
**需要自行验证或会变化的信息**：依赖的新版本与兼容性、Flyway 对较新 H2 的兼容性（本机是 2.5.252，出现 WARN）、MySQL profile（未实测）、Railway/Render 的免费额度和休眠/数据库有效期、国内 ICP 备案与支付/预付卡/资金存管等法规要求。真实上线前请以官方文档、平台控制台和主管部门/律师意见为准。
