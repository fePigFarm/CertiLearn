# 数据库设计

> 文档目的：描述 CertiLearn 数据库的总体设计原则、库表划分与演进策略。
> 适用范围：开发、DBA。
> 最后更新：2026-12-03

## 1. 基本信息

| 项目 | 取值 |
| --- | --- |
| 数据库 | MySQL 8.x |
| 字符集 | `utf8mb4` |
| 排序规则 | `utf8mb4_0900_ai_ci` |
| 存储引擎 | InnoDB |
| 时区 | Asia/Shanghai（应用侧统一 GMT+8） |
| ORM | MyBatis-Plus |

## 2. 表划分

数据库按业务域划分表前缀，与后端模块一一对应：

| 业务域 | 表前缀 | 对应后端模块 |
| --- | --- | --- |
| 考试体系 | `exam_` | `exam` |
| 教学体系 | `teaching_` | `teaching` |
| 商品与购物车 | `product_` | `product` |
| 订单与支付 | `order_` | `order` |
| 课程权益与学习 | `learning_` | `learning` |
| 后台账号与 RBAC | `sys_` | `system` |

具体表清单与字段设计见 [table-design.md](table-design.md)，命名规则见
[table-naming.md](table-naming.md)。

## 3. 通用字段约定

除纯关联表外，业务表统一包含以下字段：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `bigint unsigned` | 主键，MyBatis-Plus `assign_id` 雪花 ID |
| `created_at` | `datetime(3)` | 创建时间 |
| `updated_at` | `datetime(3)` | 更新时间 |
| `created_by` | `bigint unsigned` | 创建人（后台表使用） |
| `updated_by` | `bigint unsigned` | 更新人（后台表使用） |
| `deleted` | `tinyint` | 逻辑删除标记，0 未删除，1 已删除 |

说明：

- MyBatis-Plus 全局配置 `logic-delete-field: deleted`，业务代码使用 `removeById` 即逻辑删除。
- 金额统一使用 `decimal(10,2)`，单位为元；如需更高精度改为 `decimal(12,2)`。
- 不使用数据库外键约束，关联关系由应用层保证。

## 4. 索引约定

- 主键统一 `id`。
- 业务唯一键建唯一索引，命名 `uk_<字段>`。
- 常用查询条件建普通索引，命名 `idx_<字段>`。
- 多列索引按区分度从高到低排列。

## 5. 数据演进

- DDL 变更脚本放在 `sql/` 目录，按 `yyyyMMdd_描述.sql` 命名，只追加不修改历史脚本。
- 表结构变更需同步更新 [table-design.md](table-design.md)。

## 6. 待补充

- 各业务域的表清单与字段（见 table-design.md）
- 初始化脚本（建库、基础数据）
- 数据量预估与分表策略（当前阶段不分区、不分表）

## 7. 变更记录

| 日期 | 变更内容 | 变更人 |
| --- | --- | --- |
| 2026-12-03 | 建立数据库设计骨架 | - |
