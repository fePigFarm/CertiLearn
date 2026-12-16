# 接口设计

> 文档目的：约定 CertiLearn 前后端接口的通用规范与各业务模块接口清单。
> 适用范围：前端、后端。
> 最后更新：2026-12-09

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

### 2.1 资源路径设计原则

**后端接口按「资源」设计，不按前端页面结构设计。**

前端路由是为了让用户理解页面层级（比如「从年度页点进去看科目」），
后端接口是为多个调用方服务的。**两者目标不同，不应互相约束。**

判定一个资源该不该做成子路径，标准只有两个：

| 判断 | 结论 |
| --- | --- |
| 该资源**脱离父资源就没有意义**，且**永远不会独立查询** | 子路径合理 |
| 该资源本质是独立实体，只是恰好有外键指向父资源 | **用平铺路径 + 筛选参数** |

反例（本项目的实际教训）：

```
原型 T05 的页面路径：/teaching/exam/years/:id/subjects
     ↓ 误以为接口也该这样
接口设计成：/exam/years/{yearId}/subjects
     ↓ 结果
「查某门课被哪些年度开过」这种查询无处安放，只能再开一个接口
```

正解：

```
GET /exam/year-subjects?projectYearId=xxx     ← 从年度下钻
GET /exam/year-subjects?subjectId=xxx         ← 反向查询
```

**一个接口覆盖两种查询方向。** `projectYearId` 只是普通筛选条件，
和 `status`、`keyword` 地位相同，不应成为路径的一部分。

**这条规则的优先级高于原型。** 原型是界面示意图，它的路径描述的是
「用户在哪个页面看到这个东西」，不是「接口该怎么切」。原型有问题时以
接口通用性为准，并同步修正原型与前端注释。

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

### 6.1 管理端考试年度（已实现）

- `GET /api/exam/years`：平铺分页，返回统一响应中的 `{list, total, pageNum, pageSize}`。
  可选筛选：`projectId`、`keyword`（项目名或编码）、`examYear`、
  `enrollmentStatus`、`displayStatus`。项目不存在时返回空页，不当成详情 404。
  按年度降序、ID 降序；`pageSize` 最大 100。
- `GET /api/exam/years/{id}`：详情，含项目名、编码、报名状态标签与 `isMainYear`。
- `POST /api/exam/years`：创建，`data` 为字符串 ID，避免 JavaScript 雪花 ID 精度丢失。
- `PUT /api/exam/years/{id}`：完整表单修改；以路径 ID 为准，请求体中的 ID 被忽略。
- `DELETE /api/exam/years/{id}`：逻辑删除；不存在或已删除返回业务码 404。

新增、修改的必填字段：`projectId`、`examYear`（2000～2100）、
`enrollmentStatus`（`NOT_STARTED` / `IN_PROGRESS` / `FINISHED`）、
`displayStatus`（`ENABLED` / `DISABLED`）。
可选 `description` 最长 500 字符，修改时省略或传 null 均清空。

同项目同年度的有效记录重复返回业务码 409。已删除历史不阻止创建新记录，
已有有效年度科目的记录不能换项目或直接删除。关联项目已删除的历史年度仍可查询，
项目名和编码为 null。`isMainYear` 只是年份数值相等的展示标记，不建立关联约束。

以上错误沿用当前项目约定：HTTP 状态为 200，具体结果由响应体 `code` 表达。
模块尚未接入用户认证与数据权限，不声称已实现越权防护。
当前不提供旧的嵌套年度路由，也不提供单独的全量无分页接口；按项目筛选仍使用分页接口。

## 7. 变更记录

| 日期 | 变更内容 | 变更人 |
| --- | --- | --- |
| 2026-12-03 | 建立接口设计骨架 | - |
| 2026-12-09 | 补充考试年度平铺接口、字段清空及删除重建规则 | - |
