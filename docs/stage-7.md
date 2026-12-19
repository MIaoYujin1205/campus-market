# 阶段七交付说明：零预算部署配置、本地验证与上线验收

> **演示声明：** 本项目只用于学习和求职展示，不接入真实支付通道，不处理真实资金。阶段七新增的只是部署配置与访问边界，不改变业务数据、模拟积分、模拟充提或订单托管的演示性质。**2026-12-20 更新：用户已把仓库推送到 GitHub 并在 Railway 上线，本文保留 2026-12-19 的本地验证记录，并新增第 10 节线上 HTTP 验收补记。** 平台政策、免费额度与账号中的实际配置仍请以 Railway 当时控制台和官方文档为准。

- 验证时间：2026-12-19（本地验证）；2026-12-20（GitHub Actions 与线上 HTTP 验收）
- 当前进度：7 / 8（阶段七交付时；后续阶段八见[阶段八交付说明](stage-8.md)）
- 上一阶段：[阶段六交付说明](stage-6.md)
- 总体说明：[README](../README.md)
- 对应文件：仓库根目录的 [`Dockerfile`](../Dockerfile)、[`docker-compose.yml`](../docker-compose.yml)、[`docker-entrypoint.sh`](../docker-entrypoint.sh)、[`.dockerignore`](../.dockerignore) 与 [`backend/src/main/resources/application-deploy.yml`](../backend/src/main/resources/application-deploy.yml)

## 1. 本阶段目标与范围

前六个阶段解决“功能可以跑通、测试可以回归”，但把项目放到 GitHub 上还差一个可解释的交付路径：别人如何用同一份镜像启动它、数据与图片放在哪里、HTTPS 下 Cookie 是否安全、免费平台的休眠与磁盘限制会不会让演示失效。

阶段七做了以下事情：

1. 增加独立的 `deploy` profile：H2 文件数据库与上传目录都可指向同一个持久卷，端口读取平台注入的 `PORT`，默认开启 Cookie `Secure` 和反向代理 forwarded headers，并开启优雅关闭与 Actuator 健康端点。
2. 增加多阶段 `Dockerfile`：前端 Vite 构建 → Maven 打包 Spring Boot → JRE 运行镜像；以 root 启动 entrypoint 修卷权限后用 `setpriv` 降权到 65534 用户运行应用。
3. 增加 `docker-compose.yml` 用于本机 HTTP 演示（一次性启动单容器与 `campus-data` 命名卷）。
4. 增加 `.dockerignore` 与 `.env.example` 的部署变量说明。
5. 在本机实际重建前端与 jar，并用 **deploy profile + 外部数据目录** 跑了两轮真实 HTTP 冒烟：第一轮建数据，第二轮在同一数据目录重启并验证持久化和 Secure Cookie 头部。

**截至 2026-12-19 的本地验证边界：** 本机没有 Docker、Podman、Buildah 或已安装发行版的 WSL，当时也没有 Railway/Render 账号或 git remote，因此本轮**没有在本机执行 `docker build` / `docker compose up`，也没有把项目部署到 Railway 或 Render**。2026-12-20 更新：用户已把仓库推送到 GitHub，并以 Railway 完成远端构建与部署；公开站点、HTTPS 与 Cookie 的实测范围见第 10 节，本机的 `docker compose` 仍未执行。阶段七没有改数据库迁移、API、前端业务页面或演示截图；阶段八才更新首页状态与截图。

## 2. 部署架构与文件

### 2.1 单容器、单实例、单持久卷

```mermaid
flowchart LR
  B["浏览器"] -->|"HTTPS"| P["Railway / Render 反向代理"]
  P -->|"PORT / 转发头"| C["单个容器<br/>Spring Boot + 构建后的 Vue 静态页"]
  C -->|"JDBC 文件库<br/>/data/campusmarket.*.db"| V[("持久卷 /data<br/>0.5 GB 免费额度内")]
  C -->|"图片文件 + /uploads/**"| V
  C -->|"/actuator/health"| H["健康检查"]
```

这是一个**模块化单体**，没有再拆数据库或 Redis 服务：一个 Spring Boot 进程同时提供 `/api/v1`、构建后的 Vue 页面、`/uploads/**` 与健康端点。H2 数据文件、上传图片都在同一个挂载到 `/data` 的卷里。免费平台额度小、实例会休眠，因此**只支持单实例演示**，不要横向扩展到多副本（H2 文件锁且内存会话/限流不能共享）。

### 2.2 新增或修改的文件

