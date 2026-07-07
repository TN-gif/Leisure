# 同学 A 后端交接说明

本文档说明我这边已经完成的后端服务、数据库、初始化方式、联调方式，以及同学 B 对接时需要注意的接口边界。

当前后端目录是 `backend/`，项目是一个 Maven 多模块 Spring Boot 后端。A 侧服务已经可以通过 Gateway 和前端 API 层联调；B 侧的 marketplace / reputation / AI 在当前仓库里用 `test-tools/mock-b-services.js` 做了 mock，方便前后端和 A 侧服务先跑通。

## 1. 总体结论

当前 A 侧后端已经完成并联调通过的内容：

- 用户与认证服务：`bb-iam-service`
- 文件上传服务：`bb-file-service`
- 消息通知服务：`bb-message-service`
- 小法庭/纠纷裁决服务：`bb-court-service`
- 管理后台运营服务：`bb-admin-ops-service`
- API 网关：`bb-gateway`
- 公共模块：`bb-common`
- MySQL 初始化 SQL：`backend/db/init-mysql.sql`
- 集成测试脚本：`backend/test-tools/integration-test.js`
- B 侧 mock 服务：`backend/test-tools/mock-b-services.js`

最近一次 MySQL 联调结果：

- `mvn clean package -DskipTests` 通过
- 8080-8088 健康检查全部通过
- `node test-tools/integration-test.js` 结果为 `57/57 passed`
- 测试结果文件：`backend/test-tools/integration-result.json`

注意：默认 `application.yml` 仍然使用 H2 本地文件库，便于单服务开发；MySQL 联调时通过命令行参数覆盖 `spring.datasource.*`。

## 2. 模块和端口

| 模块 | 端口 | 作用 | 数据库 |
| --- | ---: | --- | --- |
| `bb-gateway` | 8080 | 前端统一入口，路由 `/api/**` 到各服务 | 无 |
| `bb-iam-service` | 8081 | 登录、注册、用户资料、实名认证、内部用户简表 | `bb_iam` |
| B 侧 marketplace mock | 8082 | 任务、申请、合同等 B 侧能力 mock | 当前为内存 mock |
| B 侧 reputation mock | 8083 | 评价、猎人主页、信誉等 B 侧能力 mock | 当前为内存 mock |
| `bb-message-service` | 8084 | 站内消息、未读数、内部发消息 | `bb_message` |
| `bb-file-service` | 8085 | 文件上传、上传文件静态访问 | `bb_file` |
| `bb-court-service` | 8086 | 小法庭案件、陈述、证据、投票、裁决、判例 | `bb_court` |
| B 侧 AI mock | 8087 | AI 任务拆解、赏金建议、风控、小法庭摘要 mock | 当前为内存 mock |
| `bb-admin-ops-service` | 8088 | 管理后台看板、运营配置、审计日志 | `bb_admin_ops` |

## 3. Gateway 路由

前端统一请求 `http://127.0.0.1:8080/api/...`，Gateway 会去掉 `/api` 后转发。

| 前端路径 | 转发目标 | 说明 |
| --- | --- | --- |
| `/api/auth/**` | `bb-iam-service:8081` | 登录、注册、当前用户 |
| `/api/users/**` | `bb-iam-service:8081` | 用户资料 |
| `/api/certifications/**` | `bb-iam-service:8081` | 实名认证 |
| `/api/admin/users/**` | `bb-iam-service:8081` | 管理用户 |
| `/api/admin/certifications/**` | `bb-iam-service:8081` | 管理实名认证 |
| `/api/files/**` | `bb-file-service:8085` | 文件上传 |
| `/uploads/**` | `bb-file-service:8085` | 静态文件访问，不带 `/api` |
| `/api/messages/**` | `bb-message-service:8084` | 站内消息 |
| `/api/court-cases/**` | `bb-court-service:8086` | 小法庭案件 |
| `/api/court-precedents/**` | `bb-court-service:8086` | 小法庭判例 |
| `/api/admin/court-cases/**` | `bb-court-service:8086` | 管理端小法庭 |
| `/api/admin/dashboard` | `bb-admin-ops-service:8088` | 管理看板 |
| `/api/admin/ops-config/**` | `bb-admin-ops-service:8088` | 运营配置 |
| `/api/admin/audit-logs/**` | `bb-admin-ops-service:8088` | 审计日志 |
| `/api/tasks/**` | B 侧 marketplace | 当前由 mock 8082 提供 |
| `/api/task-favorites/**` | B 侧 marketplace | 当前由 mock 8082 提供 |
| `/api/task-history/**` | B 侧 marketplace | 当前由 mock 8082 提供 |
| `/api/applications/**` | B 侧 marketplace | 当前由 mock 8082 提供 |
| `/api/contracts/**` | B 侧 marketplace | 当前由 mock 8082 提供 |
| `/api/admin/tasks/**` | B 侧 marketplace | 当前由 mock 8082 提供 |
| `/api/reviews/**` | B 侧 reputation | 当前由 mock 8083 提供 |
| `/api/hunters/**` | B 侧 reputation | 当前由 mock 8083 提供 |
| `/api/ai/**` | B 侧 AI | 当前由 mock 8087 提供 |

