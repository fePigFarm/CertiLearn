# 技术选型与依赖清单

> 文档目的：记录 CertiLearn 的全部技术栈、真实版本号、作用与所属层级。
> 适用范围：开发、运维。
> 最后更新：2026-12-03
>
> 版本获取方式：后端从打包产物 `BOOT-INF/lib` 解包核对，前端从 `node_modules` 读取实际安装版本，
> 运维从 `deploy/` 下的 Dockerfile 与 docker-compose 读取。均为实测值，非估算。

## 目录

- [1. 总览](#1-总览)
- [2. 后端](#2-后端)
- [3. 前端](#3-前端)
- [4. 数据库与中间件](#4-数据库与中间件)
- [5. 运维与部署](#5-运维与部署)
- [6. 层级汇总](#6-层级汇总)
- [7. 版本策略说明](#7-版本策略说明)
- [8. 明确不引入的技术](#8-明确不引入的技术)
- [9. 变更记录](#9-变更记录)

## 1. 总览

| 层级 | 数量 | 说明 |
| --- | --- | --- |
| 后端 | 28 | JVM 生态，Maven 管理，打包为 fat jar（共 79 个 jar） |
| 前端 | 12 | Node 生态，pnpm 管理，构建为静态资源 |
| 数据库与中间件 | 2 | MySQL、Redis |
| 运维与部署 | 12 | 本地工具链与容器镜像基线 |

## 2. 后端

### 2.1 语言与框架

| 名称 | 版本 | 作用 | 来源 |
| --- | --- | --- | --- |
| Java (OpenJDK) | 21.0.13 | 运行时语言，LTS | 系统安装 |
| Spring Boot | 3.5.16 | 应用框架，自动配置 + 内嵌容器 | `pom.xml` parent |
| Spring Framework | 6.2.19 | Boot 底层核心（IoC / AOP / Web / Tx） | Boot 传递 |
| Spring MVC | 6.2.19 | REST 接口层 | `spring-boot-starter-web` |
| Tomcat (embed) | 10.1.55 | 内嵌 Servlet 容器 | Boot 传递 |
| spring-boot-starter-validation | 随 Boot | 参数校验 starter | `pom.xml` |
| Hibernate Validator | 9.0.x | Jakarta Validation 实现 | starter 传递 |

### 2.2 持久层

| 名称 | 版本 | 作用 | 说明 |
| --- | --- | --- | --- |
| MyBatis | 3.5.19 | SQL 映射框架 | MP 的底层 |
| MyBatis-Plus | 3.5.19 | MyBatis 增强：CRUD / 分页 / 逻辑删除 / 雪花 ID | `mybatis-plus-spring-boot3-starter` |
| mybatis-plus-jsqlparser | 3.5.19 | 分页插件依赖的 SQL 解析桥接 | 3.5.9+ 拆包，需显式引入 |
| JSqlParser | 5.4 | SQL 语法解析器 | MP 传递 |
| MyBatis-Spring | 3.0.6 | MyBatis 与 Spring 整合 | 传递 |
| MySQL Connector/J | 9.7.0 | JDBC 驱动，runtime scope | Boot 管理版本 |
| HikariCP | 随 Boot | 数据库连接池 | Boot 默认连接池 |
| Spring JDBC | 6.2.19 | JDBC 抽象层 | Hikari 依赖 |

### 2.3 缓存

| 名称 | 版本 | 作用 | 说明 |
| --- | --- | --- | --- |
| Spring Data Redis | 3.5.13 | Redis 抽象层 | 已引入，尚未实际使用 |
| Lettuce | 6.6.0.RELEASE | Redis 客户端（基于 Netty） | Boot 传递 |
| Reactor Core | 3.7.19 | 响应式基础，Lettuce 依赖 | 传递 |

> Redis 为懒连接，未启动 Redis 时后端仍可正常启动；真正使用缓存时需先启动服务。

### 2.4 序列化与日志

| 名称 | 版本 | 作用 |
| --- | --- | --- |
| Jackson databind / core / annotations | 2.21.4 | JSON 序列化 |
| jackson-datatype-jsr310 | 2.21.4 | Java 8 时间类型（`LocalDateTime` 等）支持 |
| jackson-dataformat-yaml | 2.21.4 | YAML 解析 |
| SLF4J | 2.0.18 | 日志门面 |
| Logback classic / core | 1.5.34 | 日志实现 |
| Micrometer commons / observation | 1.15.12 | 指标采集抽象，Boot 内置 |

### 2.5 接口文档

| 名称 | 版本 | 作用 |
| --- | --- | --- |
| springdoc-openapi-starter-webmvc-ui | 2.10.1 | 从注解生成 OpenAPI 3 文档 |
| springdoc-openapi-starter-webmvc-api | 2.10.1 | 文档 API 端点 |
| Swagger UI | 5.35.1 | 可视化接口调试页面 |
| swagger-core-jakarta | 2.2.55 | OpenAPI 模型实现 |
| swagger-annotations-jakarta | 2.2.55 | OpenAPI 注解 |
| webjars-locator-lite | 1.1.3 | Swagger UI 静态资源定位 |

访问地址：`http://localhost:8080/api/swagger-ui.html`

### 2.6 开发期与测试

| 名称 | 版本 | 作用 | 说明 |
| --- | --- | --- | --- |
| Lombok | 1.18.46 | 消除 getter/setter 样板代码 | 仅编译期，不打进 jar |
| JUnit Jupiter | 5.12.2 | 单元测试框架 | test scope |
| spring-boot-starter-test | 3.5.16 | 测试 starter（含 AssertJ / Mockito / Hamcrest） | test scope |
| Maven | 3.10.0 | 构建工具与依赖管理 | 系统安装 |
| maven-compiler-plugin | 随 Maven | 编译 Java，配置 Lombok 注解处理器 | `pom.xml` build |
| spring-boot-maven-plugin | 3.5.16 | 打可执行 fat jar | `pom.xml` build |

> fat jar 内共 **79 个依赖 jar**，部署时只需 JRE，无需安装 Maven 或任何依赖。

## 3. 前端

### 3.1 运行时依赖（进入构建产物）

| 名称 | 版本 | 作用 | 说明 |
| --- | --- | --- | --- |
| Vue | 3.5.46 | 视图框架，Composition API + `<script setup>` | |
| Vue Router | 4.6.5 | SPA 路由，history 模式 | 锁定 4.x，见 7.2 |
| Pinia | 4.1.0 | 状态管理 | Vue 官方推荐 |
| Element Plus | 2.14.9 | UI 组件库 | 当前全量引入，可换按需 |
| axios | 1.22.0 | HTTP 客户端 | 单实例 + 请求/响应拦截器 |

### 3.2 构建期依赖（仅开发与构建）

| 名称 | 版本 | 作用 | 说明 |
| --- | --- | --- | --- |
| Vite | 8.4.1 | 开发服务器 + 打包器（Rollup / esbuild） | 要求 Node ≥ 20.19 / ≥ 22.12 |
| @vitejs/plugin-vue | 6.1.1 | 让 Vite 处理 `.vue` 单文件组件 | |
| TypeScript | 5.9.3 | 类型系统 | 锁定 5.9.x，见 7.3 |
| vue-tsc | 3.3.14 | 对 `.vue` 做类型检查 | `pnpm build` 前置步骤 |
| @vue/tsconfig | 0.9.1 | Vue 官方 tsconfig 基线 | `tsconfig.app.json` 继承 |
| @types/node | 26.6.11 | Node API 类型 | 供 `vite.config.ts` 使用 |
| pnpm | 8.15.9 | 包管理器 | 系统安装 |
| Node.js | 20.20.2 | 运行时 | 系统安装 |

> `vue-tsc -b` 会生成 `tsconfig.*.tsbuildinfo` 增量构建缓存，已被 `.gitignore` 忽略。

## 4. 数据库与中间件

| 名称 | 本地开发版本 | 部署模板版本 | 作用 |
| --- | --- | --- | --- |
| MySQL | 8.4.13（Homebrew） | 8.4（compose） | 主数据库 |
| Redis | 8.12.0（Homebrew） | 7.4-alpine（compose） | 缓存 / 会话 / 分布式锁（按需） |

### 4.1 MySQL（本机）

Homebrew 安装，keg-only，已建软链到 `/opt/homebrew/bin/mysql`：

```bash
brew install mysql@8.4
brew services start mysql@8.4
mysql -u root
```

- 监听：`127.0.0.1:3306`
- 数据目录：`/opt/homebrew/var/mysql`
- root 密码：空（本地开发），对应 `application-dev.yml` 中 `password: ""`

### 4.2 Redis（本机）

Homebrew 安装，服务已启动并开机自启：

```bash
brew install redis
brew services start redis
redis-cli ping          # 期望返回 PONG
```

- 客户端与服务端均为 8.12.0
- 监听：`127.0.0.1:6379`
- 无密码（本地开发），对应 `application-dev.yml` 中 `spring.data.redis` 配置

> Redis 客户端依赖（Lettuce 6.6.0）兼容 Redis 6 及以上协议，本机 8.12.0 可正常连接。

### 4.3 版本差异提示

本地 Redis 8.12.0 与部署模板 Redis 7.4 存在大版本差异。当前项目只用到基础命令
（`GET` / `SET` / `DEL` / `EXPIRE`），两者行为一致，不影响开发。

后续若使用 8.x 新特性（如新的 hash 字段过期语义），需同步升级
`deploy/docker/docker-compose.yml` 中的镜像版本，避免本地能跑、部署报错。

## 5. 运维与部署

### 5.1 本地工具链

| 名称 | 版本 | 作用 |
| --- | --- | --- |
| macOS | 25.6.0 (Tahoe) | 开发机系统 |
| Homebrew | 最新 | 包管理器 |
| Homebrew Services | 随 Homebrew | 管理 MySQL、Redis 等后台服务 |
| Docker Engine | 29.9.2 | 容器运行时 |
| Colima | 最新 | macOS 上的 Docker 虚拟机（当前未启动） |
| docker compose | 随 Docker | 多容器编排 |
| Git | 2.50.1 (Apple Git-155) | 版本控制 |
| zsh | 系统自带 | Shell |

### 5.2 容器镜像基线

| 镜像 | 版本 | 用途 | 出处 |
| --- | --- | --- | --- |
| maven | 3.9-eclipse-temurin-21 | 后端构建阶段 | `backend.Dockerfile` |
| eclipse-temurin | 21-jre | 后端运行阶段 | `backend.Dockerfile` |
| node | 22-alpine | 前端构建阶段 | `frontend.Dockerfile` |
| nginx | 1.27-alpine | 前端静态资源 + `/api` 反向代理 | `frontend.Dockerfile` |
| mysql | 8.4 | compose 中的数据库服务 | `docker-compose.yml` |
| redis | 7.4-alpine | compose 中的缓存服务 | `docker-compose.yml` |

## 6. 层级汇总

### 6.1 后端（28 项）

Java 21.0.13、Spring Boot 3.5.16、Spring Framework 6.2.19、Spring MVC、Tomcat 10.1.55、
spring-boot-starter-validation、Hibernate Validator、MyBatis 3.5.19、MyBatis-Plus 3.5.19、
mybatis-plus-jsqlparser、JSqlParser 5.4、MyBatis-Spring 3.0.6、MySQL Connector/J 9.7.0、
HikariCP、Spring JDBC、Spring Data Redis 3.5.13、Lettuce 6.6.0、Reactor Core 3.7.19、
Jackson 2.21.4（含 jsr310 / yaml）、SLF4J 2.0.18、Logback 1.5.34、Micrometer 1.15.12、
springdoc-openapi 2.10.1、Swagger UI 5.35.1、Lombok 1.18.46、JUnit Jupiter 5.12.2、
Maven 3.10.0、maven-compiler-plugin / spring-boot-maven-plugin。

### 6.2 前端（12 项）

Vue 3.5.46、Vue Router 4.6.5、Pinia 4.1.0、Element Plus 2.14.9、axios 1.22.0、
Vite 8.4.1、@vitejs/plugin-vue 6.1.1、TypeScript 5.9.3、vue-tsc 3.3.14、
@vue/tsconfig 0.9.1、@types/node 26.6.11、pnpm 8.15.9。

### 6.3 数据库与中间件（2 项）

MySQL 8.4.13（本地）/ 8.4（容器）、Redis 8.12.0（本地）/ 7.4（容器）。

### 6.4 运维与部署（12 项）

Docker Engine 29.9.2、Colima、docker compose、Nginx 1.27、eclipse-temurin 21-jre、
maven 3.9 镜像、node 22 镜像、Git 2.50.1、Homebrew、Homebrew Services、macOS 25.6.0、zsh。## 7. 版本策略说明

### 7.1 后端版本管理方式

`pom.xml` 只显式声明三个版本，其余由 Spring Boot BOM 统一管理：

```xml
<properties>
    <java.version>21</java.version>
    <mybatis-plus.version>3.5.19</mybatis-plus.version>
    <springdoc.version>2.10.1</springdoc.version>
</properties>
```

好处是升级 Boot 时传递依赖自动跟着走，不会出现 Jackson / Tomcat / Logback 版本互相打架。

### 7.2 Vue Router 锁定 4.x

`package.json` 写的是 `^4.6.5`。npm 上 `latest` 已是 **5.6.1**，但 5.x 是配合
Pinia 4 的新架构，社区资料少。自学阶段锁定 4.x 稳定线，升级前需单独评估。

### 7.3 TypeScript 锁定 5.9.x

`package.json` 写的是 `~5.9.3`（波浪号只允许补丁升级）。npm 上 `latest` 已是 **7.0.2**，
但 `vue-tsc` 3.x 只兼容 TS 5.x，升到 7.x 会导致类型检查失效。

### 7.4 本机 Node 与镜像 Node 的差异

镜像使用 `node:22-alpine`，本机是 Node 20.20.2。Vite 8 两者都支持，功能无差异；
若线上构建异常，优先怀疑此差异。

### 7.5 Redis 本地与容器版本差异

本机 Redis 8.12.0（Homebrew），部署模板 7.4-alpine（compose）。当前只用到
`GET` / `SET` / `DEL` / `EXPIRE` 这类基础命令，两者行为一致。

若后续用到 Redis 8.x 新特性（例如 hash 字段级过期），需同步升级
`deploy/docker/docker-compose.yml` 中的镜像，否则会出现"本地能跑、部署报错"。

## 8. 明确不引入的技术（现阶段）

| 技术 | 原因 |
| --- | --- |
| 微服务 / Spring Cloud | 单人开发、单一产品，模块化单体足够 |
| 消息队列（Kafka / RabbitMQ） | 当前无异步解耦场景 |
| Elasticsearch | 课程量级不足以支撑引入成本 |
| 多 module Maven 拆分 | 单应用即可，避免过早复杂化 |
| SSR / Nuxt | 后台管理为主，SEO 需求未确认 |
| Sa-Token / Spring Security | 认证方案在 D06 决策中定为 V1.0 仅账号密码，具体实现待设计 |
| unplugin-vue-components | Element Plus 当前全量引入，体积优化留待后续 |

## 9. 变更记录

| 日期 | 变更内容 | 变更人 |
| --- | --- | --- |
| 2026-12-03 | 建立技术选型基线 | - |
| 2026-12-03 | 补全真实版本号，按后端 / 前端 / 数据库 / 运维四层拆分，新增层级汇总与版本策略说明 | - |
| 2026-12-03 | 修正 Redis 版本：本机为 Homebrew 8.12.0，部署模板为 7.4，分开记录并补充差异说明 | - |