| 文件 | 作用 |
| --- | --- |
| `backend/src/main/resources/application-deploy.yml` | 部署 profile：`PORT`、H2 数据目录、上传目录、Secure Cookie、forwarded headers、优雅关闭、仅暴露 health |
| `Dockerfile` | 三阶段构建。前端 `npm ci && npm run build`；后端 Maven `package -DskipTests`；运行镜像复制 jar 与 entrypoint，装 `curl`/`util-linux`，用 `JAVA_OPTS=-XX:MaxRAMPercentage=70` 控制堆比例 |
| `docker-entrypoint.sh` | 创建数据/上传目录；root 时 `chown -R 65534:65534` 后以 `setpriv --reuid=65534 --regid=65534 --clear-groups` 运行 Java；非 root 时直接运行 |
| `docker-compose.yml` | 单服务本机 HTTP 演示：构建当前目录、映射 `8080:8080`、挂载 `campus-data:/data`、HTTP smoke 用 `APP_COOKIE_SECURE=false`、打开演示种子 |
| `.dockerignore` | 不把 `.env*`、`.git`、`docs`、构建产物、`node_modules`、本地数据、日志与临时验收文件送进构建上下文 |
| `.env.example` | 补 deploy profile、`APP_DATA_DIR`、`APP_UPLOAD_DIR` 与 `APP_COOKIE_SECURE` 注释；仍是模板，不是自动加载文件 |
| `docs/stage-7.md` | 本文 |

没有添加 `railway.json` / `render.yaml`：Railway 官方文档已把 config-as-code 标记为弃用并建议用 Infrastructure as Code/控制台配置，旧文件仅保留有限兼容期。这个项目选择让平台自动识别 Dockerfile，在控制台配变量、卷和健康检查路径即可；若平台后来自动检测失败，以平台当前界面为准。

### 2.3 `deploy` profile 的关键默认值

| 配置 / 环境变量 | deploy 默认值 | 说明 |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | 镜像和 compose 设为 `deploy` | 不能只靠 local profile 部署，否则数据库在容器内相对路径 |
| `PORT` | `${PORT:8080}` | Railway 会注入 `PORT`；本地可设为 18080 等。应用监听 `server.port: ${PORT:8080}` |
| `APP_DATA_DIR` | `/data` | H2 文件 `jdbc:h2:file:${APP_DATA_DIR:/data}/campusmarket;MODE=MySQL;...`；必须是持久卷内目录 |
| `APP_UPLOAD_DIR` | `/data/uploads` | 上传文件与 `/uploads/**` 的磁盘目录；必须和数据库一起持久化 |
| `APP_COOKIE_SECURE` | `true` | 同时控制 Session cookie（`server.servlet.session.cookie.secure`）与 CSRF cookie（`app.security.cookie-secure`）。只在本机 HTTP/compose 里设 `false` |
| `APP_DEMO_MODE` | `true` | true 时模拟充提、演示验证码直接返回页面等可用；**它仍然只是演示**，绝不接真实支付 |
| `APP_SEED_DEMO_DATA` | `false` | 开启后本次全新 H2 会创建固定演示账号 admin/alice/bob 及演示积分；公网演示如允许共享管理员口令，必须明确标注“只放合成数据”并随时准备重置卷 |
| `APP_STUDENT_ID_PEPPER`、`APP_VERIFICATION_CODE_PEPPER` | 未在 deploy 中给默认真实值 | 平台的 Secret/Variables 中设置独立随机长串；仓库的 `application.yml` 开发默认值不能用于公开部署 |
| `server.forward-headers-strategy` | `native` | 让 Spring 读取平台 HTTPS 反向代理的 `X-Forwarded-*`，正确识别外部 scheme/host |
| `server.shutdown` / `spring.lifecycle.timeout-per-shutdown-phase` | `graceful` / `20s` | 收到终止信号时尽量在 20 秒内完成处理中请求 |
| `management.endpoints.web.exposure.include` | `health` | 只暴露 `/actuator/health`，`show-details: never`；没有暴露 `/actuator/env` 等 |
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | 不用于 deploy | deploy 明确使用 H2 文件库；没有自动把 MySQL profile 带入部署 |

