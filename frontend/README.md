# certilearn-web

CertiLearn 前端。Vue 3 + TypeScript + Vite + Pinia + Vue Router + Element Plus。

## 运行

```bash
pnpm install
pnpm dev      # 开发，默认 http://localhost:5173
pnpm build    # 类型检查 + 构建，产物在 dist/
pnpm preview  # 预览构建产物
```

## 目录结构

```
src/
├── api/            # HTTP 请求（request.ts 为 axios 实例与拦截器）
├── assets/         # 图片、字体等静态资源
├── components/     # 公共组件
├── layouts/        # 页面布局
├── router/         # 路由
├── stores/         # Pinia 状态管理
├── styles/         # 全局样式
├── utils/          # 工具函数
├── views/
│   ├── student/    # 学员端
│   ├── teaching/   # 教学运营后台
│   └── system/     # 平台管理后台
├── App.vue
└── main.ts
```

学员端、教学运营后台、平台管理后台在同一个 Vue 项目中分区（`views/` 下按端建目录，
路由分别挂载在 `/student`、`/teaching`、`/system`），暂不拆成三个工程。

## 后端接口

开发环境通过 Vite 代理把 `/api` 转发到 `http://localhost:8080`，配置见 `vite.config.ts`。
接口前缀与后端 `server.servlet.context-path` 保持一致。

## 环境变量

| 变量 | 说明 |
| --- | --- |
| `VITE_APP_TITLE` | 页面标题 |
| `VITE_API_BASE_URL` | 接口基础路径，默认 `/api` |

本地私有变量放到 `.env.local`（已被 `.gitignore` 忽略）。

## 约定

- 组件统一使用 `<script setup lang="ts">`。
- 公共组件放 `components/`，页面组件放 `views/<端>/`。
- 接口函数按业务模块放在 `api/` 下，与后端模块名对应。
- Element Plus 当前全量引入；如需优化体积，后续改用 `unplugin-vue-components` 按需引入。
