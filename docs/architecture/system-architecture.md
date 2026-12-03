# 系统架构

> 文档目的：描述 CertiLearn 的整体架构、模块划分与关键技术决策。
> 适用范围：开发。
> 最后更新：2026-12-03

## 1. 整体形态

单体应用（模块化单体），前后端分离部署：

```mermaid
flowchart LR
    Browser[浏览器] --> Nginx[Nginx]
    Nginx -->|静态资源| Web[Vue 3 前端 dist]
    Nginx -->|"/api 反向代理"| Server[Spring Boot certilearn-server]
    Server --> MySQL[(MySQL 8)]
    Server --> Redis[(Redis 7)]
    Server --> OSS[对象存储 待定]
```

开发环境由 Vite dev server 代理 `/api`，不经过 Nginx。

## 2. 仓库结构

```
certilearn/                 Monorepo
├── backend/                certilearn-server（Spring Boot）
├── frontend/               certilearn-web（Vue 3）
├── docs/                   技术文档
├── deploy/                 部署配置模板
└── scripts/                项目脚本
```

前后端虽在同一仓库，但依赖安装、构建、运行完全独立。

## 3. 后端架构

### 3.1 分层

```
controller  →  service  →  mapper  →  MySQL
     ↓            ↓
    dto/vo      entity / enums
```

- `controller`：仅做参数校验与编排，不写业务逻辑。
- `service`：业务逻辑实现，事务边界在这里。
- `mapper`：MyBatis-Plus 数据访问。
- 模块间调用通过 service 接口，不跨模块直接访问 mapper。

### 3.2 模块划分

```
com.certilearn
├── common        公共基础能力（统一响应、全局异常、工具、常量）
├── security      认证与授权
├── exam          考试体系
├── teaching      教学体系
├── product       商品与购物车
├── order         订单、支付、退款
├── learning      课程权益与学习记录
└── system        后台账号与 RBAC
```

### 3.3 为什么是模块化单体

- 当前为单人开发、单一产品，拆微服务会带来分布式事务、链路追踪、部署编排等额外成本。
- 按业务领域分包可在单体内部保持模块边界清晰，后续若需要拆分可平滑迁移。
- 数据库共用，跨模块通过 service 组合，不引入 RPC。

## 4. 前端架构

### 4.1 分段

一个 Vue 工程承载三端，按路由前缀与 `views/` 目录隔离：

| 端 | 路由 | 目录 |
| --- | --- | --- |
| 学员端 | `/student` | `src/views/student` |
| 教学运营后台 | `/teaching` | `src/views/teaching` |
| 平台管理后台 | `/system` | `src/views/system` |

后续如各端构建产物需要独立发布，再通过 Vite 多入口拆分。

### 4.2 技术要点

- 状态管理：Pinia，按模块拆分 store。
- 路由：Vue Router 4，`createWebHistory`，需要 Nginx 配置 history 回退。
- 请求：axios 单实例 + 拦截器，统一解包与错误处理。
- UI：Element Plus，当前全量引入。

## 5. 关键技术决策

| 决策 | 选择 | 理由 |
| --- | --- | --- |
| 仓库组织 | Monorepo 单仓库 | 单人开发、单一产品，降低协作与版本对齐成本 |
| 后端架构 | 模块化单体 | 避免过早引入分布式复杂度 |
| ORM | MyBatis-Plus | 贴合国内业务习惯，CRUD 与分页开箱可用 |
| 前端框架 | Vue 3 + TS | 生态成熟，后台管理组件丰富 |
| 认证方案 | 待定 | 骨架阶段不引入，避免锁死实现 |

## 6. 待补充

- 认证与授权方案（Sa-Token / Spring Security + JWT）
- 文件存储方案（本地 / 对象存储）
- 支付渠道对接方案
- 日志、监控、告警方案

## 7. 变更记录

| 日期 | 变更内容 | 变更人 |
| --- | --- | --- |
| 2026-12-03 | 建立系统架构文档骨架 | - |