**演示种子的安全提醒。** `DemoDataInitializer` 只在 `APP_DEMO_MODE=true` 且 `APP_SEED_DEMO_DATA=true` 时创建 `admin@demo.edu.cn / Admin@123456`、`alice@demo.edu.cn / Alice@123456`、`bob@demo.edu.cn / Bob@123456`，密码写死在源码里且没有改密或删除演示账号的后台。若把 `APP_SEED_DEMO_DATA` 设为 `false`，全新公网数据库里没有管理员，而注册接口只能注册普通用户，无法进入后台——这对作品集公开演示不实用。所以推荐的做法是：**公开 demo 模式 + 演示账号 + 明确声明 + 只使用合成内容 + 可重置的临时卷**；不能把真实邮箱、手机号、学号、联系方式或业务数据放进这个演示环境。不要为“看起来更像生产”而忽略这一取舍。

## 3. 免费部署方案比较与预算

以下政策数据来自 2026-12-19 可访问的 Railway / Render 官方文档搜索与页面摘要。**免费额度、休眠时间、卷容量、试用条款和计费都以你创建或登录时的平台控制台为准**，不要把它当作永久承诺。

| 对比项 | Railway Free（推荐） | Render Free（仅临时预览备用） |
| --- | --- | --- |
| 月成本 | 标称 $0 计划，含每月 $5 资源用量；无需信用卡；新账户先有 30 天 Trial，更高额度与一次性赠送，之后转 Free，免费额度不结转 | 有免费 Web Service；按 workspace 每月 750 Free instance hours，规格约 0.1 CPU / 512MB；额度用完当月暂停 |
| 适合本项目的部署单元 | 一个 Docker 服务 + 一个 Volume（挂载 `/data`） | 一个免费 Web Service（用同一 Dockerfile），但**免费 Web 不能挂持久盘** |
| 数据持久化 | 可挂一个 0.5GB volume；H2 文件和 uploads 放入同一 `/data` | 本地文件系统在重新部署、重启或休眠回收后丢失；不能把 H2 和 uploads 当作可靠持久化 |
| 休眠 | 没有 outbound 流量的服务空闲 5–10 分钟后休眠，收到访问唤醒；休眠不计计算用量 | 15 分钟无入站请求休眠，下次请求约 1 分钟启动 |
| 资源上限 | Free：最多 1 个项目 3 个服务，每服务最多 1 vCPU / 0.5GB RAM，0.5GB volume，1 个 10GB bucket，默认 `*.up.railway.app` 域名 | 免费 Web 约 0.1 CPU / 512MB；有平台域名和 TLS，可绑定自定义域名，但免费 Web 没有持久盘 |
| 域名和费用 | 默认平台域名足够作品集展示；容器服务自定义域名需 Hobby $5/月，本方案不购买 | 免费 Web 可自定义域名，但本项目不购买域名也无需绑定 |
| 其他限制 | Free 不能选 region/cron；Trial 期创建的卷可能在试用额度结束 30 天后被删除，升级才保留；超过 $5 用量后服务暂停到下周期 | 免费 Postgres 30 天到期，14 天宽限期后删除；不能从 25/465/587 端口发出邮件；本地磁盘临时 |
| 国内访问 | 默认境外平台域名访问速度/可达性未实测且不保证；本方案不保证中国大陆稳定访问 | 同样未实测 |
| 本项目结论 | **主方案**：可保持 H2 + 上传目录在重启后仍在，0 元预算内足够做求职演示 | **仅备用预览**：能看页面，但重启/休眠丢数据，不适合作为可维持的演示链接 |

**预算**：推荐方案总价目标为 **¥0**（平台免费额度内，不买域名、不买付费磁盘、不买数据库附加服务）。本项目不推荐任何必须先付费的组件；如果 Railway 控制台要求升级 Hobby、绑卡或超出免费额度，应停止并按“本地单端口演示”或 Render 免费临时预览处理，而不是为了作品集付款。Render 若为持久化而升级磁盘/Postgres，将超出 0 元方案，不在本项目预算内。平台可能对账号或地区有额外要求，需自行验证。

**域名、备案和访问地区**：文档与配置只使用平台提供的 `*.up.railway.app` 之类默认域名，不购买自定义域名；默认域名的可达性、TLS 与验证要求以平台为准。中国大陆服务器/接入商、ICP/公安备案、增值电信许可等是否适用取决于最终部署位置和业务性质，本项目不提供法律判断；本阶段未在境内服务器部署，未做 ICP 备案，也不能保证国内访问速度。本项目仍是模拟积分演示，不因“免费部署”而变成真实资金业务。

## 4. Railway 主方案：操作步骤

以下步骤已于 2026-12-20 由用户在 GitHub 与 Railway 账号中实际执行成功并上线；这里保留完整步骤供复现。线上实际结果与未验证边界见第 10 节。

