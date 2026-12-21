# 日志与 TraceId 设计

> 文档目的：确定 CertiLearn 运行日志的依赖、级别、字段、输出位置与 TraceId 传递方式。
> 适用范围：后端开发、运维。
> 最后更新：2026-12-19

## 1. 目标与边界

**要解决什么**：线上出问题时，能从一条错误日志倒推回「哪个用户的哪次请求、在哪个环节、发生了什么」。

**不做什么**（避免过度设计）：

| 不做 | 原因 |
| --- | --- |
| 引入 ELK / Loki / SkyWalking | 单机部署，日志文件 + grep 够用；集中式采集是运维工程，不是当前学习重点 |
| 引入 Micrometer Tracing / Sleuth | 单进程应用，MDC 足以串起一次请求 |
| 记录完整请求体/响应体 | 体积大、含敏感数据，且大部分排查不需要 |
| 把操作日志塞进日志文件 | 操作日志是业务数据，必须入库，见第 8 节 |

## 2. 依赖决策

**结论：不新增任何依赖。**

| 能力 | 由谁提供 | 来源 |
| --- | --- | --- |
| 日志门面（`log.info(...)` 的 API） | SLF4J | Spring Boot 传递依赖 |
| 日志实现（真正写文件） | Logback | Spring Boot 传递依赖 |
| 请求级上下文（MDC） | SLF4J MDC + Logback `%X{}` | 已在上面两个包里 |
| TraceId 生成 | JDK `UUID` | JDK 自带 |

**为什么 MDC 就够了**：MDC（Mapped Diagnostic Context）是绑定在当前线程上的一个 `Map`，往里放的键值会被 Logback 自动拼进这一线程后续每一行日志。一次 HTTP 请求在 Tomcat 里由一个线程从头跑到尾，所以放一次，全程有效。

**已知限制（后续步骤处理，本轮不实现）**：MDC 是线程私有的。请求交给 `@Async` 线程池或 MQ 消费者后，新线程的 MDC 是空的，traceId 会断。到做异步/MQ 那一步时，用 `TaskDecorator` 或消息头传递解决。

## 3. 日志级别规范

**级别不是「重要程度」，是「谁会因此被叫醒」。**

| 级别 | 什么情况用 | 例子 | 生产是否输出 |
| --- | --- | --- | --- |
| ERROR | 需要人介入，功能已不可用 | 数据库连不上、Redis 挂了、消息发送失败 | 是 |
| WARN | 异常但已降级或可自愈，或安全事件 | 认证失败、接口耗时超阈值、重试成功 | 是 |
| INFO | 业务关键节点，事后要能还原 | 登录成功、下单、订单状态流转、定时任务开始/结束 | 是 |
| DEBUG | 排查细节，正常时不看 | SQL 与参数、缓存命中、权限码比对 | 否 |
| TRACE | 不使用 | —— | 否 |

**两条容易写错的边界**：

| 场景 | ❌ 常见错误 | ✅ 正确 | 原因 |
| --- | --- | --- | --- |
| 用户密码输错 | ERROR | WARN | 这是正常业务分支，不需要人介入；打成 ERROR 会淹没真正的故障 |
| 参数校验不通过 | ERROR | WARN 或不打 | 客户端问题，服务端无故障 |

**级别配置**：

| 环境 | root | `com.certilearn` | 说明 |
| --- | --- | --- | --- |
| dev | info | debug | 看业务细节；SQL 由 MyBatis 的 `StdOutImpl` 单独输出 |
| prod | info | info | DEBUG 关闭，避免磁盘和性能开销 |

## 4. 字段设计

### 4.1 每行日志都带的字段（进 MDC 或 pattern）

| 字段 | 来源 | 是否进 MDC | 说明 |
| --- | --- | --- | --- |
| 时间 | Logback | 否 | `yyyy-MM-dd HH:mm:ss.SSS`，精确到毫秒才能看耗时 |
| 级别 | Logback | 否 | 定宽 5 字符，便于对齐阅读 |
| **traceId** | 过滤器生成 | **是** | 串联同一次请求的所有日志 |
| **userId** | 认证成功后写入 | **是** | 知道是谁触发的；未登录请求为空 |
| 线程名 | Logback | 否 | 排查线程池、异步问题时必需 |
| 类名（缩写） | Logback | 否 | 定位到代码位置 |

