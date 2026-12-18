# 阶段二交付说明：商品、图片上传与审核

> 日期：2026-12-19<br>
> 状态：已完成（本仓库当前版本）<br>
> 对应路线图：阶段 2 / 8<br>
> 关联文档：[README](../README.md) · [阶段一](stage-1.md) · [合规与演示边界](compliance.md)

## 1. 本阶段目标

阶段二在“可信账号与隐私边界”（阶段一）之上补上商品主线，并确保商品不是“发出来就上架”：

1. **分类与商品发布**：预置分类；发布商品时选择分类、填写标题/描述/积分价/成色/地点，并上传 1–5 张图片。
2. **图片上传边界**：只允许 JPG/PNG，以文件头魔数识别类型，限制单张大小、边长/像素数、每商品数量和每用户上传频率；文件使用 UUID 文件名保存，数据库记录元数据。
3. **搜索与详情**：按关键词、分类、积分区间筛选，支持排序与分页；公开结果只包含审核通过（ON_SALE）且卖家为 ACTIVE 的商品。
4. **审核状态机**：新发布与编辑后的商品回到 PENDING；只有管理员能从 PENDING 通过或驳回；驳回需要原因；卖家可以下架、重新提交和软删除；管理员不能审核自己发布的商品。
5. **我的商品与后台审核**：卖家查看自己全部未删除商品并执行状态允许的操作；管理员分页筛选并审核商品，审核操作写入 `admin_audit_logs`。
6. **隐私**：公开商品详情只包含卖家公开信息，不返回邮箱、学号或联系方式；公开接口也不显示交易按钮。

本阶段刻意不实现订单、积分支付、评价、举报和通知。商品详情页因此不会展示交易按钮，避免把后续阶段的交易能力误解为已开放。

## 2. 验收结果

| 验收点 | 结果 | 证据 |
| --- | --- | --- |
| 公开分类、空搜索、未登录 `/items/mine` 返回 401 | 通过 | `StageTwoIntegrationTest#publicCatalogAndAuthBoundariesAreEnforced` |
| 商品创建→审核→编辑→驳回/重提→下架/重提→软删除及审计日志 | 通过 | `StageTwoIntegrationTest#itemLifecycleCoversReviewEditRejectOffShelfAndSoftDelete` |
| 搜索关键词/分类/积分区间/排序/分页与非法参数 | 通过 | `StageTwoIntegrationTest#searchFiltersSortingAndPaginationWork` |
| 图片上传校验、未登录/无 CSRF、伪 PNG、超宽图、他人图片与重复图片 | 通过 | `StageTwoIntegrationTest#imageUploadValidationAndOwnershipRules` |
| 管理员不能审核自己的商品、封禁卖家后商品从公开接口隐藏 | 通过 | `StageTwoIntegrationTest#adminCannotReviewOwnItemAndBannedSellerItemsAreHidden` |
| 后端测试总数 | 11 个全部通过 | `Tests run: 11, Failures: 0, Errors: 0, Skipped: 0` |
| 前端构建 | 通过 | `npm.cmd run build`：1674 modules，`assets/index-BIC2vIag.css` 392.14 kB，`assets/index-CphA51sp.js` 1,171.21 kB（gzip 378.47 kB）；有 >500 kB chunk 警告 |
| 本地浏览器验收 | 通过 | 临时 Playwright 脚本：53 项断言全部通过、pageErrors=0、意外 console error=0；5 条预期 401 来自首次探测 `/auth/me` |
| MySQL profile 实际连接 | 未验证 | 开发机没有 Docker/MySQL；留到阶段 7 前验证 |

本地验证环境：Windows；JDK 21.0.11（本机默认 `java` 为 25.0.2，构建/测试通过 `JAVA_HOME` 指向 JDK 21）；Node.js 24.21.0；Chrome（Playwright 驱动，无额外浏览器二进制）；Spring Boot 4.2.1；Spring Security 7.2.1；H2 2.5.252；Flyway 2.3.232。`local` profile 启动后 Flyway 在 H2 上应用 V1 + V2；测试中使用 `test` profile 的 H2 内存库和 `./target/test-uploads` 上传目录。

常用验证命令：

```powershell
# 在 backend 目录下执行
.\mvnw.cmd test

# 在 frontend 目录下执行
npm.cmd run build
```

> 注意：`mvnw.cmd` 必须在 `backend` 目录执行；在仓库根目录直接执行会因找不到 `pom.xml` 而失败。Windows PowerShell 下应使用 `npm.cmd`，避免 `npm.ps1` 执行策略问题。