1. 在 GitHub 新建空仓库，把 `main` 分支推上去。确认远端历史中没有 `.env`、真实 pepper 或数据库密码；`.gitignore` 已忽略 `.env*` 与本地数据。
2. 登录 Railway，新建项目，选择从 GitHub 仓库部署（如当前界面要求授权仓库访问，按页面操作）；新账号先看 Trial 与 Free 计划说明，确认没有误选需要付费的 Hobby 等计划。
3. Railway 检测到根目录 `Dockerfile` 后会构建三阶段镜像。首次构建需要下载 Node/Maven 依赖；容器启动后 `SPRING_PROFILES_ACTIVE=deploy`、`APP_DATA_DIR=/data`、`APP_UPLOAD_DIR=/data/uploads` 由镜像默认值提供。
4. 在服务的 Variables 中设置：
   - `APP_STUDENT_ID_PEPPER`、`APP_VERIFICATION_CODE_PEPPER`：各自生成独立随机长串（32 字节十六进制等）。**不要用仓库里的开发默认值，也不要提交到 Git。**
   - 公开作品集演示：`APP_DEMO_MODE=true`、`APP_SEED_DEMO_DATA=true`、`APP_COOKIE_SECURE=true`。这表示允许访客使用演示管理员口令；只放合成数据。若只想要不公开的干净实例，可设 `APP_SEED_DEMO_DATA=false`，但此时要自己准备管理员账号的方法并不存在，当前无法从空库进入后台，因此不要期待可用后台。
   - 不需要手动设 `PORT`；Railway 会注入。`APP_DATA_DIR=/data`、`APP_UPLOAD_DIR=/data/uploads` 可显式设置（与镜像默认相同），`SPRING_PROFILES_ACTIVE=deploy`（镜像已设置）。不要同时套用本地 `.env.example` 的 `APP_UPLOAD_DIR=./data/uploads`。
5. 在服务里添加一个 Volume 并把它挂载到 **`/data`**。H2 数据和 uploads 都在这个卷中；不创建卷，重启/重新部署后数据会丢。免费计划可用容量只有 0.5GB，图片每张最多 5MB，演示时不要批量上传。
6. 在服务 Networking/Public Networking 生成一个平台域名。若控制台要求填写目标端口，以服务日志显示的实际监听端口为准；在平台未用不同 `PORT` 覆盖时应用默认监听 `8080`。Healthcheck Path 填 `/actuator/health`（没有 `railway.json`，需在控制台设置或确认平台生成）。
7. 打开生成域名，检查首页、登录、`/actuator/health`、商品分类、上传图片（`/uploads/...`）和订单页面是否正常。演示账号同 [`README`](../README.md) 的账号表；登录后所有积分、充值、提现、订单支付与托管仍是模拟。`/admin` 等后台页面只应使用合成演示数据。线上已对健康检查、首页/静态资源、SPA 路由、分类、管理员登录/退出与后台统计完成只读 HTTP 验收，详见第 10 节。
8. **持久化验证**：在 Railway 触发一次重新部署或重启（不删除卷），确认刚注册的用户、创建的商品及其图片仍存在。平台休眠唤醒和真实 HTTPS 的 Cookie 行为需你在浏览器开发者工具中再确认。2026-12-20 已验证公开站点的 HTTPS 跳转与 Secure Cookie；**重启后的线上卷持久化尚未复测**，仍建议按本步骤自行验证。
9. **重置演示数据**：停止服务后删除或重新创建该服务的 `/data` 卷，再确保 `APP_SEED_DEMO_DATA=true` 后启动；服务会重新迁移并创建演示种子。不要在多人访客使用时突然清数据，最好在 README 里说明这是会重置的演示实例。卷备份/下载的具体控制台入口和 CLI 命令未在本机验证，请以 Railway 当前文档为准；需要备份时优先在停写时通过控制台/CLI 下载 `/data` 下的两个文件树。

**排障提示（未实际遇到但可能发生）：** 部署后打不开先看 Deploy Logs 和 Build Logs；确认变量没有引用不存在的数据库、`PORT` 没有被误固定；健康检查要访问应用实际监听的端口。若健康检查 502/超时，检查日志里的 Java 错误、容器是否有足够内存和卷是否挂到了 `/data`。免费服务的日志可能与会话/上下文有关，需要以平台当前界面为准。

## 5. Render Free 备用方案与限制

只建议在 Railway 暂时不可用或需要对比部署日志时，用 Render 免费实例做**临时页面预览**：

