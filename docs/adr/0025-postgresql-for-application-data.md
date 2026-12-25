# 应用数据使用 PostgreSQL，Agent 运行态单独存放

研发请求、确认、产物、审计和账号属于应用数据，第一版用 PostgreSQL 持久化。AgentScope 的会话运行态继续走 AgentStateStore，不把对话上下文和业务表混成一套模型。这样业务查询、审计和恢复边界更清楚。