### 2.1 阶段二浏览器验收流程

临时脚本用真实 Chrome 登录演示账号，使用全新的 local H2 数据执行：

1. alice 登录，创建 3 件带图商品：机械键盘（320 积分，2 张图）、高等数学（45 积分，1 张图）、小台灯（25 积分，1 张图）；三件初始均为 PENDING。
2. admin 登录，看到 3 件待审核；通过键盘和小台灯；驳回高等数学并验证空驳回原因会被拦截；验证 admin 的标题搜索/重置。
3. 匿名访问商品广场：仅看到 2 件在售商品；验证关键词、分类、价格排序、积分区间筛选、分页与卡片信息；打开详情验证主图/缩略图切换、价格、标签、卖家公开资料以及不出现邮箱/学号/owner 操作/交易按钮。
4. alice 在“我的商品”查看 在售/审核驳回/待审核；编辑被驳回的高等数学并补充内容后保存，重新进入 PENDING；下架键盘、再重新提交审核。
5. admin 再次通过键盘；alice 删除小台灯；admin 在“已删除”筛选下仍能看到它。
6. 匿名最终列表只剩键盘；匿名访问 `/items/new` 被重定向到 `/login?redirect=/items/new`。

脚本期望 local 数据处于初始干净状态，并假定 admin 第一次恰好看到 3 件待审核商品。脚本、测试图和验收日志是本地临时验收资产，未提交到仓库；若要复跑，需要自行编写或恢复 Playwright 脚本并重置 `backend/data`。

### 2.2 截图

阶段二截图位于 [docs/screenshots/](../docs/screenshots/)：

| 截图 | 内容 |
| --- | --- |
| `stage2-home.png` | 阶段二首页与进度 2/5 |
| `stage2-items.png` | 商品广场：筛选、搜索结果与卡片 |
| `stage2-item-detail.png` | 商品详情：图片切换、公开信息与隐私提示 |
| `stage2-item-form.png` | 发布商品表单与图片上传 |
| `stage2-item-edit.png` | 编辑被驳回商品：原因提示与重新提交 |
| `stage2-my-items.png` | 我的商品：三种状态与可执行操作 |
| `stage2-admin-review.png` | 商品审核：待审核行的通过/驳回操作 |
| `stage2-admin-items.png` | 商品审核：审核后状态与驳回原因 |

商品配图为测试脚本使用 Pillow 生成的合成演示插画；截图中的演示账号与数据都来自本地 `local` profile。

## 3. 已实现范围

### 3.1 后端接口

接口前缀 `/api/v1`。统一响应为 `{ code, message, data }`，分页为 `{ items, page, size, total }`；错误时 HTTP 状态码与响应 `code` 一致。