1. 用 GitHub 账号授权 Render，New → Web Service，连接同一仓库；Runtime 选 Docker，Dockerfile 路径 `Dockerfile`，实例类型 Free。
2. 环境变量设置同上（`SPRING_PROFILES_ACTIVE=deploy` 等）；健康检查路径 `/actuator/health`；无需声明持久盘（免费 Web 也不能挂载持久盘）。
3. 页面可以演示商品、登录、模拟充值和订单流程，但**不要把它当作持久数据库**：重新部署、实例重启或休眠回收会重建容器文件系统，H2 数据与上传图片一起丢失，URL 中的商品/上传图片可能失效。每次重新打开约 1 分钟冷启动，首次体验差。
4. Render 的免费 Postgres 只有 30 天到期、1GB 等限制，且有 14 天宽限期后删除；把数据搬到 Postgres 也不能解决上传图片的临时磁盘问题，因此不建议为这个免费演示再改造数据源。SMTP 端口限制对本项目无影响（应用不发邮件）。
5. Render 免费 web 可绑定自定义域名，但本项目不购买域名，也不使用自定义域名；本仓库没有 `render.yaml`，全部在控制台配置。

## 6. HTTPS、Cookie、密钥与隐私

- `application-deploy.yml` 把 Session Cookie 和 CSRF Cookie 的 secure 都绑定 `${APP_COOKIE_SECURE:true}`，默认公网走 HTTPS 时生效；`server.forward-headers-strategy=native` 用于让 Spring 识别 Railway/Render 代理的协议和主机头。2026-12-20 已在 Railway 实际域名验证：`http://` 请求返回 `301` 跳转到 `https://`，健康检查返回 `UP`，响应含 HSTS、`X-Content-Type-Options: nosniff` 与 `X-Frame-Options: DENY`；`Content-Security-Policy` 与 `Referrer-Policy` 仍未设置。
- 本地 HTTP smoke（`APP_COOKIE_SECURE=false`）看到 `XSRF-TOKEN` 非 Secure、非 HttpOnly、SameSite=Lax；重启并设 `APP_COOKIE_SECURE=true` 时验证到 `XSRF-TOKEN` 带 Secure 且仍可读（前端要读它回填 CSRF header），JSESSIONID 若签发也带 Secure。2026-12-20 在线上确认 `XSRF-TOKEN` 为 Secure、非 HttpOnly、SameSite=Lax，管理员登录后签发的 `JSESSIONID` 为 Secure、HttpOnly、SameSite=Lax；管理员登录、`/auth/me` 与退出链路正常。该结论只覆盖本次域名与平台行为。
- 不要把 `.env` 或真实 pepper 推到 Git；仓库里的 sample 随机值只是占位。`APP_SEED_DEMO_DATA=true` 时演示管理员口令是公开的，因此这台演示实例**必须当作人人都能登录的公共沙箱**：只放合成内容，不放真实用户资料或联系方式。
- 部署 profile 只暴露 `/actuator/health`，`show-details=never`；不暴露 `/actuator/env`。但 Actuator、登录/限流、上传大小、会话仍沿用项目已有安全边界，本项目没有做过生产级渗透测试或真实个人信息保护评估。
- H2 数据库文件和上传图片都在 `/data`。应用以 UID 65534 运行；entrypoint 先修卷权限。若平台强制非 root 启动，需确认卷的写权限并阅读平台说明（Railway 文档提到 root 所有的卷与非 root 场景）。上传目录公开供 `/uploads/**` 访问是演示方案，不等于生产对象存储安全。
- 模拟充提只在 demo 模式开放（`app.demo-mode=false` 时提交/审核 503），但这不表示在本项目里设置任何开关就能真实上线；`deploy` profile 仍是一个**模拟产品演示**。

## 7. 本地验证：实际跑过的内容

### 7.1 构建

2026-12-19，在本机 Windows + JDK 21.0.11 + Node 24.21.0 上最终重新执行：

```powershell
cd frontend
npm.cmd run build

cd ..\backend
.\mvnw.cmd -q -DskipTests package
```

