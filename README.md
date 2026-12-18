# 校园集市 · 校园二手物品交易平台

> **一个以后端为重点、面向实习求职的全栈作品集项目**  
> 当前进度：**阶段 1 / 8**（账号、模拟校园认证、隐私与用户管理）  
> 本次验证时间：2026-12-19

> **演示声明：本项目仅用于学习和求职展示，不接入真实支付通道，不处理真实资金。**  
> 后续阶段会出现的“积分充值”“积分提现”等功能全部是模拟/沙箱流程，不会产生真实扣款或打款；界面和文档会持续保留这一声明。项目当前还没有任何积分、充值或提现代码。

## 1. 项目简介与当前状态

「校园集市」面向高校学生之间的二手物品交易场景，规划以**模拟积分**作为交易媒介，覆盖商品发布、订单、积分、评价、举报和管理后台。项目按 8 个阶段推进，每个阶段都交付可运行代码、测试与验收记录，而不是先堆出一个无法运行的“大而全”仓库。

阶段一先解决交易平台最底层、也最能体现后端基本功的问题：**账号、登录态、接口防护、隐私边界、模拟校园认证和用户管理**。这样做是因为后续的商品、订单和积分都依赖可信的用户身份、可审计的管理动作以及正确的数据边界；如果这些没有做好，后面的“积分”和“托管”只是表面功能。

当前仓库是**可运行的阶段一版本**，不是完整交易平台；商品、订单、积分、充值/提现等功能仍处于后续路线图中。

### 阶段一已完成

- 注册、登录、退出：邮箱 + 密码；密码 BCrypt 存储；登录失败统一提示并按邮箱限流
- 登录态：Spring Security + HttpSession；修改操作要求 CSRF token
- 个人资料与联系方式：编辑昵称、学校、专业、年级、简介；存储微信、QQ、手机号
- 公开主页：公开接口只返回昵称、校园认证状态、学校、专业、年级、简介、信用分等展示信息，不返回邮箱、学号、联系方式或账号状态
- 模拟校园认证：学号 + 6 位邮箱验证码；验证码和学号只落库 HMAC 哈希与掩码；包含过期、重发和尝试次数限制
- 管理后台起点：管理员分页搜索用户、封禁/解封普通用户；禁止修改自己和管理员账号；写入审计日志；封禁后旧 Session 立即失效
- 前端：Vue 3 + Vite + Element Plus + Pinia + Vue Router；包含首页、登录、注册、个人中心、校园认证、用户管理、404 页面
- 测试：6 个后端测试全部通过；本地浏览器自动化验收 26 项断言全部通过（临时脚本，未纳入仓库）
- 部署准备：`local`（H2，零依赖）、`mysql`（环境变量驱动）、`test` 三套 profile；Flyway 管理数据库迁移

### 之后会做什么