### 4.2 只在特定日志里打的字段

| 字段 | 何时打 | 为什么不进 MDC |
| --- | --- | --- |
| **客户端 IP** | 请求进入时打一条；登录/鉴权失败时打 | 每行都打会占满版面；有 traceId 就能反查那一条 |
| HTTP 方法 + URI | 请求进入、请求结束时 | 同上 |
| 耗时 | 请求结束时 | 只有结束那一刻才知道 |
| 异常栈 | ERROR / WARN 时 | 只有出错才有 |
| 业务标识（订单号、课程 ID） | 该业务自己的日志里 | 因业务而异，MDC 只放全局通用的 |

**为什么 IP 不进 MDC**：MDC 的价值是「每条日志都需要」，IP 只在排查特定问题时才需要，属于「按需」。判断标准是**这条信息是不是每行都必须有**。

### 4.3 日志格式

```
2026-12-19 19:40:12.345 INFO  [a1b2c3d4e5f6a7b8c9d0e1f2a3b4c5d6] [userId=1] [http-nio-8080-exec-1] c.c.e.s.ExamProjectServiceImpl - 查询项目列表 page=1 size=10
```

对应的 pattern：

```
%d{yyyy-MM-dd HH:mm:ss.SSS} %-5level [%X{traceId:-}] [userId=%X{userId:-}] [%thread] %logger{36} - %msg%n
```

`%X{traceId:-}` 中的 `:-` 表示 MDC 里没有这个键时输出空串，而不是输出字面量 `traceId`。

## 5. 输出位置

### 5.1 文件路径

| 环境 | 路径 | 由谁决定 |
| --- | --- | --- |
| dev | `logs/certilearn-server.log`（相对启动目录） | `application-dev.yml` 的 `logging.file.name` |
| prod | `/data/certilearn/logs/certilearn-server.log` | 环境变量 `LOG_FILE_PATH`（见 `docs/deployment/environment-configuration.md`） |

`logs/` 已加入 `.gitignore`，日志不会误提交。

**路径不写死在 XML 里**：用 Logback 的 `<springProperty>` 读取 Spring 配置项，这样换环境只改配置，不动日志配置文件。

### 5.2 文件划分

| 文件 | 内容 | 用途 |
| --- | --- | --- |
| `certilearn-server.log` | INFO 及以上全部 | 日常查看 |
| `certilearn-server-error.log` | 仅 ERROR | 出故障时直接看这个，不被 INFO 淹没 |
| 控制台 | dev 下彩色输出，prod 关闭 | 本地开发看 |

**为什么单独拆 error 文件**：不是为了让日志更"整齐"，是为了**故障时减少搜索范围**。生产上 INFO 一天可能几十万行，ERROR 可能只有几行。

### 5.3 滚动与保留

| 策略 | 取值 | 理由 |
| --- | --- | --- |
| 按天滚动 | 每天一个新文件 | 便于按日期定位 |
| 单文件上限 | 100MB | 防止某天异常刷屏把磁盘打满 |
| 保留天数 | 30 天 | 覆盖一个迭代周期，足够回溯 |
| 总量上限 | 3GB | 兜底，超出后删除最旧的 |

## 6. TraceId 生命周期

```
请求到达
   ↓
① 过滤器（最外层，早于 Spring Security）
   读请求头 X-Trace-Id → 有就沿用，没有就生成 32 位十六进制
   MDC.put("traceId", id)
   打一条 INFO：方法 + URI + IP
   ↓
② JWT 认证过滤器
   认证成功后 MDC.put("userId", userId)
   ↓
③ 业务代码
   所有 log.info/warn/error 自动带 traceId 和 userId，无需手写
   ↓
④ 过滤器 finally
   打一条 INFO：状态码 + 耗时
   MDC.clear()
   ↓
响应头回写 X-Trace-Id
```

