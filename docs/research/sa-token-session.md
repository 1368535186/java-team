# Sa-Token 会话存储调研

调研日期：2026-12-25  
范围：仅官方文档、官方仓库与官方源码。未使用第三方博客。  
版本锚点：官方最新发行版 [v1.46.0](https://github.com/dromara/Sa-Token/releases/tag/v1.46.0)。

## 结论

Spring Boot 3 应用若用 Sa-Token 做登录、注销和鉴权，**不需要**再自建 PostgreSQL 表 `auth_session (id, engineer_id, token_hash, expires_at, created_at, revoked_at)`。

Sa-Token 自己维护 `token → loginId` 映射和 Account-Session。默认存在进程内存；要跨重启保留登录态，官方路径是接入 Redis（或自行实现 `SaTokenDao`）。官方发行包不提供 PostgreSQL / MyBatis 会话表。

用户表、密码校验仍由业务库负责。`StpUtil.login(id)` 只接收账号 id，不替代业务用户表。

## 文档站点说明

任务指定的 `https://sa-token.cc/` 当前 **301** 到官方文档站 `https://sa-token.com/`。官方 README 也将在线文档写为 `https://sa-token.com`。

- `https://sa-token.cc/` → `Location: https://sa-token.com/`
- `https://sa-token.cc/doc.html` → `Location: https://sa-token.com/doc.html`
- 官方 README：<https://github.com/dromara/sa-token/blob/dev/README.md>
- 官方文档首页：<https://sa-token.com/>、<https://sa-token.com/doc.html>

下文引用以当前官方文档站 `sa-token.com` 与 GitHub `dromara/sa-token` 的 `v1.46.0` 源码为准。官方文档也给出 Gitee / AtomGit 源码入口：<https://sa-token.com/start/download.html>。

---

## 1. 默认把 token→loginId 和 Account-Session 存在哪里

**默认存在进程内存。** 所有会话读写都走 `SaTokenDao`。未注册其它实现时，`SaManager.getSaTokenDao()` 安装 `SaTokenDaoDefaultImpl`，底层是 `ConcurrentHashMap`。

来源：

- 默认实现类注释：“基于 SaTimedCache - ConcurrentHashMap （内存缓存，系统重启后数据丢失）”  
  <https://github.com/dromara/sa-token/blob/v1.46.0/sa-token-core/src/main/java/cn/dev33/satoken/dao/SaTokenDaoDefaultImpl.java>
- `SaManager` 在 `saTokenDao == null` 时执行 `new SaTokenDaoDefaultImpl()`  
  <https://github.com/dromara/sa-token/blob/v1.46.0/sa-token-core/src/main/java/cn/dev33/satoken/SaManager.java>
- 官方文档：“Sa-Token 默认将数据保存在内存中”  
  <https://sa-token.com/up/integ-redis.html>
- 缓存层扩展：“默认方式：储存在内存中，位于 core 核心包。”  
  <https://sa-token.com/plugin/dao-extend.html>
- FAQ：“你没有为 sa-token 集成 Redis，框架默认将会话数据保存在内存中”  
  <https://sa-token.com/more/common-questions.html>

**token→loginId 映射** 由 `StpLogic.saveTokenToIdMapping` 写入 `SaTokenDao.set(key, loginId, timeout)`。key 为：

```text
{tokenName}:{loginType}:token:{tokenValue}
```

默认示例：`satoken:login:token:47ab0105-2be1-400c-b517-82f81a0cfcf8 → 10001`。value 是 loginId 字符串，TTL 等于该 token 的 timeout。

来源：

- <https://github.com/dromara/sa-token/blob/v1.46.0/sa-token-core/src/main/java/cn/dev33/satoken/stp/StpLogic.java>  
  （`saveTokenToIdMapping`、`splicingKeyTokenValue`、`getLoginIdNotHandle`）
- 官方数据结构页：<https://sa-token.com/arch/data-structure.html>

**Account-Session** 由 `StpLogic.getSessionByLoginId` 通过 `SaTokenDao.getSession` / `setSession` 读写。key 为：

```text
{tokenName}:{loginType}:session:{loginId}
```

默认示例：`satoken:login:session:1000001`。登录时 `createLoginSession` 会创建或续期该 Account-Session，并把本次登录终端（含原始 `tokenValue`）记到 Session 的 `terminalList`。

来源：

- <https://github.com/dromara/sa-token/blob/v1.46.0/sa-token-core/src/main/java/cn/dev33/satoken/stp/StpLogic.java>  
  （`createLoginSession`、`getSessionByLoginId`、`splicingKeySession`、`getSessionBySessionId`）
- <https://sa-token.com/arch/data-structure.html>
- Account-Session 定义：<https://sa-token.com/use/session.html>、<https://sa-token.com/fun/session-model.html>
- `tokenName` 同时是 Cookie 名和数据持久化前缀：<https://sa-token.com/use/config.html>  
  源码：<https://github.com/dromara/sa-token/blob/v1.46.0/sa-token-core/src/main/java/cn/dev33/satoken/config/SaTokenConfig.java>

同一套 key 规则也用于 Token-Session、last-active 等；它们同样进入当前 `SaTokenDao`，默认仍是内存。

---

## 2. 默认存储能否在进程重启后保留

**不能。** 默认内存实现随 JVM 进程结束而丢失。官方把“重启后数据丢失”列为默认内存模式的缺点，并说明未集成 Redis 时项目重启会导致已颁发 token 无效。

来源：

- 默认实现注释：“系统重启后数据丢失”  
  <https://github.com/dromara/sa-token/blob/v1.46.0/sa-token-core/src/main/java/cn/dev33/satoken/dao/SaTokenDaoDefaultImpl.java>
- “重启后数据会丢失。”  
  <https://sa-token.com/up/integ-redis.html>
- FAQ：“在不集成 Redis 的情况下：颁发 token 后，项目重启了，导致 token 无效。”  
  <https://sa-token.com/more/common-questions.html>
- FAQ：“框架默认将会话数据保存在内存中，项目重启后数据会消失。”  
  <https://sa-token.com/more/common-questions.html>
- Caffeine、Hutool TimedCache 插件同样标注“系统重启后数据丢失”：  
  <https://github.com/dromara/sa-token/blob/v1.46.0/sa-token-plugin/sa-token-caffeine/src/main/java/cn/dev33/satoken/dao/SaTokenDaoForCaffeine.java>  
  <https://github.com/dromara/sa-token/blob/v1.46.0/sa-token-plugin/sa-token-hutool-timed-cache/src/main/java/cn/dev33/satoken/dao/SaTokenDaoForHutoolTimedCache.java>

集成 Redis 后，会话数据在 Redis 中；官方 FAQ 同时写明：若 Redis 自身重启且数据未保留，token 也会失效。  
<https://sa-token.com/more/common-questions.html>  
<https://sa-token.com/up/integ-redis.html>

---

## 3. 官方持久化选项；是否自带 PostgreSQL / MyBatis 会话表

官方把持久化抽象为 `SaTokenDao`。文档写明：不同实现可存到内存 Map、Redis 等；自定义存储也通过实现该接口完成。

来源：

- <https://sa-token.com/api/sa-token-dao.html>
- <https://github.com/dromara/sa-token/blob/v1.46.0/sa-token-core/src/main/java/cn/dev33/satoken/dao/SaTokenDao.java>
- <https://sa-token.com/plugin/dao-extend.html>

### 官方已提供的存储实现（v1.46.0）

| 方式 | 说明 | 来源 |
| --- | --- | --- |
| 内存（默认） | `SaTokenDaoDefaultImpl`，core 包 | [dao-extend](https://sa-token.com/plugin/dao-extend.html)、[SaTokenDaoDefaultImpl](https://github.com/dromara/sa-token/blob/v1.46.0/sa-token-core/src/main/java/cn/dev33/satoken/dao/SaTokenDaoDefaultImpl.java) |
| Redis Template | `sa-token-redis-template` | [integ-redis](https://sa-token.com/up/integ-redis.html) |
| Redis + JDK 序列化 | `sa-token-redis-template-jdk-serializer` | [dao-extend](https://sa-token.com/plugin/dao-extend.html) |
| Redisson | `sa-token-redisson`、`sa-token-redisson-spring-boot-starter` | [integ-redis](https://sa-token.com/up/integ-redis.html) |
| 独立 Redis / Redisson | `sa-token-alone-redis`、`sa-token-alone-redisson` | [alone-redis](https://sa-token.com/plugin/alone-redis.html) |
| Redisx | `sa-token-redisx` | [dao-extend](https://sa-token.com/plugin/dao-extend.html) |
| Caffeine（内存） | `sa-token-caffeine` | [dao-extend](https://sa-token.com/plugin/dao-extend.html) |
| Hutool TimedCache（内存） | `sa-token-hutool-timed-cache` | [dao-extend](https://sa-token.com/plugin/dao-extend.html) |
| 自定义 `SaTokenDao` | 实现接口并注册 | [SaTokenDao](https://sa-token.com/api/sa-token-dao.html)、[dao-extend](https://sa-token.com/plugin/dao-extend.html) |

官方 Redis 集成说明：引入依赖后由框架自动保存，上层 API 不变。  
<https://sa-token.com/up/integ-redis.html>

官方插件模块列表（`v1.46.0` 的 `sa-token-plugin/pom.xml`）只有上述缓存 / Redis 类插件，没有 JDBC、MyBatis、PostgreSQL 模块：  
<https://github.com/dromara/sa-token/blob/v1.46.0/sa-token-plugin/pom.xml>

对 `v1.46.0` 源码包中 `sa-token-core`、`sa-token-plugin`、`sa-token-starter`、`sa-token-demo` 检索 `postgresql` / `PostgreSQL` / `postgres` / `mybatis` / `MyBatis` / `*.sql`，无命中。官方 `SaTokenDao*` 实现仅为默认内存、Redis 系列、Redisson、Caffeine、Hutool，以及 JFinal 的 Redis Dao。

源码包：官方文档列出的 Gitee 仓库标签 `v1.46.0`  
<https://gitee.com/dromara/sa-token>  
对应 GitHub：<https://github.com/dromara/sa-token/tree/v1.46.0>

官方文档“缓存层扩展”“集成 Redis”“仓库目录”页检索上述 SQL 关键词，无 PostgreSQL / MyBatis 会话方案：  
<https://sa-token.com/plugin/dao-extend.html>  
<https://sa-token.com/up/integ-redis.html>  
<https://sa-token.com/arch/dir-intro.html>

FAQ 中出现的 “MyBatis-Plus” 仅作为丢失 Web 上下文时的示例，与会话表无关：  
<https://sa-token.com/more/common-questions.html>

### MongoDB 参考页

官方文档有“集成 MongoDB 参考一 / 参考二”，做法是**自行实现 `SaTokenDao`**。参考一写明示例代码在社区仓库 `https://gitee.com/lilihao/sa-token-mongodb-demo`，并写“这个 SaTokenMongoDao 是仿照官方的 redis 集成实现的”。`v1.46.0` 官方插件列表中没有 MongoDB 模块。这两页说明官方允许用自定义 Dao 接到其它存储，但它们不是官方发行的 PostgreSQL 会话表。

- <https://sa-token.com/up/integ-spring-mongod-1.html>
- <https://sa-token.com/up/integ-spring-mongod-2.html>
- <https://sa-token.com/up/integ-redis.html>（文末链到上述 MongoDB 参考）

因此：若坚持把会话放进 PostgreSQL，只能自己实现 `SaTokenDao`。这不是使用 Sa-Token 登录鉴权的前置条件。

---

## 4. 登录、注销、超时、踢人如何工作

### 登录

业务先校验账号密码，再调用 `StpUtil.login(loginId)`。框架会：

1. 分配可用 token  
2. 创建或续期该账号的 Account-Session，并记录终端  
3. 写入 `token → loginId` 映射  
4. 如开启 `active-timeout`，写入最后活跃时间  
5. 把 token 注入当前请求上下文（默认可写 Cookie）

来源：

- <https://sa-token.com/use/login-auth.html>
- <https://sa-token.com/start/example.html>
- <https://github.com/dromara/sa-token/blob/v1.46.0/sa-token-core/src/main/java/cn/dev33/satoken/stp/StpLogic.java>（`login`、`createLoginSession`）

鉴权时 `StpUtil.checkLogin()` 等同 `getLoginId()`：从请求读取 token，再用 `SaTokenDao.get(token key)` 取 loginId。找不到映射则视为未登录 / token 无效。

来源：

- <https://sa-token.com/use/login-auth.html>
- <https://github.com/dromara/sa-token/blob/v1.46.0/sa-token-core/src/main/java/cn/dev33/satoken/stp/StpLogic.java>（`checkLogin`、`getLoginId`、`getLoginIdNotHandle`）

### 注销

`StpUtil.logout()` 注销当前 token：删除 token→id 映射、Token-Session、活跃时间，并从 Account-Session 移除该终端；终端数为 0 时注销 Account-Session。默认可同时清 Cookie。

`StpUtil.logout(loginId)` 强制该账号下线。

来源：

- <https://sa-token.com/use/login-auth.html>
- <https://sa-token.com/use/kick.html>
- <https://github.com/dromara/sa-token/blob/v1.46.0/sa-token-core/src/main/java/cn/dev33/satoken/stp/StpLogic.java>（`logout`、`logoutByTokenValue`、`_logoutByTokenValue`）

### Token 超时

两种策略：

- `timeout`：token 最长有效期，默认 2592000 秒（30 天），`-1` 永不过期。到期后映射 key 因 TTL 消失。
- `active-timeout`：最低活跃频率，默认 `-1` 不限制。超时未访问则冻结；冻结检查依据 last-active 的时间戳，而不是只看 TTL。

来源：

- <https://sa-token.com/fun/token-timeout.html>
- <https://sa-token.com/use/config.html>
- <https://sa-token.com/arch/data-structure.html>
- <https://github.com/dromara/sa-token/blob/v1.46.0/sa-token-core/src/main/java/cn/dev33/satoken/stp/StpLogic.java>（`getTokenTimeout` 读取映射 key 的剩余 TTL）

默认 Dao 下，token 过期后映射从存储中消失，再次访问通常得到场景值 `-2`（token 无效）。官方 FAQ 说明：过期后数据已从 Redis 消失，框架无法区分“曾经存在但已过期”和“从未存在”，因此返回 `-2`；集成 `sa-token-jwt` 后才能区分并返回 `-3`。

- <https://sa-token.com/more/common-questions.html>
- <https://sa-token.com/fun/not-login-scene.html>

### 踢人下线

`StpUtil.kickout(loginId)` / `kickoutByTokenValue(token)`：找到对应 token 后使其失效。与强制注销的差别是：踢人**不删除** token 映射，而是把 value 改成踢下线标记；对方再访问时提示 token 已被踢下线（场景值 `-5`）。顶人下线同理，标记为 `-4`。

来源：

- <https://sa-token.com/use/kick.html>
- <https://sa-token.com/fun/not-login-scene.html>
- <https://github.com/dromara/sa-token/blob/v1.46.0/sa-token-core/src/main/java/cn/dev33/satoken/stp/StpLogic.java>（`kickout`、`_fireLogoutEvent` 在 `KICKOUT` 时调用 `updateTokenToIdMapping(tokenValue, NotLoginException.KICK_OUT)`）

`is-concurrent: false` 时，新登录会顶掉旧登录，属于框架内部的 replaced 流程。  
<https://sa-token.com/use/config.html>  
<https://sa-token.com/up/mutex-login.html>

---

## 5. 存的是原始 token 还是 hash

**存原始 token，不做 hash。**

证据：

1. 持久化 key 直接拼接原始 `tokenValue`：`{tokenName}:{loginType}:token:{tokenValue}`。  
   源码 `splicingKeyTokenValue`：  
   <https://github.com/dromara/sa-token/blob/v1.46.0/sa-token-core/src/main/java/cn/dev33/satoken/stp/StpLogic.java>  
   文档示例使用完整 UUID：  
   <https://sa-token.com/arch/data-structure.html>
2. 鉴权用请求中的原始 token 去 `SaTokenDao.get(...)`，没有先做摘要。  
   同上 `getLoginIdNotHandle`。
3. 默认 token 由 UUID / 随机串生成，不是对 token 再哈希后存储。  
   <https://sa-token.com/up/token-style.html>  
   <https://github.com/dromara/sa-token/blob/v1.46.0/sa-token-core/src/main/java/cn/dev33/satoken/strategy/SaStrategy.java>
4. Account-Session 的 `terminalList` 示例中也保存原始 `tokenValue`。  
   <https://sa-token.com/arch/data-structure.html>
5. Redis 集成示例 key 形态为 `satoken:login:token:xxxx`，其中 `xxxx` 即 token 本身。  
   <https://sa-token.com/up/integ-redis.html>

因此自定义表里的 `token_hash` 列不是 Sa-Token 的存储模型。Sa-Token 把原始 token 当作查找键。

---

## 6. Spring Boot 3 starter 坐标

官方文档写明：SpringBoot 3.x 引入 `sa-token-spring-boot3-starter`。

```xml
<dependency>
    <groupId>cn.dev33</groupId>
    <artifactId>sa-token-spring-boot3-starter</artifactId>
    <version>1.46.0</version>
</dependency>
```

来源：

- <https://sa-token.com/start/example.html>
- <https://sa-token.com/start/download.html>
- 仓库目录：`sa-token-spring-boot3-starter` 为 “Sa-Token 整合 SpringBoot3 快速集成”  
  <https://sa-token.com/arch/dir-intro.html>
- 源码 artifactId：  
  <https://github.com/dromara/sa-token/blob/v1.46.0/sa-token-starter/sa-token-spring-boot3-starter/pom.xml>

`sa-token-spring-boot-starter` 对应 Spring Boot 2。Spring Boot 3 的 Redis 示例模块为 `sa-token-demo-springboot3-redis`。  
<https://sa-token.com/start/example.html>  
<https://github.com/dromara/sa-token/tree/v1.46.0/sa-token-demo>

---

## 对 `auth_session` 表的直接含义

| 设想列 | Sa-Token 实际做法 |
| --- | --- |
| `engineer_id` | loginId，存在 token 映射的 value，以及 Account-Session 的 key / 字段 |
| `token_hash` | 使用原始 token 作为 key 的一部分 |
| `expires_at` | 由 `SaTokenDao` 的 TTL / `timeout` 表达 |
| `created_at` | Account-Session / 终端信息中有创建时间 |
| `revoked_at` | 注销删除映射；踢人 / 顶人把映射 value 改成异常标记 |

登录校验只依赖 Sa-Token 当前 `SaTokenDao` 中的映射是否有效。业务库继续保存工程师账号即可。若生产环境需要重启后仍保持登录，按官方文档接入 Redis，而不是新增 `auth_session` 表。
