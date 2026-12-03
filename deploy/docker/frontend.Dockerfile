# ---------------------------------------------------------------------------
# certilearn-web 镜像构建模板
# 在仓库根目录执行：
#   docker build -f deploy/docker/frontend.Dockerfile -t certilearn-web:latest .
# ---------------------------------------------------------------------------
FROM node:22-alpine AS build
WORKDIR /build

RUN corepack enable

COPY frontend/package.json frontend/pnpm-lock.yaml* ./
RUN pnpm install --frozen-lockfile || pnpm install

COPY frontend/ ./
RUN pnpm build

# ---------------------------------------------------------------------------
FROM nginx:1.27-alpine
COPY deploy/nginx/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /build/dist /usr/share/nginx/html

EXPOSE 80