### 6.1 三个关键决策

| 决策 | 为什么 |
| --- | --- |
| 过滤器放在 Spring Security **之前** | 否则认证阶段的日志没有 traceId，而认证失败恰恰最需要查 |
| 优先读请求头 `X-Trace-Id` | 网关或多服务调用时，上游已经生成了 id，必须沿用才能串成一条链 |
| `finally` 里 `MDC.clear()` | Tomcat 线程会复用，不清会把上一个请求的 traceId 带到下一个请求 |

### 6.2 为什么 traceId 要回写到响应头

前端报错时可以把 id 贴给后端，后端直接 `grep <id>` 拿到完整链路。没有这一步，用户只能说"我刚才操作失败了"，无法定位。

### 6.3 userId 为什么不能在 TraceId 过滤器里写

TraceId 过滤器在认证之前执行，那时还不知道是谁。只有 JWT 过滤器验完 token、查完 Redis 会话，才知道 userId。**顺序决定职责**：谁先知道，谁负责写。

## 7. 敏感信息红线

**以下内容一律不得出现在日志里**：

| 禁止记录 | 原因 |
| --- | --- |
| 明文密码、`password_hash` | 日志文件权限远低于数据库 |
| JWT token 全文 | 拿到即可冒充用户；最多记 jti |
| 验证码答案 | 等同于泄露凭证 |
| 完整身份证号、手机号 | 需要时脱敏为 `138****1234` |
| 完整请求体 | 可能含上述所有内容 |

**排查需要看参数时**：只打关键业务字段（订单号、项目 ID），不打整个对象。

## 8. 与操作日志的区别

| | 运行日志（本文档） | 操作日志（后续模块） |
| --- | --- | --- |
| 存哪 | 日志文件 | MySQL 表 |
| 内容 | 技术过程：SQL、异常、耗时 | 业务事实：谁、何时、改了什么、改前改后 |
| 生命周期 | 30 天滚动删除 | 长期保留 |
| 谁看 | 开发、运维 | 运营、管理员、审计 |
| 能否丢 | 可以丢一部分 | 一条都不能丢 |

**联系**：操作日志记录「谁删了 ID=123 的项目」，运行日志用同一个 traceId 记录「这次删除经历了哪些步骤、耗时多少、有没有报错」。两者靠 traceId + 时间 + 用户能对上。

## 9. 落地文件清单

| 轮次 | 文件 | 动作 | 内容 |
| --- | --- | --- | --- |
| 本轮 | `docs/architecture/logging-design.md` | 新增 | 本文档 |
| 下一轮 | `backend/src/main/resources/logback-spring.xml` | 新增 | 输出格式、双文件、滚动策略、profile 区分 |
| 下一轮 | `backend/src/main/java/com/certilearn/common/logging/TraceIdFilter.java` | 新增 | 生成/沿用 traceId、写 MDC、记录入口日志、清理 |
| 再下一轮 | `backend/src/main/java/com/certilearn/security/JwtAuthenticationFilter.java` | 修改 | 认证成功后写入 userId 到 MDC |
| 再下一轮 | `application.yml` / `application-prod.yml` | 修改 | `logging.file.name`、级别、pattern |

## 10. 验证方式

| 验证项 | 方法 |
| --- | --- |
| traceId 是否出现 | 启动后调任意接口，看控制台每行是否都有同一个 32 位 id |
| 同一请求是否同 id | 一次请求产生的多行日志，id 应完全一致 |
| 不同请求是否不同 id | 连续调两次，id 应不同 |
| userId 是否写入 | 带 token 调接口，日志里 `userId=` 有值；不带 token 则为空 |
| 响应头是否回写 | `curl -i` 看响应头有无 `X-Trace-Id` |
| error 文件是否分离 | 故意触发一个异常，确认 error 文件里有、普通文件里也有 |
| 线程复用是否串号 | 连续快速调多次，确认 traceId 不重复、不残留 |

## 11. 变更记录

| 日期 | 变更内容 | 变更人 |
| --- | --- | --- |
| 2026-12-19 | 建立文档 | - |
