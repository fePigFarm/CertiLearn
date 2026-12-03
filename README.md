# CertiLearn

职业资格考试在线培训平台。

单仓库（Monorepo）组织：Spring Boot 后端 + Vue 3 前端 + 技术文档 + 部署配置。

## 命名对照

| 用途 | 名称 |
| --- | --- |
| 项目名称 | CertiLearn |
| Git 仓库 | certilearn |
| 后端项目 | certilearn-server |
| 前端项目 | certilearn-web |
| 技术文档目录 | docs |
| 后端 Maven Artifact | certilearn-server |
| 前端 npm 项目名 | certilearn-web |

## 目录结构

```
certilearn/
├── backend/                 # Spring Boot 后端（Java 21 + Spring Boot 3.5 + MyBatis-Plus）
├── frontend/                # Vue 3 前端（TypeScript + Vite + Pinia + Element Plus）
├── docs/                    # 项目技术文档
│   ├── requirements/        # 需求文档
│   ├── business/            # 业务分析、业务对象、ER 图
│   ├── database/            # 数据库设计
│   ├── api/                 # 接口文档
│   ├── architecture/        # 系统架构设计
│   └── deployment/          # 部署文档
├── deploy/                  # 部署配置模板
│   ├── docker/
│   └── nginx/
├── scripts/                 # 项目脚本
└── README.md
```

组织原则：

- `backend`：后端代码独立管理，独立安装依赖、构建、运行。
- `frontend`：前端代码独立管理，独立安装依赖、构建、运行。
- `docs`：整个项目共用的技术文档，与代码一起纳入 Git 版本管理。
- `deploy`：整个项目的部署配置模板。

## 技术栈

| 区域 | 技术 |
| --- | --- |
| 后端 | Java 21、Spring Boot 3.5、MyBatis-Plus、MySQL、Redis、Lombok、springdoc-openapi |
| 前端 | Vue 3、TypeScript、Vite、Pinia、Vue Router、Element Plus、axios |
| 部署 | Docker、docker-compose、Nginx |

## 开发环境要求

- JDK 21（本机若默认是其他版本，编译时显式指定 `JAVA_HOME`）
- Maven 3.9+
- Node.js 20.19+ 或 22.12+（Vite 8 要求）
- pnpm 8+
- MySQL 8.x
- Redis 7.x（可选，骨架阶段未强依赖）

## 快速开始

### 后端

```bash
cd backend
mvn spring-boot:run
```

默认端口 `8080`，接口统一前缀 `/api`。数据源等配置见
[application-dev.yml](backend/src/main/resources/application-dev.yml)，本地私有配置请放到
`application-local.yml`（已被 `.gitignore` 忽略）或通过环境变量覆盖。

### 前端

```bash
cd frontend
pnpm install
pnpm dev
```

默认端口 `5173`，开发环境通过 Vite 代理把 `/api` 转发到 `http://localhost:8080`。

### 本地依赖服务（MySQL / Redis）

`deploy/docker/docker-compose.yml` 提供了 MySQL 与 Redis 的模板配置，可按需启动。
也可使用本机已安装的 MySQL / Redis。

## 文档索引

| 文档 | 说明 |
| --- | --- |
| [docs/requirements/product-requirements.md](docs/requirements/product-requirements.md) | 产品需求 |
| [docs/business/business-overview.md](docs/business/business-overview.md) | 业务总览 |
| [docs/business/business-objects.md](docs/business/business-objects.md) | 业务对象 |
| [docs/business/er-diagrams.md](docs/business/er-diagrams.md) | ER 图 |
| [docs/database/database-design.md](docs/database/database-design.md) | 数据库设计 |
| [docs/database/table-design.md](docs/database/table-design.md) | 表结构设计 |
| [docs/database/table-naming.md](docs/database/table-naming.md) | 表命名规范 |
| [docs/api/api-design.md](docs/api/api-design.md) | 接口设计 |
| [docs/architecture/system-architecture.md](docs/architecture/system-architecture.md) | 系统架构 |
| [docs/architecture/technology-stack.md](docs/architecture/technology-stack.md) | 技术选型 |
| [docs/deployment/deployment-architecture.md](docs/deployment/deployment-architecture.md) | 部署架构 |
| [docs/deployment/environment-configuration.md](docs/deployment/environment-configuration.md) | 环境配置 |

## 业务域划分

后端按业务领域分包（模块化单体，不拆微服务）：

| 模块 | 说明 |
| --- | --- |
| `exam` | 考试体系（考试项目、科目、考期等） |
| `teaching` | 教学体系（课程、章节、课件、讲义） |
| `product` | 商品与购物车 |
| `order` | 订单、支付、退款 |
| `learning` | 课程权益与学习记录 |
| `system` | 后台账号与 RBAC |
| `security` | 认证与授权 |
| `common` | 跨业务复用的基础能力 |

## 许可

[MIT](LICENSE)
