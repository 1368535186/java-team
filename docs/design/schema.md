# 应用库表字段与关系

本文说明当前已经落地的 PostgreSQL 应用库。迁移脚本在 `backend/src/main/resources/db/migration/`，库名 `myagent`。

第一版数据分成三块，互不混用：

1. **应用库（本文件）**：账号、研发请求、协作产物、确认、工作区、测试、记忆、知识库、审计。
2. **Agent 运行态（AgentStateStore）**：各角色会话的对话上下文、压缩摘要、权限和任务列表。按 `(userId, sessionId)` 存取。
3. **示例仓库自己的库**：只服务示例应用的事项列表，不进入本系统应用库。

主键统一用 UUID。时间字段统一用 `timestamptz`。

设计原则和状态机见 [database.md](./database.md)。

## 1. 怎么读这套表

中心表是 `development_request`（一次研发请求）。工程师和仓库挂在请求上，负责人计划、角色执行、产物、确认、工作区、测试和工具调用都从请求往下展开。

一次请求的主路径：

1. 工程师提交 `development_request`，同时写入 `active_request_lock`。
2. 负责人写入 `lead_plan`；若需要协作，再写入 `planned_task`。
3. 各角色执行落在 `collaboration_run`，产物落在 `artifact`。
4. 负责人认为必要时，才写入 `confirmation_gate`。
5. 只有改代码时，才会出现 `workspace_snapshot` 和 `test_execution`。
6. 请求进入终态后删除锁，并按需写入 `memory_entry`、`audit_log`。

## 2. 表之间的关系

```text
engineer_account 1---n auth_session
engineer_account 1---n development_request
repository_binding 1---n development_request
development_request 1---0..1 active_request_lock
development_request 1---n lead_plan 1---n planned_task
planned_task 0..1---n planned_task          （depends_on_task_id 自关联）
development_request 1---n collaboration_run
planned_task 1---n collaboration_run
development_request 1---n artifact
collaboration_run 1---n artifact
development_request 1---n confirmation_gate
artifact 1---n confirmation_gate
engineer_account 1---n confirmation_gate
development_request 1---0..1 workspace_snapshot
development_request 1---n test_execution
collaboration_run 1---n test_execution
engineer_account 1---n memory_entry
development_request 1---n memory_entry
artifact 1---n memory_entry
repository_binding 1---n knowledge_document 1---n knowledge_chunk
development_request 1---n tool_invocation
collaboration_run 1---n tool_invocation
engineer_account 逻辑 1---n audit_log       （无外键）
development_request 逻辑 1---n audit_log    （无外键）
```

```mermaid
erDiagram
  engineer_account ||--o{ auth_session : "登录会话"
  engineer_account ||--o{ development_request : "提交"
  repository_binding ||--o{ development_request : "目标仓库"
  development_request ||--o| active_request_lock : "全局占用"
  development_request ||--o{ lead_plan : "多版计划"
  lead_plan ||--o{ planned_task : "分派任务"
  planned_task ||--o{ planned_task : "前置依赖"
  development_request ||--o{ collaboration_run : "角色执行"
  planned_task ||--o{ collaboration_run : "任务执行"
  development_request ||--o{ artifact : "产物"
  collaboration_run ||--o{ artifact : "产出"
  development_request ||--o{ confirmation_gate : "必要确认"
  artifact ||--o{ confirmation_gate : "待确认产物"
  engineer_account ||--o{ confirmation_gate : "处理人"
  development_request ||--o| workspace_snapshot : "改代码才有"
  development_request ||--o{ test_execution : "Docker测试"
  collaboration_run ||--o{ test_execution : "测试执行"
  engineer_account ||--o{ memory_entry : "正式记忆"
  development_request ||--o{ memory_entry : "来源请求"
  artifact ||--o{ memory_entry : "来源产物"
  repository_binding ||--o{ knowledge_document : "仓库文档"
  knowledge_document ||--o{ knowledge_chunk : "检索片段"
  development_request ||--o{ tool_invocation : "工具调用"
  collaboration_run ||--o{ tool_invocation : "执行中调用"
```

