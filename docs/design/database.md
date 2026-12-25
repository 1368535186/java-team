# 数据库设计

已落地库表的字段含义和表关系见 [schema.md](./schema.md)。

第一版把数据分成三块，互不混用：

1. **应用库（PostgreSQL）**：账号、研发请求、协作产物、确认、工作区、测试、记忆、知识库、审计。
2. **Agent 运行态（AgentStateStore）**：各角色会话的对话上下文、压缩摘要、权限和任务列表。按 `(userId, sessionId)` 存取。
3. **示例仓库自己的库**：只服务示例应用的事项列表，不进入本系统应用库。

应用库使用 PostgreSQL。Docker Compose 一并拉起。主键统一用 UUID。时间字段统一用 `timestamptz`。

## 1. 设计原则

- 业务状态以应用库为准，页面刷新后能回到未完成确认节点。
- 未确认草稿可以落库，但不得写入正式记忆。
- 同一时间只允许一个未结束的研发请求。
- 删除采用软删除或状态终止，审计日志只追加不改写。
- 大文本产物进库；diff 全文可进库，超大日志可只存摘要和文件路径。

## 2. 状态机

研发请求 `development_request.status` 只保留系统级阶段。具体派哪些角色、先做什么，由负责人计划决定，不把“每次都必须全员按固定顺序出场”写进状态机。

| 状态 | 含义 |
| --- | --- |
| `SUBMITTED` | 已提交，尚未开始 |
| `PLANNING` | 负责人判断并制定计划 |
| `WAITING_ENGINEER_REPLY` | 负责人需要工程师补充信息 |
| `ANSWERING` | 负责人直接回答中 |
| `WAITING_CONFIRM` | 负责人发起了必要确认，等待工程师处理 |
| `EXECUTING` | 按计划执行已分派任务 |
| `REWORKING` | 失败后由负责人重新分派 |
| `COMPLETED` | 本次请求已完成 |
| `REJECTED` | 工程师终止本次请求 |
| `FAILED` | 系统失败且无法自动恢复 |
| `CANCELLED` | 工程师取消 |

约束：

- 同一时刻最多一条记录处于非终态。终态为 `COMPLETED` / `REJECTED` / `FAILED` / `CANCELLED`。
- 负责人计划必须落库，后续执行以最新有效计划为准。
- 负责人决定何时分派谁，以及何时向工程师发起确认。
- 存在未处理确认时，请求停在 `WAITING_CONFIRM`，不得继续执行后续任务。
- 若产生了代码变更，工作分支上应有成功提交。
- 若只是直接回答，完成后可以没有工作分支和变更说明。

## 3. 表结构

### 3.1 `engineer_account`

研发工程师账号。第一版内置一个演示账号。

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | uuid PK | |
| username | varchar(64) UK | 登录名 |
| password_hash | varchar(255) | |
| display_name | varchar(64) | |
| status | varchar(16) | `ACTIVE` / `DISABLED` |
| created_at | timestamptz | |
| updated_at | timestamptz | |

### 3.2 `auth_session`

登录会话。

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | uuid PK | |
| engineer_id | uuid FK | |
| token_hash | varchar(255) UK | 只存哈希 |
| expires_at | timestamptz | |
| created_at | timestamptz | |
| revoked_at | timestamptz | 可空 |

### 3.3 `repository_binding`

可协作的目标仓库。

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | uuid PK | |
| name | varchar(128) | |
| source_type | varchar(16) | `SAMPLE` / `LOCAL` |
| local_path | text | 本地仓库路径 |
| default_branch | varchar(128) | 通常为 `main` |
| remote_url | text | 可空 |
| created_at | timestamptz | |
| updated_at | timestamptz | |

第一版至少有一条 `SAMPLE` 记录，指向内置示例仓库。

### 3.4 `development_request`

一次研发请求。

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | uuid PK | |
| engineer_id | uuid FK | |
| repository_id | uuid FK | |
| title | varchar(200) | |
| raw_request | text | 工程师原文 |
| status | varchar(32) | 见状态机 |
| plan_mode | varchar(16) | `UNDECIDED` / `DIRECT_ANSWER` / `TASK_PLAN` |
| current_gate | varchar(32) | `NONE` / `CONFIRM` / `ENGINEER_REPLY` |
| work_branch | varchar(200) | 可空，开始改代码后写入 |
| worktree_path | text | 可空 |
| base_commit | varchar(64) | 起始提交 |
| head_commit | varchar(64) | 工作分支最新提交，可空 |
| failure_reason | text | 可空 |
| created_at | timestamptz | |
| updated_at | timestamptz | |
| finished_at | timestamptz | 可空 |