Gateway 会拦截外部直接访问 `/internal/**` 或 `/api/internal/**`。内部接口只能由服务间调用，并带 `X-Internal-Token`。

## 4. 默认账号

`bb-iam-service` 启动时会自动创建测试用户，密码统一是：

```text
123456
```

| 用户名 | 昵称 | 角色/用途 |
| --- | --- | --- |
| `admin` | Admin | 管理员，含 `ADMIN` 和 `SUPER_ADMIN` |
| `client01` | Client One | 发单方/原告测试用户 |
| `hunter01` | Hunter One | 接单方/被告测试用户 |
| `hunter02` | Hunter Two | 猎人/陪审相关测试用户 |
| `jury01` | Jury One | 陪审员投票测试用户 |
| `newbie` | Newbie | 未认证/低信誉测试用户 |

登录接口：

```http
POST /api/auth/login
Content-Type: application/json

{
  "username": "client01",
  "password": "123456"
}
```

返回的 `data.token` 给前端放到：

```http
Authorization: Bearer <token>
```

## 5. 数据库设计

### 5.1 数据库命名

开发库：

| 服务 | 数据库 |
| --- | --- |
| IAM | `bb_iam` |
| 文件 | `bb_file` |
| 消息 | `bb_message` |
| 小法庭 | `bb_court` |
| 管理运营 | `bb_admin_ops` |

集成测试库：

| 服务 | 数据库 |
| --- | --- |
| IAM | `bb_iam_it` |
| 文件 | `bb_file_it` |
| 消息 | `bb_message_it` |
| 小法庭 | `bb_court_it` |
| 管理运营 | `bb_admin_ops_it` |

`_it` 后缀表示 integration test。联调测试启动服务时使用 `spring.jpa.hibernate.ddl-auto=create`，所以 `_it` 库里的表会被重建，适合反复跑测试。不要把 `_it` 当正式开发数据保存。

### 5.2 初始化 SQL

初始化脚本：

```text
backend/db/init-mysql.sql
```

这个脚本只负责创建数据库，不创建表、不插入业务数据。表结构由 Spring Data JPA 根据实体类自动创建；种子数据由各服务自己的 `DataInitializer` 或服务逻辑创建。

执行方式，PowerShell 示例：

```powershell
cd backend
$env:MYSQL_PWD='<你的 MySQL root 密码>'
mysql -uroot --default-character-set=utf8mb4 -e "source db/init-mysql.sql"
Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
```

确认数据库：

```powershell
$env:MYSQL_PWD='<你的 MySQL root 密码>'
mysql -uroot --default-character-set=utf8mb4 -e "SHOW DATABASES LIKE 'bb\_%';"
Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
```

预期能看到：

```text
bb_admin_ops
bb_admin_ops_it
bb_court
bb_court_it
bb_file
bb_file_it
bb_iam
bb_iam_it
bb_message
bb_message_it
```

### 5.3 表结构总览

下面表结构来自 MySQL `_it` 库实际 JPA 建表结果。开发库去掉 `_it` 后表结构相同。

#### `bb_iam` / `bb_iam_it`

表：

- `iam_user`
- `iam_user_role`
- `iam_certification`

`iam_user`

| 字段 | 类型 | 允许空 | 键 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | `bigint` | 否 | PK, auto_increment | 用户 ID |
| `username` | `varchar(40)` | 否 | UNIQUE | 登录用户名 |
| `password_hash` | `varchar(100)` | 否 |  | BCrypt 密码 hash |
| `nickname` | `varchar(40)` | 是 |  | 昵称 |
| `email` | `varchar(120)` | 是 |  | 邮箱 |
| `phone` | `varchar(20)` | 是 |  | 手机号 |
| `school` | `varchar(80)` | 是 |  | 学校 |
| `avatar_url` | `varchar(500)` | 是 |  | 头像 URL 或 mascot key |
| `campus_verified` | `bit(1)` | 否 |  | 是否校园认证 |
| `reputation` | `int` | 否 |  | 信誉分 |
| `hunter_level` | `int` | 是 |  | 猎人等级 |
| `hunter_title` | `varchar(40)` | 是 |  | 猎人称号 |
| `status` | `enum('ACTIVE','BANNED')` | 否 |  | 用户状态 |
| `created_at` | `datetime(6)` | 否 |  | 创建时间 |
| `updated_at` | `datetime(6)` | 否 |  | 更新时间 |

`iam_user_role`