| 从表 / 一方 | 关系 | 到表 / 多方 | 含义 |
| --- | --- | --- | --- |
| `engineer_account` | 1 : n | `auth_session` | 一个工程师可有多次登录会话 |
| `engineer_account` | 1 : n | `development_request` | 一个工程师可提交多次研发请求 |
| `repository_binding` | 1 : n | `development_request` | 一个仓库可承接多次研发请求 |
| `development_request` | 1 : 0..1 | `active_request_lock` | 进行中的请求占用全局锁 |
| `development_request` | 1 : n | `lead_plan` | 一次请求可有多版负责人计划 |
| `lead_plan` | 1 : n | `planned_task` | 一版计划可分派多条任务 |
| `planned_task` | 0..1 : n | `planned_task` | 任务可依赖另一条前置任务 |
| `development_request` | 1 : n | `collaboration_run` | 一次请求可有多次角色执行 |
| `planned_task` | 1 : n | `collaboration_run` | 一条任务可因返工产生多次执行 |
| `development_request` | 1 : n | `artifact` | 一次请求可产生多类、多版本产物 |
| `collaboration_run` | 1 : n | `artifact` | 一次执行可产出产物 |
| `development_request` | 1 : n | `confirmation_gate` | 一次请求可多次发起确认，但同时只能有一条 `PENDING` |
| `artifact` | 1 : n | `confirmation_gate` | 确认门可指向待确认产物 |
| `engineer_account` | 1 : n | `confirmation_gate` | 确认处理后记录处理人 |
| `development_request` | 1 : 0..1 | `workspace_snapshot` | 只有改代码时才有工作区记录 |
| `development_request` | 1 : n | `test_execution` | 一次请求可跑多次测试 |
| `collaboration_run` | 1 : n | `test_execution` | 测试角色执行可对应测试记录 |
| `engineer_account` | 1 : n | `memory_entry` | 正式记忆挂在工程师下 |
| `development_request` | 1 : n | `memory_entry` | 记忆可追溯到来源请求 |
| `artifact` | 1 : n | `memory_entry` | 记忆可追溯到来源产物 |
| `repository_binding` | 1 : n | `knowledge_document` | 仓库文档进入知识库 |
| `knowledge_document` | 1 : n | `knowledge_chunk` | 一篇文档切成多个检索片段 |
| `development_request` | 1 : n | `tool_invocation` | 一次请求可有多次工具调用 |
| `collaboration_run` | 1 : n | `tool_invocation` | 一次角色执行可调用多次工具 |
| `engineer_account` | 逻辑 1 : n | `audit_log` | 审计记录操作人，无外键 |
| `development_request` | 逻辑 1 : n | `audit_log` | 审计记录相关请求，无外键 |

### 关键约束

- 同一时刻最多一条非终态请求。终态为 `COMPLETED` / `REJECTED` / `FAILED` / `CANCELLED`。
- `active_request_lock` 全库最多一行，`lock_key` 固定为 `GLOBAL`。请求进入终态后删除该行。
- 同一请求同时只能有一条 `ACTIVE` 的 `lead_plan`。
- 同一请求同时只能有一条 `PENDING` 的 `confirmation_gate`。
- `workspace_snapshot.request_id` 唯一，一次请求最多一份工作区记录。
- `collaboration_run` 唯一约束：`(request_id, role, attempt_no)`。
- `audit_log` 只追加。`engineer_id`、`request_id` 是逻辑关联，没有外键，避免业务行变化影响审计留存。

## 3. 字段说明

### 3.1 `engineer_account`

研发工程师账号。第一版内置演示账号 `demo`。

