# certilearn-web 镜像构建
# 在仓库根目录执行：
#   docker build -f deploy/docker/frontend.Dockerfile -t certilearn-web:latest .
FROM node:22-alpine AS build
WORKDIR /build

RUN corepack enable

# 先复制依赖清单安装，利用层缓存。
# lockfile 必须存在且与 package.json 一致，否则这里直接失败（--frozen-lockfile）。
# 不做 `|| pnpm install` 回退：那会在 lockfile 不同步时静默重装并改写 lockfile，
# 导致镜像里的依赖与提交记录不一致，问题很难发现。
COPY frontend/package.json frontend/pnpm-lock.yaml ./
RUN pnpm install --frozen-lockfile

# 复制前端源码。
# .dockerignore 已排除 node_modules 与 dist，不会覆盖上一步的安装结果，
# 也避免把宿主机平台（如 darwin/arm64）的原生依赖带进 linux/amd64 镜像。
COPY frontend/ ./
RUN pnpm build

# 运行阶段：只需 Nginx + 静态文件
FROM nginx:1.27-alpine

# 站点配置，其中 /api/ 反代到 http://certilearn-server:8080，
# 该主机名需与 compose 里的服务名一致
COPY deploy/nginx/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /build/dist /usr/share/nginx/html

EXPOSE 80
# 未写 CMD：沿用 nginx 官方镜像的 CMD ["nginx", "-g", "daemon off;"]