| 字段 | 类型 | 允许空 | 键 | 说明 |
| --- | --- | --- | --- | --- |
| `user_id` | `bigint` | 否 | PK | 用户 ID |
| `role` | `enum('ADMIN','SUPER_ADMIN','USER')` | 否 | PK | 用户角色 |

`iam_certification`

| 字段 | 类型 | 允许空 | 键 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | `bigint` | 否 | PK, auto_increment | 认证申请 ID |
| `user_id` | `bigint` | 否 | MUL | 用户 ID |
| `real_name` | `varchar(40)` | 否 |  | 真实姓名 |
| `student_no` | `varchar(40)` | 否 |  | 学号 |
| `school` | `varchar(80)` | 否 |  | 学校 |
| `material_url` | `varchar(500)` | 是 |  | 认证材料 URL |
| `status` | `enum('APPROVED','PENDING','REJECTED')` | 否 | MUL | 审核状态 |
| `reviewer_id` | `bigint` | 是 |  | 审核人 ID |
| `review_comment` | `varchar(500)` | 是 |  | 审核意见 |
| `reviewed_at` | `datetime(6)` | 是 |  | 审核时间 |
| `created_at` | `datetime(6)` | 否 |  | 创建时间 |
| `updated_at` | `datetime(6)` | 否 |  | 更新时间 |

#### `bb_file` / `bb_file_it`

表：

- `file_metadata`

`file_metadata`

| 字段 | 类型 | 允许空 | 键 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | `bigint` | 否 | PK, auto_increment | 文件 ID |
| `owner_id` | `bigint` | 是 | MUL | 上传用户 ID |
| `original_filename` | `varchar(255)` | 是 |  | 原始文件名 |
| `stored_filename` | `varchar(255)` | 否 |  | 存储文件名 |
| `content_type` | `varchar(120)` | 否 |  | MIME 类型 |
| `size` | `bigint` | 否 |  | 文件大小，字节 |
| `url` | `varchar(500)` | 否 | MUL | 对外访问 URL |
| `storage_path` | `varchar(1000)` | 否 |  | 本地存储路径 |
| `purpose` | `enum('AVATAR','CERTIFICATION','COURT_EVIDENCE','TASK_ATTACHMENT','TASK_COVER','TASK_EVIDENCE')` | 是 |  | 文件用途 |
| `created_at` | `datetime(6)` | 否 |  | 创建时间 |

#### `bb_message` / `bb_message_it`

表：

- `message`

`message`

| 字段 | 类型 | 允许空 | 键 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | `bigint` | 否 | PK, auto_increment | 消息 ID |
| `user_id` | `bigint` | 否 | MUL | 接收用户 ID |
| `type` | `enum('APPLICATION','CERTIFICATION','CONTRACT','COURT','EVIDENCE','REGISTER','REVIEW','SYSTEM','TASK','VIOLATION','VOTE')` | 否 |  | 消息类型 |
| `title` | `varchar(120)` | 否 |  | 标题 |
| `content` | `varchar(1000)` | 否 |  | 内容 |
| `is_read` | `bit(1)` | 否 |  | 是否已读 |
| `related_id` | `bigint` | 是 |  | 关联业务 ID |
| `created_at` | `datetime(6)` | 否 |  | 创建时间 |

#### `bb_court` / `bb_court_it`

表：

- `court_case`
- `court_statement`
- `court_evidence`
- `court_vote`
- `court_ruling`
- `court_precedent`

`court_case`

| 字段 | 类型 | 允许空 | 键 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | `bigint` | 否 | PK | 案件 ID。种子案件固定为 401 |
| `case_no` | `varchar(40)` | 否 | UNIQUE | 案件编号 |
| `task_id` | `bigint` | 否 |  | B 侧任务 ID |
| `task_title` | `varchar(200)` | 是 |  | 任务标题 |
| `contract_id` | `bigint` | 否 | MUL | B 侧合同 ID |
| `case_title` | `varchar(200)` | 否 |  | 案件标题 |
| `type` | `enum('EVIDENCE_DISPUTE','MALICIOUS_HUNTER','MALICIOUS_TASK','OTHER','PAYMENT_DISPUTE','PERFORMANCE_DISPUTE','QUALITY_DISPUTE','TIMEOUT_DISPUTE')` | 否 |  | 案件类型 |
| `status` | `enum('ADMIN_REVIEW','AI_SUMMARIZED','ARCHIVED','EVIDENCE_COLLECTING','FILED','REJECTED','RULED','VOTING')` | 否 | MUL | 案件状态 |
| `plaintiff_id` | `bigint` | 否 |  | 原告用户 ID |
| `plaintiff_name` | `varchar(80)` | 是 |  | 原告名称 |
| `defendant_id` | `bigint` | 否 |  | 被告用户 ID |
| `defendant_name` | `varchar(80)` | 是 |  | 被告名称 |
| `initial_statement` | `varchar(2000)` | 是 |  | 初始陈述 |
| `summary` | `varchar(2000)` | 是 |  | 案件摘要 |
| `ai_summary` | `varchar(2000)` | 是 |  | AI 摘要 |
| `ai_evidence_analysis` | `varchar(2000)` | 是 |  | AI 证据分析 |
| `ai_roast` | `varchar(2000)` | 是 |  | AI 吐槽/风格化文本 |
| `created_at` | `datetime(6)` | 否 | MUL | 创建时间 |
| `updated_at` | `datetime(6)` | 否 |  | 更新时间 |
| `ruled_at` | `datetime(6)` | 是 |  | 裁决时间 |