| 字段 | 类型 | 含义 |
| --- | --- | --- |
| `id` | uuid PK | 账号主键 |
| `username` | varchar(64) UK | 登录名，全局唯一 |
| `password_hash` | varchar(255) | 密码哈希，不存明文 |
| `display_name` | varchar(64) | 页面展示名 |
| `status` | varchar(16) | `ACTIVE` 可用 / `DISABLED` 停用 |
| `created_at` | timestamptz | 创建时间 |
| `updated_at` | timestamptz | 最后更新时间 |

### 3.2 `auth_session`

登录会话。服务端只保存 token 哈希。

| 字段 | 类型 | 含义 |
| --- | --- | --- |
| `id` | uuid PK | 会话主键 |
| `engineer_id` | uuid FK | 所属工程师，指向 `engineer_account.id` |
| `token_hash` | varchar(255) UK | 登录令牌哈希，全局唯一 |
| `expires_at` | timestamptz | 过期时间 |
| `created_at` | timestamptz | 签发时间 |
| `revoked_at` | timestamptz 可空 | 主动注销时间；空表示尚未吊销 |

### 3.3 `repository_binding`

可协作的目标仓库。第一版至少有一条 `SAMPLE` 记录，指向内置示例仓库。

| 字段 | 类型 | 含义 |
| --- | --- | --- |
| `id` | uuid PK | 仓库绑定主键 |
| `name` | varchar(128) | 仓库显示名 |
| `source_type` | varchar(16) | `SAMPLE` 内置示例 / `LOCAL` 本地仓库 |
| `local_path` | text | 本地仓库路径 |
| `default_branch` | varchar(128) | 默认分支，通常是 `main` |
| `remote_url` | text 可空 | 远程地址，第一版可不填 |
| `created_at` | timestamptz | 创建时间 |
| `updated_at` | timestamptz | 最后更新时间 |

当前种子数据：`示例事项列表`，路径 `samples/item-list`。

### 3.4 `development_request`

一次研发请求，是整套业务数据的中心。状态只表达系统阶段，不规定必须派哪些角色。

| 字段 | 类型 | 含义 |
| --- | --- | --- |
| `id` | uuid PK | 请求主键 |
| `engineer_id` | uuid FK | 提交人，指向 `engineer_account.id` |
| `repository_id` | uuid FK | 目标仓库，指向 `repository_binding.id` |
| `title` | varchar(200) | 请求标题 |
| `raw_request` | text | 工程师提交的原文 |
| `status` | varchar(32) | 系统阶段，见下表 |
| `plan_mode` | varchar(16) | `UNDECIDED` 未判定 / `DIRECT_ANSWER` 直接回答 / `TASK_PLAN` 任务计划 |
| `current_gate` | varchar(32) | `NONE` 无门 / `CONFIRM` 等待确认 / `ENGINEER_REPLY` 等待补充 |
| `work_branch` | varchar(200) 可空 | 开始改代码后写入的工作分支 |
| `worktree_path` | text 可空 | 本次请求的 worktree 路径 |
| `base_commit` | varchar(64) 可空 | 起始提交 |
| `head_commit` | varchar(64) 可空 | 工作分支最新提交 |
| `failure_reason` | text 可空 | 失败原因 |
| `created_at` | timestamptz | 提交时间 |
| `updated_at` | timestamptz | 最后更新时间 |
| `finished_at` | timestamptz 可空 | 进入终态的时间 |

`status` 取值：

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

### 3.5 `active_request_lock`

全局排他锁，保证同时只处理一个研发请求。请求进入终态后删除该行。

| 字段 | 类型 | 含义 |
| --- | --- | --- |
| `lock_key` | varchar(32) PK | 固定值 `GLOBAL`，整张表最多一行 |
| `request_id` | uuid FK | 当前占用中的请求，指向 `development_request.id` |
| `locked_at` | timestamptz | 加锁时间 |

### 3.6 `lead_plan`

负责人计划。每次重规划新增一版，不覆盖旧计划。后续执行以当前 `ACTIVE` 计划为准。