- 前端构建 exit 0：1690 modules，入口 `index-DPmobpIA.js` 1,092.36 kB（gzip 356.70 kB）、CSS `index-CKeeBarc.css` 426.30 kB（gzip 59.49 kB），22 个页面 chunk 0.93–21.26 kB；仍保留 Vite >500kB 警告。本轮没有改前端业务代码。
- 后端 jar：`backend/target/campus-market-0.0.1-SNAPSHOT.jar`，42,341,946 bytes（包含最后加入的 `server.port: ${PORT:8080}` 部署配置）。mvn package exit 0。
- **本机 Dockerfile 未构建，Railway 远端已构建成功**：本机无 Docker/Podman/Buildah，WSL 没有已安装发行版；上面的前端和后端构建只是本地 Maven/Node 构建，不等于本机 `docker build` 通过。Docker Hub 的 `node:24-bookworm-slim`、`maven:3.9-eclipse-temurin-21`、`eclipse-temurin:21-jre-noble` 标签在当日能查到。2026-12-20 用户用 Railway 从 GitHub 仓库远端构建并启动成功，说明这份 Dockerfile 在 Railway 的构建环境可用；本机 `docker compose` 及 entrypoint 的降权/权限细节仍未在本地验证。

### 7.2 deploy profile 本地 jar 冒烟（不是 Docker，也不是云端）

用最终 jar，在本机端口 18080、`SPRING_PROFILES_ACTIVE=deploy`、临时数据目录 `backend/target/deploy-smoke-data`（数据库文件）和其下 `uploads` 目录运行。**关键是用 `PORT=18080` 而不是 `SERVER_PORT`**，以验证 Railway 注入的 `PORT` 被监听。第一轮 `APP_COOKIE_SECURE=false`，第二轮同一数据目录重启并设 `APP_COOKIE_SECURE=true`。

| 检查 | 第一轮（创建/数据） | 第二轮（同数据重启/安全头） |
| --- | --- | --- |
| 结果 | `CREATE_OK checks=35` | `VERIFY_OK checks=19` |
| 主要事实 | `/actuator/health` 200 UP；首页 HTML 引用入口 JS；`/orders` 的 SPA 路由返回页面；7 个分类、0 个初始商品；匿名 CSRF 属性非 Secure/非 HttpOnly/SameSite Lax；注册并登录 `stage7-smoke@example.edu.cn`（临时账号）；上传图片到配置的上传目录并可经 `/uploads/**` 读取；普通用户访问 `/admin/stats` 403；种子管理员可登录，统计用户总数为 4 | 同一 H2 文件重启后原用户仍可登录，`/auth/me` 返回同一用户、上传图片仍可访问；admin 统计用户总数未变（4）；`XSRF-TOKEN` 带 Secure，JSESSIONID 若签发则 Secure；`/actuator/env` 未暴露（404/403）；仅健康检查端点可用 |

**边界：** 这些是临时 Node HTTP 冒烟脚本（未提交到仓库，验完已删除），不是仓库内的自动化测试。最终清理后仅保留 27 个后端自动化测试和 14 个前端单测的既有基线，本轮没有新增业务代码测试。URL `http://127.0.0.1:18080` 只用于本地 http，不要把这个地址或 insecure Cookie 配置当作公网地址。已核验最终清理：停掉 18080 的 Java、删除临时数据与脚本；没有运行中的服务。

### 7.3 本地用 Docker Compose（供有 Docker 的读者；本轮未实际执行）

```powershell
docker compose up --build
# 打开 http://localhost:8080
# 停止：docker compose down
# 同时清空演示卷（不可恢复）：docker compose down -v
```

compose 的 `APP_COOKIE_SECURE=false` 仅因为它暴露的是本机 HTTP；它同时设置 `APP_SEED_DEMO_DATA=true` 和 `APP_DEMO_MODE=true`，所以演示账号口令是公开的。不要把 compose 的环境变量原样复制到公网；公网用平台 HTTPS 时把 `APP_COOKIE_SECURE` 保持/设为 `true`，并换随机 pepper。

### 7.4 不用 Docker 时的手工 deploy profile 启动示意

以下可在本机 PowerShell 从仓库根目录调整路径后执行；仅在 `http://localhost:18080` 这类本地 HTTP 下把 `APP_COOKIE_SECURE=false`。

```powershell
$env:SPRING_PROFILES_ACTIVE = "deploy"
$env:PORT = "18080"
$env:APP_DATA_DIR = (Join-Path $PWD "backend\target\my-deploy-data")
$env:APP_UPLOAD_DIR = (Join-Path $env:APP_DATA_DIR "uploads")
$env:APP_DEMO_MODE = "true"
$env:APP_SEED_DEMO_DATA = "true"
$env:APP_COOKIE_SECURE = "false"

java -jar backend\target\campus-market-0.0.1-SNAPSHOT.jar
```

打开 <http://localhost:18080>；停止后删除 `backend/target/my-deploy-data` 才会恢复初始种子。用同一目录再次启动可观察 H2 与 uploads 持久化。这个示意是本轮冒烟使用方式的整理，并非又一个必须执行的部署步骤。

