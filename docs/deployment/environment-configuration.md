# 环境配置

> 文档目的：列出 CertiLearn 各环境所需配置项与环境变量。
> 适用范围：开发、运维。
> 最后更新：2026-12-03

## 1. 环境划分

| 环境 | profile | 用途 | 数据源 |
| --- | --- | --- | --- |
| 本地开发 | `dev` | 日常开发 | 本地 MySQL / Redis |
| 生产 | `prod` | 对外服务 | 独立 MySQL / Redis，全部通过环境变量注入 |

## 2. 后端配置来源

| 文件 | 内容 |
| --- | --- |
| `application.yml` | 公共配置（端口、context-path、MyBatis-Plus、Jackson、springdoc） |
| `application-dev.yml` | 开发环境数据源与 Redis |
| `application-prod.yml` | 生产环境，所有敏感项用 `${ENV_VAR}` 占位 |
| `application-local.yml` | 本地私有覆盖，已被 `.gitignore` 忽略 |

启动指定环境：

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
java -jar certilearn-server.jar --spring.profiles.active=prod
```

## 3. 生产环境变量

| 变量 | 必填 | 说明 | 示例 |
| --- | --- | --- | --- |
| `SERVER_PORT` | 否 | 服务端口，默认 8080 | `8080` |
| `DB_URL` | 是 | JDBC 连接串 | `jdbc:mysql://127.0.0.1:3306/certilearn?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai` |
| `DB_USERNAME` | 是 | 数据库账号 | `certilearn` |
| `DB_PASSWORD` | 是 | 数据库密码 | - |
| `DB_POOL_MIN_IDLE` | 否 | 连接池最小空闲，默认 5 | `5` |
| `DB_POOL_MAX_SIZE` | 否 | 连接池最大连接，默认 20 | `20` |
| `REDIS_HOST` | 是 | Redis 地址 | `127.0.0.1` |
| `REDIS_PORT` | 否 | Redis 端口，默认 6379 | `6379` |
| `REDIS_PASSWORD` | 否 | Redis 密码 | - |
| `REDIS_DATABASE` | 否 | Redis 库号，默认 0 | `0` |
| `API_DOCS_ENABLED` | 否 | 是否开启接口文档，生产默认 false | `false` |
| `SECURITY_ENABLED` | 否 | 是否开启鉴权，生产默认 true | `true` |
| `FILE_STORAGE_PATH` | 否 | 本地上传目录 | `/data/certilearn/uploads` |
| `LOG_FILE_PATH` | 否 | 日志文件路径 | `/data/certilearn/logs/certilearn-server.log` |

## 4. 前端环境变量

| 变量 | 环境 | 说明 |
| --- | --- | --- |
| `VITE_APP_TITLE` | 全部 | 页面标题 |
| `VITE_API_BASE_URL` | 全部 | 接口基础路径，默认 `/api` |

本地覆盖放 `.env.local`（已忽略）。

## 5. 本地开发依赖

- MySQL：库名 `certilearn`，字符集 `utf8mb4`
- Redis：默认 `localhost:6379`，无密码

可参考 `deploy/docker/docker-compose.yml` 启动。

## 6. 变更记录

| 日期 | 变更内容 | 变更人 |
| --- | --- | --- |
| 2026-12-03 | 建立环境配置文档 | - |