| 方法 | 路径 | 访问控制 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/v1/categories` | 公开 | 返回启用分类，按 `sort_order,id` 排序 |
| GET | `/api/v1/items` | 公开 | 搜索；`keyword/categoryId/minPoints/maxPoints/sort/page/size`；默认 `page=1,size=12` |
| GET | `/api/v1/items/mine` | 已登录 | 我的商品分页；默认 `page=1,size=12`；排除 DELETED |
| GET | `/api/v1/items/{id}` | 公开 / 可选登录 | 公开只返回 ON_SALE；owner 可看自己的非删除商品；管理员可看包括 DELETED 在内的商品 |
| POST | `/api/v1/files/images` | 已登录 + CSRF | multipart 单文件上传，part 名 `file`；201 返回 `FileAssetView` |
| POST | `/api/v1/items` | 已登录 + CSRF | 新建商品（JSON，`imageIds` 1–5 张本人上传图片）；201 返回 `ItemDetail`；状态 PENDING |
| PUT | `/api/v1/items/{id}` | 卖家本人 + CSRF | 编辑商品；保存后回到 PENDING 并清除旧审核信息 |
| POST | `/api/v1/items/{id}/off-shelf` | 卖家本人 + CSRF | ON_SALE → OFF_SHELF |
| POST | `/api/v1/items/{id}/submit` | 卖家本人 + CSRF | OFF_SHELF / REJECTED → PENDING |
| DELETE | `/api/v1/items/{id}` | 卖家本人 + CSRF | 软删除；DELETED；响应 `data=null` |
| GET | `/api/v1/admin/items` | ADMIN | 分页查询；`status/keyword/page/size`；默认 `page=1,size=20`；不传 status 时排除 DELETED；关键词只匹配标题 |
| POST | `/api/v1/admin/items/{id}/review` | ADMIN + CSRF | 审核 PENDING 商品；请求 `{ decision, reason }`；decision 为 `APPROVE` 或 `REJECT` |

权限与路由要点：Spring Security 先匹配 `GET /api/v1/items/mine` 需要认证，再匹配公开的 `GET /api/v1/items`、`GET /api/v1/items/*` 和 `GET /api/v1/categories`；`/api/v1/admin/**` 要求 ROLE_ADMIN。静态图片通过 `/uploads/**` 访问。`/items`、`/items/new`、`/items/{id}`、`/items/{id}/edit`、`/my-items`、`/admin/items` 均转发到前端 `index.html`。

### 3.2 请求/响应字段

```text
SaveItemRequest       { title, description, categoryId, pricePoints, condition,
                        campusLocation, imageIds }
ReviewItemRequest     { decision, reason }
ItemImageView         { fileId, url }
SellerView            { id, nickname, campusStatus, school, creditScore }
ItemSummary           { id, title, pricePoints, condition, status, categoryId,
                        categoryName, coverUrl, sellerId, sellerNickname,
                        sellerCampusStatus, sellerCreditScore, rejectReason,
                        createdAt, updatedAt }
ItemDetail            { id, title, description, pricePoints, condition, status,
                        categoryId, categoryName, campusLocation, seller, images,
                        rejectReason, createdAt, updatedAt }
FileAssetView         { id, url, originalName, contentType, sizeBytes }
CategoryView          { id, name }
```

校验要点：

- `title` 必填、最多 80 字；`description` 必填、最多 2000 字；`categoryId` 必填且分类必须存在并启用；`pricePoints` 为 1–1,000,000 的整数；`condition` 必填；`campusLocation` 选填、最多 80 字。
- `imageIds` 至少 1 张、最多 5 张，元素不能为空；图片必须存在、属于当前卖家且不能重复。
- `ReviewItemRequest.reason` 最多 300 字；`REJECT` 时必填。`decision` 只能是 `APPROVE` 或 `REJECT`。
- `UserPrincipal` 的 `id()` 用于卖家/管理员归属判断；管理员能力同时由 Security 规则与 `@PreAuthorize` 约束。

### 3.3 枚举

- `ItemStatus`：`PENDING`（待审核）、`ON_SALE`（在售）、`OFF_SHELF`（已下架）、`REJECTED`（审核驳回）、`DELETED`（已删除）
- `ItemCondition`：`BRAND_NEW`（全新）、`LIKE_NEW`（几乎全新）、`GOOD`（成色良好）、`FAIR`（有使用痕迹）
- `ReviewDecision`：`APPROVE`、`REJECT`

## 4. 数据库与状态机

### 4.1 V2 迁移

V1 保持不变，新增 [V2__init_items_and_media.sql](../backend/src/main/resources/db/migration/V2__init_items_and_media.sql)：

| 表 | 结构要点 |
| --- | --- |
| `categories` | `id, name(唯一), sort_order, enabled`；种子 7 条（数码电子、图书教材、生活用品、服饰鞋包、运动户外、学习文具、其他） |
| `file_assets` | `id, uploader_id, storage_key(唯一), original_name, content_type, size_bytes, created_at`；按 uploader + created_at 建索引 |
| `items` | `id, seller_id, category_id, title, description, price_points, condition_level, campus_location, status, reject_reason, review_admin_id, reviewed_at, created_at, updated_at`；`CHECK (price_points > 0)`；索引 `(status, category_id, created_at)` 与 `(seller_id, updated_at)` |
| `item_images` | `id, item_id, file_asset_id, sort_order, created_at`；唯一约束 `(item_id, file_asset_id)`；索引 `(item_id, sort_order)` |

所有外键都指向 `users` 或 `categories`，没有加删除级联，因为本阶段使用软删除。图片二进制保存在本地磁盘，`file_assets.storage_key` 是唯一存储键。当前图片类元数据只有 `original_name`、`content_type` 和 `size_bytes`，尚未实现图片处理流水线。

### 4.2 商品状态机

| 操作 | 允许的状态/角色 | 结果 |
| --- | --- | --- |
| 创建商品 | 已登录用户 | PENDING；写入创建/更新时间；插入关联图片 |
| 编辑商品 | 卖家本人；商品非 DELETED | 回到 PENDING；清除 `reject_reason`、`review_admin_id`、`reviewed_at`；替换图片关联 |
| 下架 | 卖家本人；仅 ON_SALE | OFF_SHELF |
| 重新提交审核 | 卖家本人；仅 OFF_SHELF 或 REJECTED | PENDING；清除旧审核信息 |
| 删除 | 卖家本人；商品非 DELETED | DELETED（软删除） |
| 管理员通过 | admin；仅 PENDING；不能是自己的商品 | ON_SALE；清空驳回原因；写审核管理员与时间；写审计日志 `ITEM_REVIEW` |
| 管理员驳回 | admin；仅 PENDING；不能是自己的商品；原因必填且 ≤300 字 | REJECTED；保存原因；写审计日志 `ITEM_REVIEW` |

要点：

- 所有改变状态的操作都先通过 `ItemMapper.selectByIdForUpdate` 锁定商品行，防止并发编辑/审核/上下架互相覆盖。
- 审核动作最终返回更新后的 `ItemDetail`。非法状态返回 409；非卖家操作返回 403；商品不存在或不可见返回 404。
- 审核通过/驳回写入 `admin_audit_logs`：`action_type=ITEM_REVIEW`、`target_type=ITEM`、`target_id=商品ID`、`detail=APPROVE` 或 `REJECT: 原因`。
- 公开搜索只匹配 `ON_SALE` 且通过子查询限制卖家 `status='ACTIVE'`；公开详情对非卖家、非管理员也应用同样条件。卖家被封禁后，其商品自动从公开接口消失；管理员仍可在后台看到。

## 5. 后端设计

### 5.1 图片上传与存储

- `FileAssetService.upload(Long uploaderId, MultipartFile file)`：检查文件非空 → 每用户每小时上传限流（Caffeine）→ 大小检查 → 读取 bytes → 按文件头魔数识别 JPG/PNG → 用 `ImageIO` 读取宽高并检查 4096px / 1600 万像素上限 → 清洗原文件名（去路径、≤120）→ 以 `images/<UUID>.<ext>` 写入 uploadDir → 插入 `file_assets` → 数据库失败时删除磁盘文件 → 返回 `/uploads/<storageKey>` URL。
- 该服务没有类级 `@Transactional`：文件写入与数据库插入无法被同一个 JDBC 事务回滚，但代码通过捕获数据库异常删除已写文件来降低孤儿文件风险；上传但未用于商品的资源目前不会自动清理。
- `StorageProperties`：`uploadDir` 默认 `./data/uploads`，`maxImageBytes=5,242,880`，`maxImageDimension=4096`，`maxImagePixels=16,000,000`，`maxImagesPerItem=5`，`maxUploadsPerHour=30`。可通过 `APP_UPLOAD_DIR` 覆盖目录。
- `WebConfig`：启动时创建 uploadDir，把 `/uploads/**` 映射到 uploadDir 的绝对路径，响应缓存 7 天。
- `UploadRateLimitService`：按 userId 使用 Caffeine 计数，超限返回 429 “图片上传过于频繁，请稍后再试”；限流为进程内状态。
- Spring 的 multipart 上限配置为单文件 5MB、单请求 6MB，作为 Servlet 层的保护；服务层还会再次检查。

### 5.2 商品搜索与可见性

- `ItemService.search`：公开搜索；`sort` 只支持 `latest`、`price_asc`、`price_desc`（非法值 400）；分页大小限制 1–100；最低积分不能大于最高积分；分类参数必须 ≥1。
- 关键词对标题和描述做 `LIKE`；分类与积分区间过滤；只查 `ON_SALE` 与 ACTIVE 卖家。
- `listMine`：只返回当前卖家的非删除商品，按最近更新倒序。
- `adminList`：可按状态筛选；不传状态时排除 DELETED；关键词只匹配标题；按创建时间倒序。
- `getDetail`：不存在、DELETED（对非管理员）、非 owner 且不在售、卖家非 ACTIVE 都返回 404；管理员可看到所有状态。
- 商品列表的 `coverUrl` 取排序最前的图片；详情按排序返回全部图片。图片 URL 由 storageKey 生成，不包含原始文件名。

### 5.3 安全与异常处理

- `SecurityConfig` 新增：`GET /api/v1/items/mine` 认证；公开 GET `/api/v1/categories`、`/api/v1/items`、`/api/v1/items/*`、`/uploads/**`；管理员接口 `/api/v1/admin/items/**` 仍要求 ROLE_ADMIN。
- `GlobalExceptionHandler` 新增：参数类型错误 400（“请求参数格式不正确”）、不支持的媒体类型 415、上传超限 413、缺少 multipart 部分 400、Multipart 解析异常 400。
- 图片上传请求必须携带 CSRF token；管理员审核、卖家写操作同样受 CSRF 保护。
- 公开商品详情不包含邮箱、学号和联系方式；管理员接口的返回字段也不包含联系方式。

## 6. 前端设计

### 6.1 路由

新增 6 条路由（保留阶段一路由与守卫）：

| 路径 | 路由名 | 访问要求 |
| --- | --- | --- |
| `/items` | `item-list` | 公开 |
| `/items/new` | `item-new` | 需要登录 |
| `/items/:id` | `item-detail` | 公开 |
| `/items/:id/edit` | `item-edit` | 需要登录 |
| `/my-items` | `my-items` | 需要登录 |
| `/admin/items` | `admin-items` | 需要登录 + ADMIN |

`/items/new` 位于 `/items/:id` 之前，避免被动态路由抢先匹配。未登录访问受保护路由会跳转 `/login?redirect=原路径`；非管理员访问 `/admin/items` 跳回首页。全局 `afterEach` 设置页面标题。

### 6.2 页面与组件

- `frontend/src/components/ItemCard.vue`：商品卡片；封面/占位、分类、成色标签、标题、卖家昵称与首字母、积分价、认证标签、信用分；点击封面或标题进入 `item-detail`。
- `ItemListView.vue`：商品广场；关键词、分类、最低/最高积分、排序（最新发布 / 积分从低到高 / 积分从高到低）、分页（12/24/48）；结果统计、空态和错误态；登录后显示发布/我的商品入口。
- `ItemDetailView.vue`：主图与缩略图切换、状态/成色/分类标签、积分价、地点与时间、描述、卖家公开信息和隐私提示；owner 根据状态看到编辑/下架/重新提交/删除；驳回商品显示原因；不显示交易按钮。
- `ItemEditView.vue`：发布与编辑共用；表单校验与后端一致；图片 1–5 张、JPG/PNG、≤5MB；上传前先取 CSRF，使用 multipart `FormData`（字段 `file`）；支持设为封面和移除；编辑时回填图片并显示上次驳回原因；保存后跳转详情。
- `MyItemsView.vue`：我的商品；按状态展示编辑、下架、重新提交、删除操作；删除/下架/重提有确认框；删除后当前页为空会自动回退；空态引导发布。
- `AdminItemsView.vue`：管理员商品审核；按状态/标题搜索、分页（10/20/50）；PENDING 且非本人显示通过/驳回；驳回使用对话框校验 1–300 字原因；管理员自己的商品显示“当前账号发布”；通过需确认。
- 导航和跨页入口：`App.vue` 增加商品广场、发布商品、我的商品；`AdminUsersView` 与 `AdminItemsView`、`ProfileView` 之间增加商品审核/用户管理入口；首页更新为阶段二（进度 2/5、功能卡、验证路径）。
- `frontend/src/utils/labels.js`：新增商品状态和成色标签映射；`frontend/vite.config.js` 增加 `/uploads` 开发代理。

### 6.3 样式

阶段二样式单独放在 `frontend/src/styles/stage2.css`，由 `main.js` 在 `main.css` 之后引入，复用已有 CSS 变量与通用类（`card`、`page-intro`、`note-box`、`form-grid`、`table-card` 等）。

- 商品卡片 3 列，1000px 以下 2 列，640px 以下 1 列。
- 商品广场筛选区桌面 6 列，1100px 三列、760px 两列、520px 一列。
- 商品详情桌面两列（媒体 + 摘要），900px 以下单列。
- 发布/编辑表单桌面两列（表单 + 提示侧栏），1000px 以下单列。
- 我的商品卡片桌面两列，520px 以下单列；后台审核表格在窄屏下保留下拉筛选并调整操作区。
- 主导航在 1100px 以下压缩内边距和字号，避免 7 个导航项在 1024px 左右溢出。

## 7. 测试

### 7.1 后端集成测试

`StageTwoIntegrationTest`（`@SpringBootTest` + `@AutoConfigureMockMvc` + `@ActiveProfiles("test")`）使用真实 Cookie/CSRF/Session、MockMvc、multipart 和动态生成的 PNG：

1. `publicCatalogAndAuthBoundariesAreEnforced`：公开分类、空搜索、未登录 `/items/mine` 返回 401。
2. `itemLifecycleCoversReviewEditRejectOffShelfAndSoftDelete`：创建/上传 → PENDING → 审核通过 → 编辑回 PENDING → 越权操作 → 管理员驳回（原因必填）→ 重提 → 下架 → 重提 → 再次审核 → 软删除 → 审计日志 → 管理员可看 DELETED。
3. `searchFiltersSortingAndPaginationWork`：关键词、价格排序、分类、分页、非法排序与最小/最大积分校验。
4. `imageUploadValidationAndOwnershipRules`：未登录、无 CSRF、缺少文件、伪 PNG、4097px 超宽、他人图片、重复图片。
5. `adminCannotReviewOwnItemAndBannedSellerItemsAreHidden`：管理员自审被禁；封禁卖家后公开搜索和公开详情都看不到其商品，旧会话失效，管理员仍可查看。

命令结果：`Tests run: 11, Failures: 0, Errors: 0, Skipped: 0`（包含阶段一 6 个、阶段二 5 个）。H2 2.5.252 高于 Flyway 已验证的 2.3.232，测试日志有 WARN；Mockito 有 self-attaching 警告；控制台中文日志可能乱码，但不影响测试结果。

### 7.2 浏览器验收

本地使用临时 Playwright 脚本与系统 Chrome，在 `local` profile 上验证了阶段二主流程（见 2.1）：53 项断言、0 page errors、0 意外 console error，生成 6 张流程截图；另补拍了阶段二首页和待审核状态审核页。脚本与测试图不纳入仓库，因此“53 项断言”是本次本地验收的记录，而不是仓库中可一键重跑的测试套件；仓库内可重复运行的是 11 个后端测试。

## 8. 已知限制（阶段二范围）

- 图片是单机本地磁盘存储，通过公开 `/uploads/**` URL 访问；重启、多实例、临时文件系统可能导致文件丢失或不可共享；部署前需要持久卷或对象存储。
- 没有压缩、缩略图、CDN、病毒扫描、EXIF 清理或图像内容审核。
- 商品软删除不删除图片；未使用图片和替换出来的旧图片不会自动清理，可能留下孤儿文件。
- 搜索为 SQL `LIKE` 与简单筛选；没有全文索引或专门的相关度排序。
- 管理员只能审核 PENDING 商品，不能直接强制下架已上架商品；没有分类管理后台和审计日志查询页面。
- 上传限流、登录限流、Session 都在单进程内存中；`mysql` profile 尚未用真实 MySQL 验证。
- 图片接口未实现内容安全策略，不应把本阶段版本直接暴露到公网而不加额外防护。
- 当前还没有订单、积分账户、充值/提现、评价、举报或通知；商品详情不显示交易按钮。
- 浏览器自动化脚本未纳入仓库；前端 JS 主 chunk 有 >500 kB 构建警告。

## 9. 下一阶段

阶段 3 预计实现积分账户与复式记账流水、冻结/解冻/托管、模拟充值与后台审核、模拟提现与后台审核。设计继续遵守：不接真实支付、充值积分不可提现、提现仅限模拟销售所得并审核、禁止用户直接转账、所有积分变化可追溯。订单与托管购买的联动在阶段 4 实现，届时商品详情页才显示交易入口。

## 10. 确定事实与待核验信息

**确定事实（本机本次验证）**

- Windows 开发环境；JDK 21.0.11；Node.js 24.21.0；Spring Boot 4.2.1；Spring Security 7.2.1；MyBatis-Plus 3.5.19；Vue 3.5.48；Vite 8.4.4；H2 2.5.252。
- 后端 11 个测试通过；阶段二 5 个集成测试覆盖上传校验、商品状态机、搜索分页、权限/隐私和审核边界。
- local profile 上完成过一次干净数据的浏览器验收（53 项断言通过），截图在 `docs/screenshots/`。
- 图片验收数据（商品与上传文件）在验收后需要清理；测试脚本未提交到仓库。

**需要自行验证或会变化的信息**

- 依赖的新版本、Spring Boot 4 生态兼容性；Flyway 对较新 H2 的版本警告。
- `mysql` profile 与 MySQL 8.4 的实际运行；MySQL 与 H2 在 DDL/排序/并发上的差异。
- 部署平台（Railway/Render）的免费额度、休眠与持久卷限制、图片存储方案、域名/备案与国内访问条件。
- 后续积分、订单的合规边界（见 [docs/compliance.md](compliance.md)）；本阶段内容不是法律意见。
