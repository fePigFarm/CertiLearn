# 部署配置

本目录存放 CertiLearn 的部署配置模板。**这里的配置是模板，不是开箱即用的生产配置**，
需要按实际服务器环境调整（密码、端口、域名、路径）。

## 目录

| 路径 | 说明 |
| --- | --- |
| `docker/docker-compose.yml` | 本地/测试用 MySQL 8 + Redis 7 编排模板 |
| `docker/backend.Dockerfile` | 后端多阶段构建镜像模板 |
| `docker/frontend.Dockerfile` | 前端多阶段构建 + Nginx 静态托管模板 |
| `nginx/nginx.conf` | Nginx 站点配置模板（静态资源 + `/api` 反代） |

## 本地开发

日常开发只需启动依赖服务（MySQL、Redis），前后端仍在本地跑：

```bash
cd deploy/docker
docker compose up -d
```

然后：

- 后端：`cd backend && mvn spring-boot:run`
- 前端：`cd frontend && pnpm dev`

若本机已有 MySQL / Redis，可不用 docker-compose。

## 镜像构建

```bash
# 在仓库根目录执行
docker build -f deploy/docker/backend.Dockerfile -t certilearn-server:latest .
docker build -f deploy/docker/frontend.Dockerfile -t certilearn-web:latest .
```

前端镜像构建需要 Node 20.19+ / 22.12+（Vite 8 要求）。

## 注意事项

- 模板中的数据库密码、Redis 密码均为占位值，部署前必须替换。
- 生产环境的敏感配置通过环境变量注入，不要写进仓库，详见
  [../docs/deployment/environment-configuration.md](../docs/deployment/environment-configuration.md)。
- 生产部署拓扑与发布流程见
  [../docs/deployment/deployment-architecture.md](../docs/deployment/deployment-architecture.md)。