`court_statement`

| 字段 | 类型 | 允许空 | 键 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | `bigint` | 否 | PK, auto_increment | 陈述 ID |
| `case_id` | `bigint` | 否 | MUL | 案件 ID |
| `user_id` | `bigint` | 否 |  | 陈述用户 ID |
| `user_name` | `varchar(80)` | 是 |  | 用户名 |
| `user_avatar` | `varchar(500)` | 是 |  | 用户头像 |
| `role` | `enum('DEFENDANT','PLAINTIFF')` | 否 |  | 案件角色 |
| `content` | `varchar(2000)` | 否 |  | 陈述内容 |
| `created_at` | `datetime(6)` | 否 | MUL | 创建时间 |

`court_evidence`

| 字段 | 类型 | 允许空 | 键 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | `bigint` | 否 | PK, auto_increment | 证据 ID |
| `case_id` | `bigint` | 否 | MUL | 案件 ID |
| `submitter_id` | `bigint` | 否 | MUL | 提交人 ID |
| `submitter_name` | `varchar(80)` | 是 |  | 提交人名称 |
| `type` | `enum('FILE','IMAGE','LINK','TEXT')` | 否 |  | 证据类型 |
| `file_url` | `varchar(500)` | 是 |  | 文件 URL |
| `content` | `varchar(1000)` | 是 |  | 文字说明 |
| `created_at` | `datetime(6)` | 否 |  | 创建时间 |

`court_vote`

| 字段 | 类型 | 允许空 | 键 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | `bigint` | 否 | PK, auto_increment | 投票 ID |
| `case_id` | `bigint` | 否 | MUL | 案件 ID |
| `voter_id` | `bigint` | 否 | MUL | 投票人 ID |
| `voter_name` | `varchar(80)` | 是 |  | 投票人名称 |
| `vote_option` | `enum('INSUFFICIENT_EVIDENCE','SUGGEST_SETTLEMENT','SUPPORT_HUNTER','SUPPORT_PUBLISHER')` | 否 |  | 投票选项 |
| `weight` | `int` | 否 |  | 权重 |
| `reason` | `varchar(600)` | 是 |  | 理由 |
| `is_adopted` | `bit(1)` | 是 |  | 是否被采纳 |
| `created_at` | `datetime(6)` | 否 |  | 创建时间 |

说明：Java 字段仍然叫 `option`，数据库列名改为 `vote_option`，这是为了避开 MySQL 关键字 `OPTION`。

`court_ruling`

| 字段 | 类型 | 允许空 | 键 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | `bigint` | 否 | PK, auto_increment | 裁决 ID |
| `case_id` | `bigint` | 否 | UNIQUE | 案件 ID，一个案件一个裁决 |
| `admin_id` | `bigint` | 否 |  | 裁决管理员 ID |
| `admin_name` | `varchar(80)` | 是 |  | 裁决管理员名称 |
| `result` | `enum('PARTIAL_HUNTER','REJECTED','SETTLEMENT','SUPPORT_HUNTER','SUPPORT_PUBLISHER')` | 否 |  | 裁决结果 |
| `reason` | `varchar(2000)` | 否 |  | 裁决理由 |
| `bounty_release_rate` | `double` | 否 |  | 赏金释放比例 |
| `publisher_credit_delta` | `int` | 否 |  | 发单方信誉变化 |
| `hunter_credit_delta` | `int` | 否 |  | 接单方信誉变化 |
| `created_at` | `datetime(6)` | 否 | MUL | 创建时间 |

`court_precedent`

| 字段 | 类型 | 允许空 | 键 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | `bigint` | 否 | PK, auto_increment | 判例 ID |
| `case_id` | `bigint` | 否 | MUL | 来源案件 ID |
| `title` | `varchar(200)` | 否 |  | 判例标题 |
| `summary` | `varchar(2000)` | 否 |  | 判例摘要 |
| `ruling_result` | `enum('PARTIAL_HUNTER','REJECTED','SETTLEMENT','SUPPORT_HUNTER','SUPPORT_PUBLISHER')` | 否 |  | 裁决结果 |
| `tags` | `varchar(500)` | 是 |  | 标签，逗号分隔 |
| `created_at` | `datetime(6)` | 否 | MUL | 创建时间 |

