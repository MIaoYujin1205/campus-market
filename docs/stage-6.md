# 阶段六交付说明：前端测试、路由懒加载、CI 与工程化收口

> **演示声明：** 阶段六只改前端工程化、测试与 CI 配置，不改变任何业务数据模型或演示边界。项目仍只用于学习和求职展示：积分、订单、评价、信用分、举报与通知均为本地演示数据，不接入真实支付、征信、投诉或通知服务。

- 验证时间：2026-12-19
- 当前进度：6 / 8（阶段六）
- 上一阶段：[阶段五交付说明](stage-5.md)
- 总体说明：[README](../README.md)
- CI 配置：[.github/workflows/ci.yml](../.github/workflows/ci.yml)

## 1. 本阶段目标与范围

阶段一至阶段五已经证明了后端业务闭环和页面功能，但作为 GitHub 作品集，还需要能证明“代码改动有自动回归、能一键构建、协作者能看到 CI 结果”。阶段六做四件事：

1. **前端有自动化测试**：引入 Vitest，在没有浏览器的 Node 环境验证纯函数、路由访问规则和 Pinia 通知 store。
2. **首屏按路由拆分**：22 个视图改为动态 `import()`，把权限判断从路由守卫抽成可测的纯函数 `resolveNavigation`。
3. **持续集成**：新增 GitHub Actions workflow，分别运行后端 Maven 测试和前端安装、单测、生产构建。
4. **文档与可复现性**：补齐本说明、验证命令、数字、局限与未在远端验证的事项。

**不做：** 不改数据库、接口、页面业务逻辑或样式；不引入 Docker、真实部署（阶段七）、端到端 CI、Vue 组件测试、Element Plus 按需导入或微服务化。

## 2. 变更概览

| 位置 | 变更 |
| --- | --- |
| `frontend/package.json` | scripts 增加 `test`（`vitest run`）与 `test:watch`；devDependencies 增加 `vitest ^5.1.2` |
| `frontend/package-lock.json` | 同步安装锁定的测试依赖 |
| `frontend/vite.config.js` | 增加 `test: { environment: 'node', include: ['src/**/*.test.js'] }` |
| `frontend/src/utils/access.js` | 新增 `resolveNavigation(to, auth)` 纯函数 |
| `frontend/src/utils/access.test.js` | 新增 6 个权限守卫测试 |
| `frontend/src/utils/labels.test.js` | 新增 4 个标签与时间格式测试 |
| `frontend/src/stores/notifications.test.js` | 新增 4 个通知未读数 store 测试 |
| `frontend/src/router/index.js` | 移除 22 个视图的静态 import，23 条路由改为 `() => import('@/views/...')`；守卫调用 `resolveNavigation`，bootstrap 仍保留 |
| `.github/workflows/ci.yml` | 新增 GitHub Actions CI：`backend` 与 `frontend` 两个 job |

未改后端的生产代码、迁移、接口或前端业务页面；首页的“阶段五已实现”等产品文案继续代表最近一次功能改版，阶段六没有重新做功能截图。

## 3. 前端测试：Vitest

### 3.1 运行方法

```powershell
cd frontend
npm.cmd ci
npm.cmd test
npm.cmd run build
```

- 本地 Node：`v24.21.0`，npm：`11.19.0`；`package.json` 的 `engines.node` 为 `>=22.12.0`。
- 测试环境设为 `node`（不需要 jsdom 或真实浏览器），只覆盖纯函数与 Pinia store。
- 本次运行：**3 个测试文件、14 个测试全部通过**，耗时约 0.4 秒。

### 3.2 测试内容

**`frontend/src/utils/labels.test.js`（4 个测试）**

- 订单与商品阶段四状态、类型标签（包括 `RESERVED`、`SOLD` 以及 `orderActionLabel` 映射）。
- 阶段五字典：举报对象类型/原因/状态/审核结果、通知类型、信用分原因标签。
- 未知枚举值回退：类型回退为原值或可读占位，不抛异常。
- `formatDateTime`：空值返回 `—`、非法字符串原样返回、合法 ISO 按 `zh-CN` 格式展示。

**`frontend/src/utils/access.test.js`（6 个测试）**

- 公开页面匿名与已登录用户都可访问。
- 未登录访问受保护页面→登录页并保留完整原地址（例如 `/orders?role=seller&id=3` 放在 query 中）。
- 普通用户可访问需要登录的页面；非管理员访问管理页被送回首页。
- 管理员可进管理页，匿名仍先跳登录；已登录访问 `guestOnly` 页面回首页。

**`frontend/src/stores/notifications.test.js`（4 个测试）**