索引：

- `(engineer_id, created_at desc)`
- 部分唯一索引：同一时刻只能有一条非终态请求。可用表达式或应用层加锁实现；推荐数据库加排他约束表 `active_request_lock`。

### 3.5 `active_request_lock`

保证同时只处理一个研发请求。

| 列 | 类型 | 说明 |
| --- | --- | --- |
| lock_key | varchar(32) PK | 固定值 `GLOBAL` |
| request_id | uuid FK | 当前占用中的请求 |
| locked_at | timestamptz | |

请求进入终态后删除该行。

### 3.6 `lead_plan`

负责人计划。每次重规划新增一版，不覆盖旧计划。

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | uuid PK | |
| request_id | uuid FK | |
| version_no | int | |
| mode | varchar(16) | `DIRECT_ANSWER` / `TASK_PLAN` |
| summary | text | 计划说明 |
| needs_code_change | boolean | 是否改代码 |
| confirm_when_needed | boolean | 负责人是否计划在必要时发起确认 |
| status | varchar(16) | `DRAFT` / `ACTIVE` / `SUPERSEDED` |
| created_at | timestamptz | |

### 3.7 `planned_task`

负责人分派出的任务。一次请求可以只有部分角色的任务。

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | uuid PK | |
| request_id | uuid FK | |
| plan_id | uuid FK | |
| role | varchar(32) | `REQUIREMENT` / `PRODUCT` / `BACKEND` / `FRONTEND` / `TEST` |
| title | varchar(200) | |
| instruction | text | 分派说明 |
| depends_on_task_id | uuid | 可空，依赖的前置任务 |
| status | varchar(16) | `PENDING` / `RUNNING` / `SUCCEEDED` / `FAILED` / `SKIPPED` / `CANCELLED` |
| sort_no | int | |
| created_at | timestamptz | |
| updated_at | timestamptz | |

### 3.8 `collaboration_run`

一次角色执行。返工会新开一条，不覆盖旧记录。

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | uuid PK | |
| request_id | uuid FK | |
| task_id | uuid FK | 可空，负责人自己执行时为空 |
| role | varchar(32) | `LEAD` / `REQUIREMENT` / `PRODUCT` / `BACKEND` / `FRONTEND` / `TEST` |
| attempt_no | int | 从 1 递增 |
| status | varchar(16) | `PENDING` / `RUNNING` / `SUCCEEDED` / `FAILED` / `SKIPPED` |
| agent_user_id | varchar(64) | 对应 AgentScope `userId` |
| agent_session_id | varchar(128) | 对应 AgentScope `sessionId` |
| input_summary | text | |
| output_summary | text | |
| error_message | text | 可空 |
| started_at | timestamptz | 可空 |
| finished_at | timestamptz | 可空 |

唯一约束：`(request_id, role, attempt_no)`。

### 3.9 `artifact`

协作产物。同类产物可有多版本，确认后标记当前有效版本。

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | uuid PK | |
| request_id | uuid FK | |
| run_id | uuid FK | 可空 |
| artifact_type | varchar(32) | `LEAD_PLAN` / `DIRECT_ANSWER` / `REQUIREMENT_CLARIFICATION` / `PRODUCT_PLAN` / `BACKEND_CHANGE` / `FRONTEND_CHANGE` / `TEST_REPORT` / `CHANGE_SUMMARY` / `DIFF` |
| version_no | int | |
| status | varchar(16) | `DRAFT` / `CONFIRMED` / `SUPERSEDED` / `REJECTED` |
| title | varchar(200) | |
| content_md | text | Markdown 正文 |
| extra_json | jsonb | 结构化字段，如验收标准、风险列表 |
| created_at | timestamptz | |
| confirmed_at | timestamptz | 可空 |

索引：`(request_id, artifact_type, version_no desc)`。

### 3.10 `confirmation_gate`

负责人在必要时发起的人工确认。不是每次请求都会出现。

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | uuid PK | |
| request_id | uuid FK | |
| gate_type | varchar(32) | `PLAN` / `CHANGE` / `DECISION` / `ENGINEER_REPLY` |
| reason | text | 负责人为何此时需要确认 |
| artifact_id | uuid FK | 待确认产物，可空 |
| status | varchar(16) | `PENDING` / `CONFIRMED` / `REJECTED` / `EDITED_CONFIRMED` |
| engineer_id | uuid FK | 可空，处理后写入 |
| comment | text | 退回原因或备注 |
| edited_content_md | text | 直接改稿后的正文，可空 |
| created_at | timestamptz | |
| decided_at | timestamptz | 可空 |