| 字段 | 类型 | 含义 |
| --- | --- | --- |
| `id` | uuid PK | 计划主键 |
| `request_id` | uuid FK | 所属请求，指向 `development_request.id` |
| `version_no` | int | 同一请求内从 1 递增的计划版本 |
| `mode` | varchar(16) | `DIRECT_ANSWER` 直接回答 / `TASK_PLAN` 分派任务 |
| `summary` | text | 计划说明 |
| `needs_code_change` | boolean | 本次是否改代码 |
| `confirm_when_needed` | boolean | 负责人是否计划在必要时发起确认 |
| `status` | varchar(16) | `DRAFT` 草稿 / `ACTIVE` 当前有效 / `SUPERSEDED` 已被新版本替代 |
| `created_at` | timestamptz | 创建时间 |

### 3.7 `planned_task`

负责人分派出的任务。一次请求可以只包含部分角色。

| 字段 | 类型 | 含义 |
| --- | --- | --- |
| `id` | uuid PK | 任务主键 |
| `request_id` | uuid FK | 所属请求，指向 `development_request.id` |
| `plan_id` | uuid FK | 所属计划版本，指向 `lead_plan.id` |
| `role` | varchar(32) | `REQUIREMENT` / `PRODUCT` / `BACKEND` / `FRONTEND` / `TEST` |
| `title` | varchar(200) | 任务标题 |
| `instruction` | text | 分派说明 |
| `depends_on_task_id` | uuid FK 可空 | 前置任务，指向 `planned_task.id`；空表示无依赖 |
| `status` | varchar(16) | `PENDING` / `RUNNING` / `SUCCEEDED` / `FAILED` / `SKIPPED` / `CANCELLED` |
| `sort_no` | int | 同一计划内的展示和执行顺序 |
| `created_at` | timestamptz | 创建时间 |
| `updated_at` | timestamptz | 最后更新时间 |

### 3.8 `collaboration_run`

一次角色执行。返工会新开一条，不覆盖旧记录。对话上下文不在这张表，而在 AgentStateStore。

| 字段 | 类型 | 含义 |
| --- | --- | --- |
| `id` | uuid PK | 执行记录主键 |
| `request_id` | uuid FK | 所属请求，指向 `development_request.id` |
| `task_id` | uuid FK 可空 | 对应分派任务；负责人自己执行时为空 |
| `role` | varchar(32) | `LEAD` / `REQUIREMENT` / `PRODUCT` / `BACKEND` / `FRONTEND` / `TEST` |
| `attempt_no` | int | 同一请求同一角色的第几次执行，从 1 递增 |
| `status` | varchar(16) | `PENDING` / `RUNNING` / `SUCCEEDED` / `FAILED` / `SKIPPED` |
| `agent_user_id` | varchar(64) | 对应 AgentScope `userId`，通常是工程师 id |
| `agent_session_id` | varchar(128) | 对应 AgentScope `sessionId`，约定为 `{requestId}:{role}:{attemptNo}` |
| `input_summary` | text 可空 | 本次输入摘要 |
| `output_summary` | text 可空 | 本次输出摘要 |
| `error_message` | text 可空 | 失败信息 |
| `started_at` | timestamptz 可空 | 开始时间 |
| `finished_at` | timestamptz 可空 | 结束时间 |

### 3.9 `artifact`

协作产物。同类产物可有多版本，确认后标记当前有效版本。

