# 部署架构

> 文档目的：描述 CertiLearn 的部署拓扑、发布流程与回滚策略。
> 适用范围：开发、运维。
> 最后更新：2026-12-03

## 1. 部署拓扑

初期采用单机部署：

```mermaid
flowchart TB
    User[用户浏览器] --> Nginx
    subgraph Host[单台服务器]
        Nginx -->|"静态资源 /"| Static[Nginx 静态目录 frontend dist]
        Nginx -->|"/api 反向代理"| App[certilearn-server :8080]
        App --> MySQL[(MySQL 8)]
        App --> Redis[(Redis 7)]
    end
```

## 2. 部署单元

| 单元 | 形态 | 说明 |
| --- | --- | --- |
| 前端 | Nginx 静态资源 | `pnpm build` 产物 `frontend/dist` |
| 后端 | 单个 jar / 容器 | `backend/target/certilearn-server-*.jar` |
| MySQL | 独立服务 / 容器 | 需持久化数据卷 |
| Redis | 独立服务 / 容器 | 可接受丢失的数据放这里 |

## 3. 目录约定（服务器）

```
/opt/certilearn/
├── app/                 certilearn-server.jar
├── static/              前端构建产物
├── logs/                应用日志
└── uploads/             本地文件存储（如使用）
```

## 4. 发布流程

1. 后端：`mvn -DskipTests package` 生成 jar，上传替换 `app/certilearn-server.jar`，重启服务。
2. 前端：`pnpm build` 生成 `dist`，同步到 `static/` 目录（同名覆盖），无需重启 Nginx。
3. 数据库变更：先执行 `docs/database/sql/` 中新增的 DDL 脚本，再发布应用。
4. 验证：检查 `/api` 健康探测、关键页面可访问、日志无异常。

## 5. 回滚

- 保留上一个版本的 jar 与 `dist` 备份，回滚即替换回旧文件并重启。
- 数据库变更需提前评估是否可回滚，不可逆变更（删列、改类型）单独评审。

## 6. 待补充

- 域名与 HTTPS 证书
- CI/CD 流水线（当前手动发布）
- 备份策略（数据库定时备份）
- 监控与告警

## 7. 变更记录

| 日期 | 变更内容 | 变更人 |
| --- | --- | --- |
| 2026-12-03 | 建立部署架构文档骨架 | - |