- 初始未读数为 0；`setUnreadCount` 把数字/字符串归并为非负数，负数或非法值回到 0。
- `refreshUnreadCount` 调用 `GET /notifications/unread-count` 并使用返回的 `count`。
- 请求失败时把未读数归 0，不把异常抛给页面。
- `reset` 清空未读数（退出登录时使用）。

## 4. 路由懒加载与权限抽离

### 4.1 `resolveNavigation(to, auth)`

位置：[frontend/src/utils/access.js](../frontend/src/utils/access.js)

```js
export function resolveNavigation(to, auth) {
  const meta = to.meta ?? {}
  if (meta.requiresAuth && !auth.isLoggedIn) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (meta.requiresAdmin && !auth.isAdmin) {
    return { name: 'home' }
  }
  if (meta.guestOnly && auth.isLoggedIn) {
    return { name: 'home' }
  }
  return true
}
```

顺序保持原有守卫行为：登录要求优先→管理员要求→guestOnly；否则返回 `true`。`auth.bootstrap()` 仍在 `beforeEach` 中执行，超出本纯函数。这样不必在单元测试里挂载整个 Vue Router 或模拟 HTTP，就能验证所有访问分支。

### 4.2 动态 import

`frontend/src/router/index.js` 去掉了 `import XxxView from '@/views/XxxView.vue'`，每条路由改为：

```js
component: () => import('@/views/XxxView.vue')
```

共 23 条路由（`ItemEditView.vue` 在新增和编辑两条路由复用，另有 `NotFoundView` 兜底）。静态分析确认 0 个静态视图 import、23 个动态 component。

### 4.3 构建结果（回退实验之后）

| 产物 | 大小 | gzip |
| --- | --- | --- |
| 入口 JS `assets/index-DPmobpIA.js` | 1,092.36 kB | 356.70 kB |
| 样式 `assets/index-CKeeBarc.css` | 426.30 kB | 59.49 kB |
| 22 个页面视图 chunk | 约 0.93–21.26 kB / 个 | — |

- 构建：1690 modules，约 0.6 秒；仍有 Vite “chunk 大于 500 kB”警告。
- 入口 JS 从阶段五的约 1.29 MB 降到约 1.09 MB，生产构建首屏还会异步请求路由 chunk；但 Element Plus 仍整包引入，所以主 JS 仍大于 500 kB，不能把懒加载写成“构建体积问题已解决”。
- 构建输出在 `backend/src/main/resources/static/`（已被 gitignore）；需要单独运行前端时要重新 `npm run build`。

### 4.4 已回退的 vendor 自动分块实验

曾尝试在 Vite 8 的 `build.rolldownOptions.output.codeSplitting.groups` 中把 `node_modules` 自动拆成最大约 450 kB 的 vendor 分块。构建本身成功（1690 modules，无 >500 kB 警告，入口 JS 约 14 kB），但用生产构建做 smoke 时页面空白，浏览器报 `pr is not a function`，定位在生成的 `vendor-*.js`。随后完全移除了 `rolldownOptions` 并重新构建，恢复为只保留 Vitest `test` 配置。

**结论：** 自动 `maxSize` 分块在当前 Vite 8 / Rolldown 版本组合下存在运行时初始化问题，不纳入交付；不通过调高告警阈值隐藏警告。后续若要优化，应研究官方推荐的 manual chunks 或 Element Plus 按需导入，并配浏览器回归。

## 5. GitHub Actions CI

CI workflow：[`.github/workflows/ci.yml`](../.github/workflows/ci.yml)。

- 触发：push 到 `main`、pull_request 到 `main`、`workflow_dispatch`；`permissions: contents: read`；同一 workflow/ref 的并发运行会被取消。
- **backend**（ubuntu-latest，timeout 15 分钟，working-directory `backend`）：`actions/checkout@v4` → `actions/setup-java@v4`（Temurin JDK 21，Maven 缓存）→ `chmod +x mvnw && ./mvnw -B test` → 失败时用 `actions/upload-artifact@v4` 上传 `backend/target/surefire-reports/`（`if: failure()`，无文件则忽略）。
- **frontend**（ubuntu-latest，timeout 10 分钟，working-directory `frontend`）：checkout → `actions/setup-node@v4`（Node 24，npm 缓存）→ `npm ci` → `npm test` → `npm run build`。
- 安全与成本：只使用 GitHub 自动提供的 `GITHUB_TOKEN`，不登录外部服务、不读取真实支付密钥。免费额度、Actions 版本与 Ubuntu runner 镜像以 GitHub 当前政策为准。