完整 8 阶段路线图见 [路线图](#9-路线图)。简而言之：阶段 2 商品与图片，阶段 3 积分账本与模拟充值/提现，阶段 4 订单与托管退款，阶段 5 评价、举报、通知和管理后台，阶段 6 文档与 CI，阶段 7 免费部署，阶段 8 简历与面试材料。

## 2. 功能截图（阶段一）

截图来自本地演示环境。页面顶部的演示声明、演示账号、管理后台的审计提示都是界面的一部分。

<table>
  <tr>
    <td align="center" width="50%"><strong>首页</strong><br/><img src="docs/screenshots/stage1-home.png" alt="首页" width="560"></td>
    <td align="center" width="50%"><strong>登录页</strong><br/><img src="docs/screenshots/stage1-login.png" alt="登录页" width="560"></td>
  </tr>
  <tr>
    <td align="center" width="50%"><strong>管理员用户管理</strong><br/><img src="docs/screenshots/stage1-admin-users.png" alt="管理员用户管理" width="560"></td>
    <td align="center" width="50%"><strong>个人中心与公开主页预览</strong><br/><img src="docs/screenshots/stage1-profile.png" alt="个人中心" width="560"></td>
  </tr>
  <tr>
    <td align="center" width="50%"><strong>模拟校园认证</strong><br/><img src="docs/screenshots/stage1-campus-verify.png" alt="模拟校园认证" width="560"></td>
    <td align="center" width="50%"><strong>演示验证码展示</strong><br/><img src="docs/screenshots/stage1-campus-code.png" alt="演示验证码" width="560"></td>
  </tr>
</table>

> 截图中的联系方式“alice_demo / 123456789 / 13800000000”为本地自动化验收写入的演示数据。验证码只在 `demo-mode=true` 时直接展示，真实产品不能这样返回。

## 3. 技术选型

| 层次 | 选型 | 本次验证版本 | 选择原因 |
| --- | --- | --- | --- |
| 语言 | Java 21 LTS | 21.0.11 | 目标方向是后端/全栈；Java 后端岗位需求大，适合展示工程能力。已学过的 C/C++、SQL 课程基础有助于理解类型、SQL 和内存/并发，但需要补 JVM 生态 |
| 后端框架 | Spring Boot | 4.2.1 | 主流 Java Web 框架，安全、校验、测试生态完整；演示事务、统一响应和分层结构 |
| 认证/安全 | Spring Security | 7.2.1 | 不自写登录鉴权；使用成熟的 Session、CSRF、密码编码与访问控制 |
| ORM | MyBatis-Plus | 3.5.19 | SQL 和表结构清晰可见，适合数据库基础展示；Boot 4 使用专用 `mybatis-plus-spring-boot4-starter` |
| 数据库迁移 | Flyway | Spring Boot 托管 | 表结构有版本记录，后续订单/积分表可以增量迁移 |
| 本地数据库 | H2（MODE=MySQL） | 2.5.252 | 本地启动零外部依赖，适合没有 Docker/MySQL 的 Windows 环境 |
| 目标数据库 | MySQL | 8.4 LTS（规划） | 更接近真实部署；`mysql` profile 已预留，本轮尚未在真实 MySQL 上验证 |
| 前端 | Vue 3 + Vite + Element Plus + Pinia + Vue Router + Axios | Vue 3.5.48 / Vite 8.4.4 / Element Plus 2.14.10 / Pinia 4.1.1 / Vue Router 5.7.6 / Axios 1.22.0 | 能展示完整产品，又不会把学习重点全部压在复杂前端工程上；本阶段使用 JavaScript |
| 测试 | JUnit 5 + MockMvc + Spring Security Test | Spring Boot 托管 | 用真实 Cookie/CSRF/Session 流程验证鉴权与隐私边界，而不是只测方法返回值 |
| 构建与工具 | Maven Wrapper、npm、Git | Maven Wrapper 3.3.4 / Node ≥ 22.12.0 | 不依赖本机安装的 Maven；Windows 环境已验证 |
| 部署（计划） | Railway Free 为主、Render Free 为备用 | 待阶段 7 实测 | 0 元预算优先；免费额度、休眠、数据库过期和 SMTP 限制需按平台最新政策核验 |

**为什么主投后端/全栈，而不是纯前端？** 目标岗位还未最终确定，但后端与全栈方向能配合已有的 C/C++、SQL、数据结构、网络和操作系统课程基础，也更能用一个项目讲清楚数据一致性、权限、事务和部署。前端在本项目中负责把流程完整呈现出来，后续如果求职方向偏前端，这个项目也可以扩展为完整全栈展示，但阶段一不追求前端技术堆砌。

**刻意的取舍：**

- 不引入 Redis、Elasticsearch、消息队列、微服务、JWT，现阶段用单进程模块化单体就能把问题讲清楚
- 本地默认 H2 而不是强制 Docker/MySQL，降低启动门槛；真实 MySQL 留到部署阶段验证
- 登录态使用 Session 而不是 JWT：单体同源应用更容易做到服务端立即失效（暂停/封禁账号后旧会话马上失效）
- 先写集成测试和验收脚本，再继续增加功能；每阶段能运行、能演示、能解释

> **版本时效性：** 上述版本是在 2026-12-19 的 Windows 开发环境实际验证过的组合。Spring Boot 4.x 与部分旧教程/旧 starter 不兼容，升级前请先查官方支持矩阵；部署平台的免费额度、国内备案政策也会变化，阶段 7 会重新核验。

## 4. 架构与关键流程

当前是**模块化单体**：一个 Spring Boot 进程同时提供 `/api/v1` 接口和构建后的 Vue 静态页面；开发时 Vite 运行在 5173，并把 `/api` 代理到 8080。

```mermaid
flowchart LR
    Browser["浏览器<br/>Vue 3 + Element Plus"]
    subgraph BE["Spring Boot 应用"]
        Static["静态前端 / SPA 路由"]
        Security["Spring Security<br/>Session + CSRF"]
        API["REST API /api/v1"]
        Service["Service / 事务"]
        Mapper["MyBatis-Plus Mapper"]
        Flyway["Flyway 迁移"]
    end
    DB[("H2（local）<br/>MySQL（mysql profile）")]
    Browser -->|"GET / 和静态资源"| Static
    Browser -->|"JSON + Cookie"| Security
    Security --> API
    API --> Service
    Service --> Mapper
    Mapper --> DB
    Flyway --> DB
```

本阶段的核心安全流程（简化示意）：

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

关键安全/隐私设计：

- **CSRF 双提交 Cookie**：Session Cookie 为 `HttpOnly`、`SameSite=Lax`；CSRF Cookie `XSRF-TOKEN` 需要由前端 JS 读取，所以不设为 HttpOnly，前端把值放进 `X-XSRF-TOKEN` 请求头。无 token 的写请求返回 403。
- **密码**：BCrypt 哈希；登录失败统一使用“邮箱或密码错误，或账号不可用”，避免通过错误文案枚举账号。
- **登录限流**：同一邮箱 15 分钟内最多 5 次失败，超过后返回 429；防刷状态使用 Caffeine 内存缓存。
- **学号隐私**：学号先规范化（去空格/连字符、转大写），再用带 pepper 的 HMAC-SHA256 存储；页面只显示首尾掩码。相同学号只能绑定一个账号。
- **邮箱验证码**：6 位数字，HMAC 绑定“用户 + 学号哈希 + 验证码”；10 分钟有效、最多 5 次尝试、60 秒重发限制、同一 IP 每小时最多 30 次。**演示模式下验证码直接返回给页面，不发送真实邮件**；`demo-mode=false` 时发送接口会明确返回 503，避免误以为有真实邮箱能力。
- **封禁立即生效**：`ActiveUserFilter` 对每个已认证请求回查账号状态，BANNED 账号的旧 Session 立即失效。管理员不能封禁自己或管理员账号，变更写入 `admin_audit_logs`。
- **公开主页最小化返回**：公开接口只返回展示字段；联系方式仅本人接口可见。订单支付后向交易对方展示联系方式的规则将在订单阶段实现。
- **统一错误与校验**：请求校验、401/403、409 冲突、404、429 和 500 都返回统一 JSON 结构；生产环境隐藏白标错误页和堆栈。

> 上述机制中，MockMvc 集成测试已验证：CSRF、登录/注册、资料与隐私、校园验证码、管理员权限/封禁/审计、重复登录失败限流。

## 5. 数据库与 API

### 5.1 当前数据库表（Flyway V1）

迁移文件：[backend/src/main/resources/db/migration/V1__init_users_and_campus.sql](backend/src/main/resources/db/migration/V1__init_users_and_campus.sql)

| 表 | 用途 | 关键约束/字段 |
| --- | --- | --- |
| `users` | 用户、角色、账号状态、校园认证状态、资料、联系方式、信用分 | `email` 唯一、`student_id_hash` 唯一；密码只存哈希 |
| `campus_verification_requests` | 每次发送验证码的记录 | `user_id` 外键；存学号哈希/掩码、验证码哈希、状态、尝试次数、过期时间、请求 IP |
| `admin_audit_logs` | 管理员操作审计 | `admin_id` 外键；`action_type`、目标类型/ID、详情、时间 |

当前只有这 3 张表。完整规划中的商品、订单、积分账户、积分流水、充值/提现审核、评价、举报、通知等表将在后续阶段逐步迁移；积分部分会采用复式记账（账户桶 + 分录，每笔交易分录之和为 0；积分流水可追溯）而不是直接改余额，详细设计会在阶段 3 随代码一起提交。

### 5.2 当前 API（前缀 `/api/v1`）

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

另有 `/actuator/health` 供部署健康检查。完整请求/响应字段、服务规则和验收记录见 [docs/stage-1.md](docs/stage-1.md)。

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

打开 <http://localhost:8080>。默认使用 `local` profile：H2 文件库、自动执行 Flyway V1、创建演示账号；数据文件在 `backend/data/` 下。停止应用后删除该目录即可恢复初始数据。

> 说明：`backend/src/main/resources/static/` 是前端构建产物，默认被 `.gitignore` 忽略；从 GitHub 克隆后要先执行上面的前端构建。Linux/macOS 将 `npm.cmd` 换成 `npm`、`.\mvnw.cmd` 换成 `./mvnw`。

### 6.3 方式 B：开发模式（前后端热更新）

```powershell
# 终端 1：后端
cd backend
.\mvnw.cmd spring-boot:run

# 终端 2：前端（Vite 会在 5173 启动，并把 /api 代理到 8080）
cd frontend
npm.cmd install
npm.cmd run dev
```

打开 <http://localhost:5173>。Vite 开发模式和本端口代理基于仓库里的 `frontend/vite.config.js`；本次阶段验收使用单端口构建产物进行浏览器验证。

### 6.4 演示账号

仅当 `local`/`test` profile 且 `seed-demo-data=true` 时创建（默认就是如此）。**不要把演示账号用于公网生产环境。**

| 角色 | 邮箱 | 密码 | 初始状态 | 用途 |
| --- | --- | --- | --- | --- |
| 管理员 | `admin@demo.edu.cn` | `Admin@123456` | 已认证，学号 `20200001` | 登录后进入“管理后台”，搜索/封禁/解封用户 |
| 已认证同学 | `alice@demo.edu.cn` | `Alice@123456` | 已认证，学号 `20230001` | 编辑资料、保存联系方式、查看公开主页隐私预览 |
| 未认证同学 | `bob@demo.edu.cn` | `Bob@123456` | 未认证 | 体验模拟校园认证；可输入学号 `20230002` |

模拟校园认证流程：用 bob 登录 → “校园认证” → 输入 `20230002` → 发送演示验证码 → 页面直接显示 6 位演示码 → 填入并确认 → 个人中心显示“已认证”。**这是演示流程，验证码不通过真实邮件发送。**

### 6.5 测试与重置

```powershell
cd backend
.\mvnw.cmd test
```

本阶段实际结果：`Tests run: 6, Failures: 0, Errors: 0, Skipped: 0`（1 个上下文加载测试 + 5 个阶段一集成测试）。集成测试使用 `test` profile 的 H2 内存库，不会修改 `local` 的数据。

手动验收路径：

1. **CSRF 与注册**：在登录页注册新账号；随后用新账号登录。
2. **管理员**：用管理员账号进入“管理后台”，搜索 `bob`，封禁再解封；当前管理员行应显示“当前账号”且没有操作按钮。
3. **资料与隐私**：用 alice 登录，修改简介并保存联系方式；点击“刷新”预览公开主页，页面和 `GET /api/v1/users/2` 都不应出现邮箱、学号、联系方式。
4. **校园认证**：用 bob 登录，按 6.4 节完成模拟认证；错误验证码、重复学号、过期验证码应被拒绝。
5. **封禁立即生效**：管理员封禁一个正在登录的普通用户后，该用户的请求应立即返回 401，且不能再次登录。

### 6.6 可选：MySQL profile（本轮未验证）

`application-mysql.yml` 已预留 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD`，数据库需要是 MySQL 8.x 并提前创建 `campus_market`（utf8mb4）。示例：

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/campus_market?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "your-password"
$env:APP_SEED_DEMO_DATA = "true"   # 仅演示环境；公网部署请设为 false
java -jar .\target\campus-market-0.0.1-SNAPSHOT.jar --spring.profiles.active=mysql
```

**事实与限制：** 本轮开发机没有 Docker/MySQL，`mysql` profile 只完成了配置和代码路径准备，尚未连接真实 MySQL 验证；阶段 7 部署前会先验证。H2 2.5.252 高于 Flyway 已验证的 2.3.232，测试中有 WARN，但迁移和测试通过。

### 6.7 环境变量模板

仓库提供 [.env.example](.env.example)，列出 `APP_*` 和 `DB_*` 变量名与安全默认值，不包含任何真实密钥。**Spring Boot 不会自动加载 `.env` 文件**：本地 `local` profile 不需要它；部署平台或后续 Docker Compose 可以直接使用其中的变量名注入环境。自助部署前必须替换 `APP_STUDENT_ID_PEPPER`、`APP_VERIFICATION_CODE_PEPPER`，并把 `APP_SEED_DEMO_DATA` 设为 `false`（或仅在演示环境临时打开）。

## 7. 安全、隐私与合规

本阶段已实现的安全措施见第 4 节。与合规的关系需要单独强调：

- 当前仓库**没有任何真实支付通道、真实资金账户、积分发行、充值或提现接口**；阶段一的“积分”仍只是一个演示声明和后续路线图。
- 后续的积分充值与提现，设计边界是：**仅模拟/沙箱**、界面和接口明确标注演示用途、充值积分不进入可提现额度、提现只针对已完成订单的模拟销售所得并经过管理员审核、禁止用户之间直接转账、所有积分变化留双分录流水。这些是产品设计约束，**不等于真实上线就合规**。
- 如果未来真实上线涉及用户充值、余额、提现、平台代收代付或代卖家结算，可能涉及支付业务许可、预付卡/单用途卡、资金存管、平台主体责任、ICP/EDI 等许可与备案、税务、个人信息保护、卖家实名等条件。本项目不会实现个人收款码、私户结算、虚构订单、站外交易等规避监管的方式。
- **本项目不是法律意见。** 真实上线前应请律师和主管部门确认；具体要求可能随时间和业务模式变化。

详细说明与参考法规链接见 [docs/compliance.md](docs/compliance.md)。该文档仅用于说明风险与设计边界，不构成合规承诺或法律建议。

## 8. 已知不足

**范围限制**

- 目前只有阶段一：用户、模拟校园认证、资料/联系方式、管理员用户管理；商品发布、图片、订单、积分、充值/提现、评价、举报和通知均尚未实现。
- 校园认证是**模拟实现**，没有接学校系统、没有真实邮件或 SSO；验证码直接返回给页面，仅用于演示。`demo-mode=false` 时会禁用验证码发送，当前还没有真实邮箱适配器。
- 信用分字段默认为 100，但信用分计算和举报风控尚未实现。
- 联系方式的“订单支付后向交易对方展示”规则尚未实现；当前只有本人可读写，公开接口不返回。

**验证/运维限制**

- 本机没有 Docker/MySQL，`mysql` profile 和 MySQL 8.4 的完整运行未实测；H2 2.5.252 触发了 Flyway 的版本兼容 WARN（测试仍通过）。
- 会话和登录限流都存在当前进程内存中：重启会清空；部署多实例时无法共享 Session/限流状态。当前按单实例演示设计，后续可考虑 Redis 或粘性会话。
- 尚未实现找回密码、修改密码、邮箱注册验证、图形验证码；注册接口在公开部署时有被批量注册的风险。
- 前端依赖手动整包引入，Vite 构建时有主 JS chunk 超过 500 kB 的警告；阶段 6 可以按需引入/路由拆包。
- 还没有 GitHub Actions CI、Dockerfile、真实部署环境和自动备份；这些属于阶段 6–7。
- 管理后台当前只实现了用户管理；审计日志写入数据库，但还没有审计日志查询页面。
- 浏览器自动化脚本用于本地验收后未提交到仓库；当前纳入仓库的是 6 个后端自动化测试。后续可补充 Playwright 测试套件。
- 页面首次打开时，未登录的 `/auth/me` 会返回 401，浏览器 DevTools 可能显示一条 401 网络记录；这是探测登录态的正常结果，前端把它处理为“未登录”，不是页面错误。

## 9. 路线图

| 阶段 | 计划内容 | 计划投入 | 状态 |
| --- | --- | --- | --- |
| 0 | 环境核对、Spring Boot 骨架、依赖兼容性验证 | 2–3 h | 已完成 |
| 1 | 用户注册登录、Session/CSRF、模拟校园认证、资料/联系方式、管理员用户管理、前端基础、测试与说明 | 15 h | **已完成（本仓库当前版本）** |
| 2 | 商品发布、图片上传/存储、分类、搜索、详情、上下架、编辑删除、商品审核 | 15 h | 未开始 |
| 3 | 积分账户/双分录流水、冻结/解冻/托管、模拟充值与后台审核、模拟提现与后台审核 | 15 h | 未开始 |
| 4 | 下单、积分支付、订单状态机、确认收货、取消/退款、并发与幂等 | 15 h | 未开始 |
| 5 | 评价、举报与风控、通知、信用分、完整管理后台、数据统计 | 15 h | 未开始 |
| 6 | 前端收口、README/docs 完善、CI、测试补充 | 10 h | 未开始 |
| 7 | Railway/Render 免费部署验证、HTTPS/Cookie、环境变量与演示数据策略、部署文档 | 10 h | 未开始 |
| 8 | 简历项目描述、演示脚本、面试技术亮点整理 | 5 h | 未开始 |

预计每周投入 15 小时以上；阶段 6 结束后可整理出一版可投递的仓库和演示。**阶段 7 的部署计划**以 Railway Free 为主、Render 为备用：免费额度、单服务资源、休眠、临时磁盘/数据库到期、SMTP 封禁、域名和备案等限制需要在实施前重新核对平台最新政策；本项目不购买付费域名，也不默认国内云服务免费。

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
│  │  ├─ config/                              安全配置、MyBatis-Plus、演示数据初始化
│  │  ├─ controller/                          /api/v1 接口
│  │  ├─ domain/                              用户/认证/审计实体与枚举
│  │  ├─ dto/                                 请求/响应记录
│  │  ├─ mapper/                              MyBatis-Plus Mapper
│  │  ├─ security/                            密码、HMAC、登录限流、活跃用户过滤器
│  │  └─ service/                             业务规则与事务
│  ├─ src/main/resources/
│  │  ├─ application.yml                      全局配置
│  │  ├─ application-local.yml                H2 本地 profile
│  │  ├─ application-mysql.yml                MySQL profile
│  │  ├─ application-test.yml                 测试 profile
│  │  └─ db/migration/V1__init_users_and_campus.sql
│  └─ src/test/java/com/campusmarket/         6 个后端测试
├─ frontend/                                  Vue 3 前端
│  ├─ src/api/http.js                         Axios、CSRF、统一错误
│  ├─ src/stores/auth.js                      登录态 Pinia store
│  ├─ src/router/index.js                     路由与权限守卫
│  ├─ src/views/                              7 个页面视图
│  └─ vite.config.js                          开发代理与构建输出
├─ docs/
│  ├─ screenshots/                            阶段一界面截图
│  ├─ stage-1.md                              阶段一设计与验收说明
│  └─ compliance.md                           演示边界与真实上线风险说明
├─ .env.example                               环境变量模板（无密钥）
├─ .gitignore
└─ README.md
```

更细的目录和字段说明见 [docs/stage-1.md](docs/stage-1.md)。

## 11. 文档与版本说明

- [阶段一交付说明](docs/stage-1.md)：功能范围、设计决策、API 字段、数据库表、测试与验收记录
- [合规与演示边界](docs/compliance.md)：为什么当前只能做模拟充提、真实上线会涉及什么
- [演示截图目录](docs/screenshots/)

本文档中的**确定事实**：本机 Windows 环境、JDK 21.0.11、Spring Boot 4.2.1、Spring Security 7.2.1、MyBatis-Plus 3.5.19、Vue 3.5.48 等版本下的运行和测试结果；6 个后端测试全部通过；阶段一的接口和页面已验证。  
**需要自行验证或会变化的信息**：依赖的新版本与兼容性、Flyway 对较新 H2 的兼容性（本机是 2.5.252，出现 WARN）、MySQL profile（未实测）、Railway/Render 的免费额度和休眠/数据库有效期、国内 ICP 备案与支付/预付卡/资金存管等法规要求。真实上线前请以官方文档、平台控制台和主管部门/律师意见为准。