#### `bb_admin_ops` / `bb_admin_ops_it`

表：

- `ops_config`
- `ops_audit_log`

`ops_config`

| 字段 | 类型 | 允许空 | 键 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | `bigint` | 否 | PK | 配置 ID，默认 1 |
| `task_review_mode` | `varchar(20)` | 否 |  | 任务审核模式 |
| `min_auto_pass_safety_score` | `int` | 否 |  | 自动通过最低安全分 |
| `max_auto_block_safety_score` | `int` | 否 |  | 自动拦截最高安全分 |
| `ai_safety_enabled` | `bit(1)` | 否 |  | 是否启用 AI 安全检查 |
| `ai_output_watermark` | `bit(1)` | 否 |  | AI 输出是否加水印 |
| `banned_keywords` | `varchar(1000)` | 是 |  | 禁止关键词，逗号分隔 |
| `file_max_size_mb` | `int` | 否 |  | 文件最大 MB |
| `allowed_file_types` | `varchar(1000)` | 是 |  | 允许文件类型，逗号分隔 |
| `jury_min_reputation` | `int` | 否 |  | 陪审员最低信誉 |
| `jury_min_completed_tasks` | `int` | 否 |  | 陪审员最低完成任务数 |
| `vote_quorum` | `int` | 否 |  | 小法庭投票法定人数 |
| `dispute_auto_escalation_hours` | `int` | 否 |  | 纠纷自动升级小时数 |
| `updated_at` | `datetime(6)` | 是 |  | 更新时间 |

`ops_audit_log`

| 字段 | 类型 | 允许空 | 键 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | `bigint` | 否 | PK, auto_increment | 审计日志 ID |
| `operator_id` | `bigint` | 否 | MUL | 操作人 ID |
| `operator_name` | `varchar(80)` | 是 |  | 操作人名称 |
| `action` | `varchar(80)` | 否 |  | 操作动作 |
| `target_type` | `varchar(80)` | 是 |  | 目标类型 |
| `target_id` | `bigint` | 是 |  | 目标 ID |
| `detail` | `varchar(1000)` | 是 |  | 详情 |
| `created_at` | `datetime(6)` | 否 | MUL | 创建时间 |

## 6. A 侧接口清单

下面列的是 A 侧真实服务提供的主要接口。前端应通过 Gateway 的 `/api` 前缀访问。

### 6.1 IAM 用户服务

服务端内部路径不带 `/api`，前端通过 Gateway 访问时加 `/api`。

| 方法 | Gateway 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/auth/login` | 登录 |
| `POST` | `/api/auth/register` | 注册 |
| `POST` | `/api/auth/logout` | 登出 |
| `GET` | `/api/auth/me` | 当前登录用户 |
| `GET` | `/api/users/{id}` | 用户公开信息 |
| `GET` | `/api/users/profile` | 当前用户资料 |
| `PUT` | `/api/users/profile` | 修改当前用户资料 |
| `POST` | `/api/certifications` | 提交实名认证 |
| `GET` | `/api/certifications/me` | 查看自己的认证 |
| `GET` | `/api/admin/users` | 管理端用户列表 |
| `PUT` | `/api/admin/users/{id}/ban` | 封禁用户 |
| `PUT` | `/api/admin/users/{id}/unban` | 解封用户 |
| `GET` | `/api/admin/certifications` | 管理端认证列表 |
| `PUT` | `/api/admin/certifications/{id}/review` | 审核认证 |

内部接口，供其他服务调用：

| 方法 | 服务内路径 | 说明 |
| --- | --- | --- |
| `GET` | `/internal/users/{id}/brief` | 用户简表 |
| `POST` | `/internal/users/briefs` | 批量用户简表 |
| `GET` | `/internal/users/{id}/access-state` | 用户访问状态 |
| `POST` | `/internal/users/{id}/reputation-adjustments` | 信誉调整 |
| `GET` | `/internal/users/stats` | 用户统计 |

### 6.2 文件服务

| 方法 | Gateway 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/files/upload` | multipart 文件上传，字段名 `file`，可选 `purpose` |
| `GET` | `/uploads/**` | 访问已上传文件 |

默认限制：

- 最大文件大小：8MB
- 允许 MIME：`image/png`、`image/jpeg`、`image/webp`、`application/pdf`

### 6.3 消息服务