| 字段 | 类型 | 含义 |
| --- | --- | --- |
| `id` | uuid PK | 产物主键 |
| `request_id` | uuid FK | 所属请求，指向 `development_request.id` |
| `run_id` | uuid FK 可空 | 产出该产物的执行记录，指向 `collaboration_run.id` |
| `artifact_type` | varchar(32) | `LEAD_PLAN` / `DIRECT_ANSWER` / `REQUIREMENT_CLARIFICATION` / `PRODUCT_PLAN` / `BACKEND_CHANGE` / `FRONTEND_CHANGE` / `TEST_REPORT` / `CHANGE_SUMMARY` / `DIFF` |
| `version_no` | int | 同一请求同一类型下的版本号 |
| `status` | varchar(16) | `DRAFT` / `CONFIRMED` / `SUPERSEDED` / `REJECTED` |
| `title` | varchar(200) | 产物标题 |
| `content_md` | text | Markdown 正文 |
| `extra_json` | jsonb 可空 | 结构化字段，如验收标准、风险列表 |
| `created_at` | timestamptz | 创建时间 |
| `confirmed_at` | timestamptz 可空 | 确认时间 |

### 3.10 `confirmation_gate`

负责人在必要时发起的人工确认。不是每次请求都会出现。

| 字段 | 类型 | 含义 |
| --- | --- | --- |
| `id` | uuid PK | 确认门主键 |
| `request_id` | uuid FK | 所属请求，指向 `development_request.id` |
| `gate_type` | varchar(32) | `PLAN` 计划确认 / `CHANGE` 变更确认 / `DECISION` 决策确认 / `ENGINEER_REPLY` 补充信息 |
| `reason` | text | 负责人为何此时需要确认 |
| `artifact_id` | uuid FK 可空 | 待确认产物，指向 `artifact.id` |
| `status` | varchar(16) | `PENDING` / `CONFIRMED` / `REJECTED` / `EDITED_CONFIRMED` |
| `engineer_id` | uuid FK 可空 | 处理人，处理后写入，指向 `engineer_account.id` |
| `comment` | text 可空 | 退回原因或备注 |
| `edited_content_md` | text 可空 | 工程师直接改稿后的正文 |
| `created_at` | timestamptz | 发起时间 |
| `decided_at` | timestamptz 可空 | 处理时间 |

### 3.11 `workspace_snapshot`

工作区与 Git 执行记录。只在真正改代码时出现。

| 字段 | 类型 | 含义 |
| --- | --- | --- |
| `id` | uuid PK | 快照主键 |
| `request_id` | uuid FK UK | 所属请求，一对一，指向 `development_request.id` |
| `worktree_path` | text | worktree 路径 |
| `work_branch` | varchar(200) | 工作分支名 |
| `base_commit` | varchar(64) | 起始提交 |
| `head_commit` | varchar(64) 可空 | 当前最新提交 |
| `commit_message` | text 可空 | 提交说明 |
| `pushed` | boolean | 是否已推远程，默认 false |
| `pull_request_url` | text 可空 | 可选 PR 地址 |
| `created_at` | timestamptz | 创建时间 |
| `updated_at` | timestamptz | 最后更新时间 |

### 3.12 `test_execution`

一次 Docker 内测试。若本次计划包含改代码，只有最近一次 `PASSED` 才允许自动提交。

| 字段 | 类型 | 含义 |
| --- | --- | --- |
| `id` | uuid PK | 测试记录主键 |
| `request_id` | uuid FK | 所属请求，指向 `development_request.id` |
| `run_id` | uuid FK 可空 | 对应测试角色执行，指向 `collaboration_run.id` |
| `command` | text | 实际执行的测试命令 |
| `status` | varchar(16) | `RUNNING` / `PASSED` / `FAILED` / `ERROR` |
| `exit_code` | int 可空 | 进程退出码 |
| `log_excerpt` | text 可空 | 日志摘要 |
| `log_path` | text 可空 | 完整日志文件路径 |
| `started_at` | timestamptz | 开始时间 |
| `finished_at` | timestamptz 可空 | 结束时间 |

### 3.13 `memory_entry`

正式记忆。只收已确认内容，未确认草稿不得写入。

