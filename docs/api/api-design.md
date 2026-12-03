# 接口设计

> 文档目的：约定 CertiLearn 前后端接口的通用规范与各业务模块接口清单。
> 适用范围：前端、后端。
> 最后更新：2026-12-03

## 1. 基础约定

| 项目 | 约定 |
| --- | --- |
| 基础路径 | 后端 `server.servlet.context-path: /api` |
| 开发代理 | 前端 Vite 把 `/api` 代理到 `http://localhost:8080` |
| 传输格式 | JSON，`Content-Type: application/json;charset=utf-8` |
| 认证方式 | 待定（令牌放在请求头，具体方案确认后补充） |
| 时间格式 | `yyyy-MM-dd HH:mm:ss` |
| 接口文档 | springdoc-openapi，开发环境 `/api/swagger-ui.html` |

## 2. 路径规划

按业务模块划分一级路径，与后端 Java 包名一致：

| 模块 | 路径前缀 | 说明 |
| --- | --- | --- |
| 认证 | `/api/auth` | 登录、登出、刷新令牌 |
| 考试体系 | `/api/exam` | 考试项目、科目、考期 |
| 教学体系 | `/api/teaching` | 课程、章节、课件 |
| 商品 | `/api/product` | 商品、购物车 |
| 订单 | `/api/order` | 订单、支付、退款 |
| 学习 | `/api/learning` | 权益、学习记录 |
| 系统 | `/api/system` | 后台账号、角色、权限 |

## 3. 统一响应结构

后端在 `common` 模块提供统一响应封装，约定字段：

```json
{
  "code": 200,
  "message": "success",
  "data": {}
}
```

| 字段 | 说明 |
| --- | --- |
| `code` | 业务状态码，200 表示成功 |
| `message` | 提示信息 |
| `data` | 业务数据，可为对象、数组或 null |

前端 `src/api/request.ts` 的响应拦截器据此解包 `data`。

## 4. 分页约定

请求参数：

| 参数 | 类型 | 默认 | 说明 |
| --- | --- | --- | --- |
| `pageNum` | number | 1 | 页码，从 1 开始 |
| `pageSize` | number | 10 | 每页条数，最大 100 |

响应数据：

```json
{
  "list": [],
  "total": 0,
  "pageNum": 1,
  "pageSize": 10
}
```

## 5. 错误码规划

| 区间 | 含义 |
| --- | --- |
| 200 | 成功 |
| 400 | 参数校验失败 |
| 401 | 未登录或令牌失效 |
| 403 | 无权限 |
| 404 | 资源不存在 |
| 409 | 业务冲突（如重复下单） |
| 500 | 服务端异常 |

业务错误码在 `common` 模块统一维护，按模块分配号段，具体号段待补充。

## 6. 接口清单

| 模块 | 接口 | 方法 | 路径 | 状态 |
| --- | --- | --- | --- | --- |
| 通用 | 健康检查 | GET | `/api/health` | 待实现 |
| 认证 | 登录 | POST | `/api/auth/login` | 待实现 |
| 考试体系 | 考试项目列表 | GET | `/api/exam/projects` | 待实现 |
| 教学体系 | 课程列表 | GET | `/api/teaching/courses` | 待实现 |
| 商品 | 商品列表 | GET | `/api/product/products` | 待实现 |
| 订单 | 创建订单 | POST | `/api/order/orders` | 待实现 |
| 学习 | 我的课程 | GET | `/api/learning/entitlements` | 待实现 |
| 系统 | 后台账号列表 | GET | `/api/system/users` | 待实现 |

接口细节在实现时补充到对应小节，或直接以 OpenAPI 注解为准。

## 7. 变更记录

| 日期 | 变更内容 | 变更人 |
| --- | --- | --- |
| 2026-12-03 | 建立接口设计骨架 | - |