| 方法 | Gateway 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/messages` | 当前用户消息分页 |
| `GET` | `/api/messages/unread-count` | 当前用户未读数 |
| `PUT` | `/api/messages/{id}/read` | 单条已读 |
| `PUT` | `/api/messages/read-all` | 全部已读 |

内部接口：

| 方法 | 服务内路径 | 说明 |
| --- | --- | --- |
| `POST` | `/internal/messages` | 创建站内消息 |

### 6.4 小法庭服务

| 方法 | Gateway 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/court-cases` | 创建案件，会调用 B 侧合同简表和标记纠纷 |
| `GET` | `/api/court-cases` | 案件分页列表 |
| `GET` | `/api/court-cases/{id}` | 案件详情，含陈述/证据/投票/裁决 |
| `POST` | `/api/court-cases/{id}/statements` | 添加陈述 |
| `POST` | `/api/court-cases/{id}/evidences` | 添加证据 |
| `POST` | `/api/court-cases/{id}/votes` | 陪审投票 |
| `GET` | `/api/court-cases/{id}/votes/stats` | 投票统计 |
| `GET` | `/api/court-precedents` | 公开判例分页 |
| `GET` | `/api/admin/court-cases` | 管理端案件分页 |
| `GET` | `/api/admin/court-cases/{id}` | 管理端案件详情 |
| `PUT` | `/api/admin/court-cases/{id}/rule` | 管理员裁决案件 |

小法庭固定种子案件：

- `id = 401`
- `caseNo = COURT-2026-0401`
- `contractId = 301`
- `taskId = 201`
- 原告：`client01`，用户 ID 2
- 被告：`hunter01`，用户 ID 3

投票规则里有一条重要限制：案件双方不能作为陪审员投票。测试里 `client01` 给案件 401 投票会返回 403，`jury01` 可以投票。

### 6.5 管理运营服务

| 方法 | Gateway 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/admin/dashboard` | 管理看板，聚合 IAM、B 侧 marketplace、B 侧 reputation、B 侧 AI、小法庭统计 |
| `GET` | `/api/admin/ops-config` | 获取运营配置 |
| `PUT` | `/api/admin/ops-config` | 更新运营配置 |
| `GET` | `/api/admin/audit-logs` | 审计日志分页 |

内部接口：

| 方法 | 服务内路径 | 说明 |
| --- | --- | --- |
| `POST` | `/internal/audit-logs` | 创建审计日志 |
| `GET` | `/internal/ops-config` | 获取运营配置 |

## 7. B 侧需要对接的接口边界

当前 `mock-b-services.js` 模拟了同学 B 将来要提供的服务。A 侧依赖这些路径和返回结构。

### 7.1 Marketplace / 任务合同服务，端口 8082

前端公开接口，Gateway 转发：

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/tasks` | 任务列表 |
| `GET` | `/tasks/{id}` | 任务详情 |
| `POST` | `/tasks` | 创建任务 |
| `PUT` | `/tasks/{id}` | 修改任务 |
| `PUT` | `/tasks/{id}/cancel` | 取消任务 |
| `GET` | `/tasks/my-published` | 我发布的任务 |
| `GET` | `/tasks/my-accepted` | 我接取的任务 |
| `GET` | `/tasks/{id}/applications` | 任务申请列表 |
| `POST` | `/tasks/{id}/applications` | 申请任务 |
| `GET` | `/applications/my` | 我的申请 |
| `PUT` | `/applications/{id}` | 修改申请 |
| `PUT` | `/applications/{id}/cancel` | 取消申请 |
| `PUT` | `/applications/{id}/accept` | 接受申请并创建合同 |
| `PUT` | `/applications/{id}/reject` | 拒绝申请 |
| `GET` | `/contracts/{id}` | 合同详情 |
| `GET` | `/contracts/my-published` | 我发布相关合同 |
| `GET` | `/contracts/my-accepted` | 我接取相关合同 |
| `GET` | `/contracts/{id}/evidences` | 合同证据 |
| `POST` | `/contracts/{id}/evidences` | 提交合同证据 |
| `PUT` | `/contracts/{id}/submit-completion` | 接单方提交完成 |
| `PUT` | `/contracts/{id}/confirm-completion` | 发单方确认完成 |
| `PUT` | `/contracts/{id}/cancel` | 取消合同 |
| `GET` | `/task-favorites` | 收藏列表 |
| `POST` | `/task-favorites/{id}` | 收藏任务 |
| `DELETE` | `/task-favorites/{id}` | 取消收藏 |
| `GET` | `/task-history` | 浏览历史 |
| `GET` | `/admin/tasks` | 管理端任务列表 |
| `PUT` | `/admin/tasks/{id}/review` | 管理端审核任务 |