| 字段 | 类型 | 含义 |
| --- | --- | --- |
| `id` | uuid PK | 记忆主键 |
| `engineer_id` | uuid FK | 所属工程师，指向 `engineer_account.id` |
| `request_id` | uuid FK 可空 | 来源请求，指向 `development_request.id` |
| `memory_type` | varchar(32) | `PREFERENCE` 偏好 / `CONFIRMED_PRACTICE` 已确认做法 / `REQUEST_OUTCOME` 请求结果 |
| `content` | text | 记忆正文 |
| `source_artifact_id` | uuid FK 可空 | 来源产物，指向 `artifact.id` |
| `created_at` | timestamptz | 写入时间 |

### 3.14 `knowledge_document`

知识库文档。第一版用于检索示例仓库文档。

| 字段 | 类型 | 含义 |
| --- | --- | --- |
| `id` | uuid PK | 文档主键 |
| `repository_id` | uuid FK | 所属仓库，指向 `repository_binding.id` |
| `path` | text | 仓库内路径，如 `README.md` |
| `title` | varchar(200) | 文档标题 |
| `content_hash` | varchar(64) | 内容哈希，用于判断是否需要重新切分 |
| `updated_at` | timestamptz | 最后更新时间 |

同一仓库同一路径唯一。

### 3.15 `knowledge_chunk`

文档切分后的检索片段。`embedding` 可空，第一版可先走关键词检索。

| 字段 | 类型 | 含义 |
| --- | --- | --- |
| `id` | uuid PK | 片段主键 |
| `document_id` | uuid FK | 所属文档，指向 `knowledge_document.id`，文档删除时级联删除 |
| `chunk_no` | int | 文档内片段序号，从 0 起 |
| `content` | text | 片段正文 |
| `embedding` | vector 可空 | 向量检索预留字段 |
| `metadata_json` | jsonb 可空 | 片段元数据 |

### 3.16 `tool_invocation`

MCP / 工具调用审计。参数需要脱敏后入库。

| 字段 | 类型 | 含义 |
| --- | --- | --- |
| `id` | uuid PK | 调用记录主键 |
| `request_id` | uuid FK | 所属请求，指向 `development_request.id` |
| `run_id` | uuid FK 可空 | 对应角色执行，指向 `collaboration_run.id` |
| `tool_name` | varchar(128) | 工具名 |
| `arguments_json` | jsonb 可空 | 脱敏后的调用参数 |
| `result_status` | varchar(16) | `SUCCEEDED` / `FAILED` / `DENIED` |
| `result_excerpt` | text 可空 | 结果摘要 |
| `started_at` | timestamptz | 开始时间 |
| `finished_at` | timestamptz 可空 | 结束时间 |

### 3.17 `audit_log`

关键操作审计，只追加不改写。

| 字段 | 类型 | 含义 |
| --- | --- | --- |
| `id` | uuid PK | 审计主键 |
| `engineer_id` | uuid 可空 | 操作人，逻辑关联 `engineer_account.id`，无外键 |
| `request_id` | uuid 可空 | 相关请求，逻辑关联 `development_request.id`，无外键 |
| `action` | varchar(64) | 动作名，如 `REQUEST_SUBMIT` / `PLAN_CONFIRM` / `GIT_COMMIT` |
| `detail_json` | jsonb 可空 | 动作详情 |
| `created_at` | timestamptz | 记录时间 |

## 4. Agent 运行态怎么挂

每个 `collaboration_run` 分配独立的 AgentScope 会话：

- `agent_user_id` = 研发工程师 id
- `agent_session_id` = `{requestId}:{role}:{attemptNo}`

这样刷新或重启后，可以按请求找回各角色会话，业务表继续只保存请求、计划、产物和审计。

## 5. 不在本库的数据

示例仓库自带自己的事项表，例如 `item`。这张表只存在于示例应用。演示需求“给列表页加筛选条件”改的是示例仓库代码，不会改本系统库表。

当前种子数据：

- 演示账号：`demo` / `demo123`
- 示例仓库：`samples/item-list`，默认分支 `main`