同一请求同时只能有一条 `PENDING` 确认。

### 3.11 `workspace_snapshot`

工作区与 Git 执行记录。

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | uuid PK | |
| request_id | uuid FK | |
| worktree_path | text | |
| work_branch | varchar(200) | |
| base_commit | varchar(64) | |
| head_commit | varchar(64) | 可空 |
| commit_message | text | 可空 |
| pushed | boolean | 默认 false |
| pull_request_url | text | 可空 |
| created_at | timestamptz | |
| updated_at | timestamptz | |

### 3.12 `test_execution`

一次 Docker 内测试。

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | uuid PK | |
| request_id | uuid FK | |
| run_id | uuid FK | 对应测试角色执行 |
| command | text | |
| status | varchar(16) | `RUNNING` / `PASSED` / `FAILED` / `ERROR` |
| exit_code | int | 可空 |
| log_excerpt | text | |
| log_path | text | 完整日志路径，可空 |
| started_at | timestamptz | |
| finished_at | timestamptz | 可空 |

若本次计划包含改代码，只有最近一次 `PASSED` 才允许自动提交。

### 3.13 `memory_entry`

正式记忆。只收已确认内容。

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | uuid PK | |
| engineer_id | uuid FK | |
| request_id | uuid FK | 可空 |
| memory_type | varchar(32) | `PREFERENCE` / `CONFIRMED_PRACTICE` / `REQUEST_OUTCOME` |
| content | text | |
| source_artifact_id | uuid FK | 可空 |
| created_at | timestamptz | |

### 3.14 `knowledge_document` 与 `knowledge_chunk`

RAG 加分项。第一版检索示例仓库文档。

`knowledge_document`

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | uuid PK | |
| repository_id | uuid FK | |
| path | text | 如 `README.md` |
| title | varchar(200) | |
| content_hash | varchar(64) | |
| updated_at | timestamptz | |

`knowledge_chunk`

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | uuid PK | |
| document_id | uuid FK | |
| chunk_no | int | |
| content | text | |
| embedding | vector | 若启用向量检索；否则可先空着，走关键词检索 |
| metadata_json | jsonb | |

第一版若暂不上向量扩展，可先做关键词检索，表结构预留 `embedding`。

### 3.15 `tool_invocation`

MCP / 工具调用审计。

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | uuid PK | |
| request_id | uuid FK | |
| run_id | uuid FK | 可空 |
| tool_name | varchar(128) | |
| arguments_json | jsonb | 需脱敏 |
| result_status | varchar(16) | `SUCCEEDED` / `FAILED` / `DENIED` |
| result_excerpt | text | |
| started_at | timestamptz | |
| finished_at | timestamptz | 可空 |

### 3.16 `audit_log`

关键操作审计，只追加。

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | uuid PK | |
| engineer_id | uuid | 可空 |
| request_id | uuid | 可空 |
| action | varchar(64) | 如 `REQUEST_SUBMIT` / `PLAN_CONFIRM` / `GIT_COMMIT` |
| detail_json | jsonb | |
| created_at | timestamptz | |

## 4. 关系概览

```text
engineer_account 1---n auth_session
engineer_account 1---n development_request
repository_binding 1---n development_request
development_request 1---n lead_plan 1---n planned_task
development_request 1---n collaboration_run
development_request 1---n artifact
development_request 1---n confirmation_gate
development_request 0---1 workspace_snapshot
development_request 1---n test_execution
development_request 1---n tool_invocation
engineer_account 1---n memory_entry
repository_binding 1---n knowledge_document 1---n knowledge_chunk
```

## 5. Agent 运行态怎么挂

每个 `collaboration_run` 分配独立的 AgentScope 会话：

- `agent_user_id` = 研发工程师 id
- `agent_session_id` = `{requestId}:{role}:{attemptNo}`

这样刷新或重启后，可以按请求找回各角色会话，又不会和业务表抢职责。

## 6. 示例仓库的数据

示例仓库自带自己的事项表，例如 `item`：

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | bigint PK | |
| title | varchar(200) | |
| status | varchar(32) | |
| created_at | timestamp | |

这张表只存在于示例应用，不进入本系统 PostgreSQL。演示需求“给列表页加筛选条件”改的是示例仓库代码，不是本系统库表。

## 7. 第一版不做的库表

- 多租户、组织、角色权限矩阵
- 远程 Git 账号托管
- 主分支合并记录工作流
- 评测集与成本账单