### 7.5 回归测试

阶段七加入的 deploy yml 只会在 `deploy` profile 激活，不影响 local/test。提交前已在最终工作区重新执行：`mvnw.cmd test` 的 27 个后端测试全部通过（0 failures / errors / skipped）；`npm.cmd test` 的 3 个测试文件、14 个前端测试全部通过；`npm.cmd run build` 成功（仍有 >500kB chunk 警告）；本地 Markdown 链接检查 `files=9 localLinks=124 missing=0 anchorsChecked=4 missingAnchors=0`；`git diff --check` 无错误。

## 8. 已知限制与上线前还要验证什么

- **本地 Docker build / compose 仍未验证，云端已上线**：2026-12-20 Railway 的远端构建和部署成功，公开站点通过第 10 节的 19 项 HTTP 检查；但本机没有 Docker，`docker compose up --build`、entrypoint 的 UID 65534 降权与卷权限仍只经过静态检查，不能把远端成功外推到本机 compose。
- **免费配额和休眠是外部可变信息**：Railway/Render 的额度、试用、卷删除规则与价格可能变；本文是 2026-12-19 的官方文档摘要而非合同。Railway Free 0.5GB 卷由 H2 与 uploads 共享，免费服务会休眠；超过 $5 月用量会停服。Render Free 不挂持久盘，不该用来长期保留演示数据。
- **低资源与线上边界没有全面实测**：镜像使用 `-XX:MaxRAMPercentage=70` 仅是控制 Java 堆比例，0.5GB RAM 下的 OOM 风险、具体免费额度与休眠行为未独立测量。2026-12-20 已在本次 Railway 域名验证 HTTPS 301/HSTS/Secure Cookie/admin 登录；线上重启/重部署后的卷持久化、完整交易流程、出站图片与国内访问仍没有在线上逐项验收。
- **休眠影响定时任务**：订单 15 分钟自动取消、交付 7 天自动确认依赖运行中的 `@Scheduled`；应用休眠时不运行，唤醒后任务按固定延迟调度。休眠期间的超时/确认时点可能延后，这是演示可接受限制，不是可靠定时任务系统。
- **单实例限制**：H2 文件锁、Session、登录限流和上传限流都在单进程内；不能把副本数提高到 2。重启后内存限流清零、登录会话保存在服务器 session（应用重启需要重新登录）。当前没有 Redis、外部数据库、对象存储或队列。
- **数据备份/清理**：没有自动备份、上传孤儿文件清理、卷配额告警或后台备份下载功能。演示卷随时可能被重置；不要把唯一数据只放在 Railway 临时卷里。免费平台域名与国内访问稳定性也不保证。
- **MySQL/其他平台**：MySQL 8.4 profile 仍未被真实 MySQL 验证；部署方案先选 H2 单卷是为压缩成本和复杂度，不是生产数据库方案。阶段七未改界面，截图沿用阶段五；阶段八更新首页状态后的截图见 [阶段八交付说明](stage-8.md)。顶部演示声明和界面始终表明这是模拟积分平台，不要把它当真实支付平台。

## 9. 参考来源（2026-12-19 查看，可能变化）

- Railway Free plan：<https://docs.railway.com/pricing/free-plan>
- Railway plans / pricing：<https://docs.railway.com/pricing/plans>
- Railway volumes：<https://docs.railway.com/volumes>
- Railway healthchecks：<https://docs.railway.com/deployments/healthchecks>
- Railway 应用未响应/PORT 排障：<https://docs.railway.com/networking/troubleshooting/application-failed-to-respond>
- Railway config-as-code（已标记弃用）：<https://docs.railway.com/config-as-code/reference>
- Render free：<https://render.com/docs/free>
- GitHub Actions 实际运行：<https://github.com/MIaoYujin1205/campus-market/actions/runs/50481124566>
- GitHub 公开仓库与线上演示：<https://github.com/MIaoYujin1205/campus-market>、<https://campus-market-production-755241d2.up.railway.app/>
- 本项目阶段七文件、Docker Hub 标签查询与本地构建/冒烟结果：以本仓库提交的源码、[README](../README.md) 和本文为准。政策、配额与平台条款请以你账号中的控制台和官方最新文本为准。

## 10. 上线验收补记（2026-12-20）

阶段七最初的“本地验证”并不等于线上验收。2026-12-20 用户完成 GitHub 推送与 Railway 部署后，补充了以下实际观测；本节是发布时的事实记录，不改变业务范围，也不代表真实资金业务已上线。