A 侧小法庭依赖的内部接口：

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/internal/contracts/{id}/brief` | 合同简表，小法庭创建案件前会查 |
| `POST` | `/internal/contracts/{id}/mark-disputed` | 小法庭创建案件后标记合同纠纷 |
| `POST` | `/internal/contracts/{id}/rule-result` | 小法庭裁决后通知合同裁决结果 |
| `GET` | `/internal/contracts/{id}/review-permission?userId=...` | 评价权限 |
| `POST` | `/internal/contracts/{id}/review-flags` | 更新合同评价状态 |
| `GET` | `/internal/stats/marketplace` | 管理看板统计 |

### 7.2 Reputation / 信誉评价服务，端口 8083

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/reviews` | 创建评价 |
| `GET` | `/reviews/user/{id}` | 用户收到的评价 |
| `GET` | `/reviews/task/{id}` | 任务评价 |
| `GET` | `/reviews/contract/{id}` | 合同双方评价 |
| `GET` | `/hunters/{id}` | 猎人主页 |
| `GET` | `/hunters/me` | 当前猎人资料 |
| `GET` | `/hunters/leaderboard` | 猎人榜 |
| `GET` | `/hunters/{id}/badges` | 徽章 |
| `GET` | `/hunters/{id}/credit-logs` | 信誉流水 |
| `GET` | `/internal/stats/reputation` | 管理看板统计 |

### 7.3 AI 服务，端口 8087

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/ai/chat` | AI 聊天 |
| `POST` | `/ai/tasks/breakdown` | 任务拆解 |
| `POST` | `/ai/tasks/bounty-suggestion` | 赏金建议 |
| `POST` | `/ai/tasks/risk-assessment` | 风险评估 |
| `POST` | `/ai/tasks/cover-image` | 任务封面 |
| `POST` | `/ai/profile/bangboo-avatar` | 头像生成 |
| `POST` | `/ai/tasks/smart-search` | 智能搜索 |
| `POST` | `/ai/court/summary` | 小法庭摘要 |
| `POST` | `/ai/court/roast` | 小法庭吐槽/风格化输出 |
| `GET` | `/internal/stats/ai` | 管理看板统计 |

## 8. 本地启动和测试

### 8.1 前置条件

需要：

- JDK 17+
- Maven
- Node.js 18+
- MySQL 8+

推荐先清掉旧进程：

```powershell
foreach ($port in 8080..8088) {
  Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue |
    ForEach-Object { Stop-Process -Id $_.OwningProcess -Force -ErrorAction SilentlyContinue }
}
```

### 8.2 构建

```powershell
cd backend
mvn clean package -DskipTests
```

### 8.3 初始化 MySQL

```powershell
cd backend
$env:MYSQL_PWD='<你的 MySQL root 密码>'
mysql -uroot --default-character-set=utf8mb4 -e "source db/init-mysql.sql"
Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
```

### 8.4 启动 MySQL 联调环境

下面脚本使用 `_it` 测试库，并用 `ddl-auto=create` 重建表。适合联调和验收测试。

```powershell
cd backend

$mysqlPassword = '<你的 MySQL root 密码>'
$base = Get-Location
$mysqlCommon = 'useUnicode=true&characterEncoding=utf8&connectionCollation=utf8mb4_unicode_ci&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false'

$services = @(
  @{Name='iam-mysql-it'; Jar='bb-iam-service\target\bb-iam-service-0.1.0-SNAPSHOT.jar'; Db='bb_iam_it'},
  @{Name='file-mysql-it'; Jar='bb-file-service\target\bb-file-service-0.1.0-SNAPSHOT.jar'; Db='bb_file_it'; Extra=@('--bb.file.upload-dir=data/mysql-integration-uploads')},
  @{Name='message-mysql-it'; Jar='bb-message-service\target\bb-message-service-0.1.0-SNAPSHOT.jar'; Db='bb_message_it'},
  @{Name='adminops-mysql-it'; Jar='bb-admin-ops-service\target\bb-admin-ops-service-0.1.0-SNAPSHOT.jar'; Db='bb_admin_ops_it'},
  @{Name='court-mysql-it'; Jar='bb-court-service\target\bb-court-service-0.1.0-SNAPSHOT.jar'; Db='bb_court_it'}
)

foreach ($svc in $services) {
  $out = Join-Path $base ("bb-$($svc.Name).out.log")
  $err = Join-Path $base ("bb-$($svc.Name).err.log")
  $url = "jdbc:mysql://127.0.0.1:3306/$($svc.Db)?$mysqlCommon"
  $extra = @()
  if ($svc.ContainsKey('Extra')) { $extra = $svc.Extra }
  $argsList = @(
    '-jar', $svc.Jar,
    "--spring.datasource.url=$url",
    '--spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver',
    '--spring.datasource.username=root',
    "--spring.datasource.password=$mysqlPassword",
    '--spring.jpa.hibernate.ddl-auto=create',
    '--spring.jpa.database-platform=org.hibernate.dialect.MySQLDialect'
  ) + $extra
  Start-Process -FilePath java -ArgumentList $argsList -WorkingDirectory $base -RedirectStandardOutput $out -RedirectStandardError $err -WindowStyle Hidden
}

