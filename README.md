# 研发小队处理台

第一版用内置演示账号，对示例仓库提交研发请求。负责人会直接回答、追问，或只分派需要的角色。

仓库按目录拆开：后端在 `backend/`，处理台前端在 `frontend/`，示例仓库在 `samples/`。

## 本地用 IDEA 启动

1. 先保证本机 PostgreSQL `localhost:5432` 和 Valkey `localhost:6379` 已启动。
2. 用 IDEA 打开本仓库。
3. 启动后端：在 `backend/config/deepseek.yml` 里填写 `myagent.lead.api-key`，再运行 **本地真实模型**。
4. 启动前端：运行配置选 **前端处理台**。第一次需要先在 `frontend/` 执行 `npm install`。
5. 启动后打开：
   - 处理台：http://localhost:5173
   - 示例事项列表：http://localhost:5173/sample/item-list
6. 演示账号：`demo` / `demo123`

后端接口在 http://localhost:8080 。前端开发服务器会把 `/api` 和 `/sample` 代理过去。

## 测试

```bash
cd backend
mvn test
```

测试使用替身负责人和角色，不依赖真实模型。

## Compose

```bash
docker compose up --build
```

Compose 会启动后端应用、PostgreSQL 和 Valkey。本地日常开发优先用 IDEA 分别启动前后端。
