# 技术选型

> 文档目的：记录 CertiLearn 的技术栈、版本与选型理由。
> 适用范围：开发。
> 最后更新：2026-12-03

## 1. 后端

| 技术 | 版本 | 用途 | 说明 |
| --- | --- | --- | --- |
| Java | 21 | 运行时 | LTS，Spring Boot 3.5 的最低推荐基线 |
| Spring Boot | 3.5.16 | 应用框架 | 3.x 最新维护线，生态成熟 |
| Spring MVC | 随 Boot | Web 层 | 单体应用，无需 WebFlux |
| MyBatis-Plus | 3.5.19 | ORM | CRUD、分页、逻辑删除、雪花 ID |
| mybatis-plus-jsqlparser | 3.5.19 | 分页插件依赖 | 3.5.9+ 拆包，需显式引入 |
| MySQL Connector/J | 随 Boot 管理 | JDBC 驱动 | 当前由 Boot 管理为 9.7.0 |
| Redis（Lettuce） | 随 Boot | 缓存 / 会话 | 骨架阶段已引入依赖 |
| Lombok | 随 Boot 管理 | 减少样板代码 | 仅编译期 |
| springdoc-openapi | 2.10.1 | 接口文档 | Swagger UI |
| Maven | 3.9+ | 构建 | 单模块工程，暂不做多 module 拆分 |

## 2. 前端

| 技术 | 版本 | 用途 | 说明 |
| --- | --- | --- | --- |
| Vue | 3.5.x | 框架 | Composition API + `<script setup>` |
| TypeScript | 5.9.x | 类型 | 与 vue-tsc 3.x 配套 |
| Vite | 8.x | 构建 | 要求 Node 20.19+ / 22.12+ |
| Pinia | 4.x | 状态管理 | Vue 官方推荐 |
| Vue Router | 4.x | 路由 | history 模式 |
| Element Plus | 2.14.x | UI 组件库 | 当前全量引入 |
| axios | 1.22.x | HTTP | 单实例 + 拦截器 |
| vue-tsc | 3.x | 类型检查 | 构建前执行 |

注意：`vue-router` 最新 dist-tag 为 5.x（配合 Vue Router 5 / Pinia 4 的新架构），
本项目仍锁定 4.6.x 稳定线，升级前需单独评估。

## 3. 数据库与中间件

| 技术 | 版本 | 用途 |
| --- | --- | --- |
| MySQL | 8.x | 主数据库 |
| Redis | 7.x | 缓存、分布式锁、会话（按需） |

## 4. 部署与工具

| 技术 | 用途 |
| --- | --- |
| Docker / docker-compose | 本地依赖服务与镜像构建 |
| Nginx | 静态资源托管 + `/api` 反向代理 |
| Git | 版本管理，Monorepo 单仓库 |

## 5. 明确不引入的技术（现阶段）

| 技术 | 原因 |
| --- | --- |
| 微服务 / Spring Cloud | 单人开发、单一产品，模块化单体足够 |
| 消息队列 | 当前无异步解耦场景 |
| Elasticsearch | 课程量级不足以支撑引入成本 |
| 多 module Maven 拆分 | 单应用即可，避免过早复杂化 |
| SSR / Nuxt | 后台管理为主，SEO 需求未确认 |

## 6. 变更记录

| 日期 | 变更内容 | 变更人 |
| --- | --- | --- |
| 2026-12-03 | 建立技术选型基线 | - |