**验证边界：** workflow 已用临时 `yaml` 解析器在本地验证语法（2 个 job；`backend` 4 个步骤、`frontend` 5 个步骤）。本仓库没有 git remote，所以**尚未在 GitHub runner 实际运行**，缓存/镜像/上传 artifact 的实际效果需要推送到 GitHub 后确认。

## 6. 生产构建 smoke（本地验证，不是迁移后的功能验收）

为了确认改为动态 import 后路由仍能按需加载，阶段六在全新 `local` H2 上启动 Spring Boot，并用临时 Playwright 脚本访问拆包后的单端口构建（脚本未纳入仓库，因为 E2E 依赖后端、数据和 Chrome，仍以手工验收为主）：

- 结果：`SMOKE_OK checks=25 expected401=4`，页面 error 0。
- 覆盖范围：首页 HTML 是否引用新入口、guest 首页/登录页表单/`/items`/公开主页 `/users/2`；管理员 `/admin`、`/admin/users`、`/admin/items`、`/admin/points`、`/admin/orders`、`/admin/reports`、`/notifications`、`/credit`、`/profile`、`/campus-verify`、`/reports/new?targetType=USER&targetId=2`；alice 的 `/orders`、`/items/new`、`/my-items`、`/points`。这些页面在跳转后均能加载对应视图 chunk。
- 4 条预期 401 来自匿名页面启动时探测 `/api/v1/auth/me` 的请求；按阶段四/五的做法单独归类，页面错误为 0。
- 该 smoke 只检查路由和页面可加载，不替代阶段二至阶段五的业务断言（53 / 62 / 140 / 91 项）。阶段六没有改业务代码，沿用上一阶段的本地业务验证；这些浏览器脚本没有提交。

## 7. 后端验证仍未回退

阶段六没有改后端生产代码。提交前重新运行：

```powershell
cd backend
.\mvnw.cmd -q test
```

结果 27 个测试通过（0 failed / 0 errors / 0 skipped）：CampusMarketApplicationTests 1、StageOneIntegrationTest 5、StageTwoIntegrationTest 5、StageThreeIntegrationTest 5、StageFourIntegrationTest 5、StageFiveIntegrationTest 6。与阶段五一致。

## 8. 已知不足与后续计划

- 前端使用 Element Plus 整包注册，主 JS 约 1.09 MB，仍有 Vite >500 kB 警告；本轮已回退不稳定的 vendor 自动分块实验。进一步优化需要按需组件导入并重新做浏览器验证，不能只凭构建变绿判断。
- CI 未托管在真实 GitHub 仓库，未获得远程 runner 的运行结果；本地只验证 YAML 可解析。推送后应检查 Actions 的第一条绿灯。
- 没有 Dockerfile 或真实部署（属于阶段七）；当前 local/test profile 使用 H2，MySQL 仍只是配置，未实测。
- 浏览器验收需要后端和测试数据，相关脚本未纳入 CI；当前 CI 覆盖后端集成测试、前端单元测试与生产构建，不是完整 E2E。
- 路由权限只测纯函数分支，未测 Vue 组件渲染；后续可以引入 Vitest + Vue Test Utils 或 Playwright 的固定 fixtures，但会增加维护成本。

## 9. 复现与边界

- 复现前端：`cd frontend && npm.cmd ci && npm.cmd test && npm.cmd run build`。
- 复现后端：`cd backend && .\mvnw.cmd -q test`（需要 JDK 21；本机默认 Java 25 时需将 `JAVA_HOME` 指向 JDK 21）。
- 完整本地启动、演示账号和分阶段手工路径见 [README](../README.md#6-快速启动)。
- 本次数据事实是本地 Windows + Node 24.21.0 + npm 11.19.0 + Vite 8.4.4 的结果；在其他 Node 主版本、npm 或 runner OS 上请重新验证。
- 阶段六没有新增环境变量、没有新增数据库表、没有改 API；相关阶段边界仍以 [compliance.md](compliance.md) 为准。

## 10. 验收清单

- [x] `npm test`：3 文件、14 测试通过
- [x] `npm run build`：1690 modules，入口 1.09 MB，22 个视图异步 chunk，仍保留 >500 kB 警告
- [x] 路由访问决策抽成带 6 个测试的 `resolveNavigation`
- [x] 22 个视图 / 23 条路由动态 import
- [x] CI workflow 包含后端测试与前端测试/构建，本地 YAML 解析通过
- [x] 拆包后本地 smoke：25 项通过、0 pageerror、4 条预期匿名 401 单独归类
- [x] 27 个后端测试回归通过
- [ ] 在真实 GitHub remote 上跑通 CI（当前仓库无 remote，属于后续推送后的验证）