### 10.1 仓库、CI 与部署

- 仓库公开：<https://github.com/MIaoYujin1205/campus-market>，部署提交/远端 `main` 为 `e15fb7c`（`feat: deliver stage 7 deployment configuration`）。
- GitHub Actions [run 50481124566](https://github.com/MIaoYujin1205/campus-market/actions/runs/50481124566) 为 `completed / success`，`Backend · Java 21` 与 `Frontend · Node 24` 两个 job 均成功。
- GitHub Deployments 记录 deployment `8690950680` 的最新状态为 `success`；Railway 创建并从 GitHub 仓库远端构建、部署成功。
- 公开地址：<https://campus-market-production-755241d2.up.railway.app/>（Railway 默认 `*.up.railway.app` 域名，未购买自定义域名）。首次冷启动请求约 2 秒内返回，之后的请求较快；没有购买任何服务或域名。

### 10.2 线上 HTTP 验收结果（19 / 19）

用临时 Node 脚本（非仓库测试、验收后已删除）请求公开站点，得到 `LIVE_CHECK_SUMMARY 19/19 passed`；只做了只读查询与一次管理员登录/退出，没有写商品、订单、注册或充值数据。2026-12-20 的线上响应如下：

| 检查 | 实际结果 |
| --- | --- |
| HTTPS 跳转 | `http://` → `301`，`Location` 指向 `https://` 同一域名 |
| 健康检查 | `GET /actuator/health` → `200`，`{"groups":["liveness","readiness"],"status":"UP"}` |
| 安全响应头 | 有 `Strict-Transport-Security`、`X-Content-Type-Options: nosniff`、`X-Frame-Options: DENY`；`Content-Security-Policy` 与 `Referrer-Policy` 未设置 |
| 首页与静态资源 | `/` → `200`，HTML 含 `<div id="app">` 与 `/assets/index-DPmobpIA.js`；JS → `200`（1,092,365 bytes，`text/javascript`），`/favicon.svg` → `200` |
| SPA 路由 | `/orders`、`/admin` 通过 SPA fallback 返回 `200` 且有应用挂载点 |
| 分类与公开列表 | `/api/v1/categories` → `200`，7 个中文分类；`/api/v1/items?page=1&size=5` → `200`，`total=0` |
| 匿名授权 | 匿名 `/api/v1/auth/me` → `401`；匿名 `/api/v1/admin/stats` → `401` |
| CSRF Cookie | `GET /api/v1/auth/csrf` → `200`；`XSRF-TOKEN`：Secure=true、HttpOnly=false、SameSite=Lax |
| 管理员登录 | 用 README 公开的 `admin@demo.edu.cn / Admin@123456` + 正确 CSRF header → `200`；`/auth/me` 返回 role ADMIN；`JSESSIONID`：Secure=true、HttpOnly=true、SameSite=Lax |
| 管理统计与退出 | `/api/v1/admin/stats` → `200`，`users=3, items=0, orders=0`；`POST /auth/logout` → `200`，随后 `/auth/me` → `401` |

另用无头 Chrome 确认 Vue 首页真实渲染（DOM 已包含“把校园二手交易”“演示用途”“登录”“注册”“我的订单”“管理后台”等文本；截图仅用于当次检查，HTTP 阶段和截图临时文件均已清理）。**线上仍为初始空库**（3 个演示账号、0 商品、0 订单），本次没有在线上运行完整下单/评价/上传/充提流程，也没有注册或写入任何测试账户；这些流程由本地自动化测试和历史浏览器验收覆盖。公开部署开启 `APP_SEED_DEMO_DATA=true` 后固定演示账号口令公开，只能放合成演示数据。

### 10.3 仍未在线上验证的边界

- 没有在 Railway 重启/重新部署实例来验证卷内 H2 与 uploads 的持久化（仅验证了当前运行实例可用；本地 `deploy` profile 重启持久化已在 2026-12-19 的 19 项中通过）。
- 没有实测 0.5GB RAM / 0.5GB 卷的余量、OOM、长期休眠后的定时任务、Railway Trial/Free 的计费计划与用量；平台政策可能变化，以控制台为准。
- 没有验证 MySQL、本机 Docker build / docker compose，也没有验证境内访问速度或完成 ICP 等手续；CSP、Referrer-Policy 尚未配置，可作为后续加固项。
- 上线后如再推送新提交，Railway 会从 GitHub 自动重新部署；修改首页状态后的实际线上复核见[阶段八交付说明](stage-8.md)。