Start-Process -FilePath java -ArgumentList @('-jar','bb-gateway\target\bb-gateway-0.1.0-SNAPSHOT.jar') -WorkingDirectory $base -RedirectStandardOutput (Join-Path $base 'bb-gateway-mysql-it.out.log') -RedirectStandardError (Join-Path $base 'bb-gateway-mysql-it.err.log') -WindowStyle Hidden
Start-Process -FilePath node -ArgumentList @('test-tools\mock-b-services.js') -WorkingDirectory $base -RedirectStandardOutput (Join-Path $base 'bb-mock-b-mysql-it.out.log') -RedirectStandardError (Join-Path $base 'bb-mock-b-mysql-it.err.log') -WindowStyle Hidden
```

### 8.5 健康检查

```powershell
$ports = 8080..8088
foreach ($p in $ports) {
  try {
    $r = Invoke-WebRequest -UseBasicParsing -Uri "http://127.0.0.1:$p/actuator/health" -TimeoutSec 2
    "$p $($r.StatusCode)"
  } catch {
    "$p DOWN"
  }
}
```

全部正常时，8080-8088 都应该返回 200。

### 8.6 跑集成测试

```powershell
cd backend
node test-tools\integration-test.js
```

预期结果：

```text
SUMMARY 57/57 passed
```

脚本会覆盖这些链路：

- 登录和当前用户
- 用户资料
- 文件接口鉴权
- B 侧任务/申请/合同 mock
- B 侧评价/猎人 mock
- B 侧 AI mock
- 小法庭创建、陈述、证据、投票、裁决、判例
- 消息列表和未读数
- 管理后台 dashboard、运营配置、审计日志
- Gateway 内部接口拦截
- A 侧服务调用 B 侧内部接口的事件记录

测试结果会写入：

```text
backend/test-tools/integration-result.json
```

### 8.7 停止联调服务

```powershell
foreach ($port in 8080..8088) {
  Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue |
    ForEach-Object { Stop-Process -Id $_.OwningProcess -Force -ErrorAction SilentlyContinue }
}
```

## 9. 最近一次 MySQL 联调数据计数

最近一次测试跑完后，`_it` 库里关键数据如下：

| 表 | 条数 |
| --- | ---: |
| `bb_iam_it.iam_user` | 6 |
| `bb_iam_it.iam_certification` | 4 |
| `bb_iam_it.iam_user_role` | 8 |
| `bb_court_it.court_case` | 2 |
| `bb_court_it.court_statement` | 4 |
| `bb_court_it.court_evidence` | 3 |
| `bb_court_it.court_vote` | 2 |
| `bb_court_it.court_ruling` | 1 |
| `bb_court_it.court_precedent` | 2 |
| `bb_message_it.message` | 5 |
| `bb_admin_ops_it.ops_audit_log` | 4 |
| `bb_file_it.file_metadata` | 0 |

因为 `_it` 使用 `ddl-auto=create`，这些数字每次完整联调后可能变化；主要用于确认服务确实连到了 MySQL 并落库。

## 10. 开发注意事项

1. 不要提交 `target/`、`data/`、`.log`、压缩包等产物。根目录 `.gitignore` 已经忽略了 `target/`、`data/` 和 `*.log`。
2. 不要把本地 MySQL 密码写进仓库。启动时用命令行参数或环境变量传入。
3. 默认 `application.yml` 是 H2，本地单服务开发可以直接启动；MySQL 联调时用命令行覆盖数据源。
4. `_it` 数据库专门给集成测试使用，启动时可能重建表，不要放需要保留的数据。
5. B 侧真实服务替换 mock 时，优先保证路径、状态码、返回结构和 `mock-b-services.js` 一致，这样前端和 A 侧都不用大改。
6. 小法庭的 `court_vote.vote_option` 是特意避开 MySQL 关键字 `OPTION` 的列名，不要改回 `option`。
7. 服务间内部调用依赖 `X-Internal-Token`，前端不应该直接访问 `/internal/**`。

## 11. 快速排错

### 端口被占用

先清端口：

```powershell
foreach ($port in 8080..8088) {
  Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue |
    ForEach-Object { Stop-Process -Id $_.OwningProcess -Force -ErrorAction SilentlyContinue }
}
```

### MySQL 连接失败

检查：

- MySQL 服务是否启动
- root 密码是否正确
- `allowPublicKeyRetrieval=true&useSSL=false` 是否在 JDBC URL 里
- `db/init-mysql.sql` 是否执行过

### 某个服务启动失败

看对应日志，例如：

```text
backend/bb-court-mysql-it.out.log
backend/bb-court-mysql-it.err.log
```

### 集成测试失败

先确认健康检查 8080-8088 全部 200，再跑：

```powershell
node test-tools\integration-test.js
```

如果失败点在 `/tasks`、`/contracts`、`/reviews`、`/hunters`、`/ai`，通常是 B 侧 mock 没启动或未来 B 侧真实服务返回结构不一致。

如果失败点在 `/court-cases`、`/messages`、`/admin/dashboard`，优先看 A 侧服务日志和 MySQL 表结构。

