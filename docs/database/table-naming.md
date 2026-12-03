# 表命名规范

> 文档目的：统一 CertiLearn 数据库对象命名，避免同义不同名。
> 适用范围：开发、DBA。
> 最后更新：2026-12-03

## 1. 基本规则

- 全部小写，单词之间用下划线分隔（`snake_case`）。
- 表名、字段名不使用 MySQL 保留字。
- 表名使用单数形式，例如 `exam_project` 而不是 `exam_projects`。
- 长度控制：表名不超过 40 个字符，字段名不超过 30 个字符。

## 2. 表名前缀

| 业务域 | 前缀 | 示例 |
| --- | --- | --- |
| 考试体系 | `exam_` | `exam_project`、`exam_subject` |
| 教学体系 | `teaching_` | `teaching_course`、`teaching_chapter` |
| 商品与购物车 | `product_` | `product_spu`、`product_cart_item` |
| 订单与支付 | `order_` | `order_main`、`order_payment` |
| 课程权益与学习 | `learning_` | `learning_entitlement`、`learning_record` |
| 后台账号与 RBAC | `sys_` | `sys_user`、`sys_role`、`sys_permission` |
| 关联表 | `<主表>_<从表>` | `exam_subject_course` |

说明：`order` 是 MySQL 保留字，订单主表使用 `order_main`，不使用 `order`。

## 3. 字段命名

| 类别 | 规则 | 示例 |
| --- | --- | --- |
| 主键 | `id` | `id` |
| 关联字段 | `<关联表名去前缀>_id` | `course_id`、`user_id` |
| 布尔类 | `is_` 前缀 | `is_enabled`、`is_default` |
| 时间类 | `_at` 后缀 | `created_at`、`published_at` |
| 状态类 | `status` | `status` |
| 金额类 | `_amount` 后缀 | `total_amount`、`paid_amount` |

## 4. 索引命名

| 类型 | 规则 | 示例 |
| --- | --- | --- |
| 主键 | `PRIMARY` | `PRIMARY` |
| 唯一索引 | `uk_<字段>` | `uk_code` |
| 普通索引 | `idx_<字段>` | `idx_status` |
| 多列 | `idx_<字段1>_<字段2>` | `idx_user_id_status` |

## 5. 枚举取值

- 业务状态字段使用 `tinyint` 存储枚举值，配合后端 `enums` 包中的枚举类。
- 枚举值从 `1` 开始，`0` 保留给「未知 / 未设置」。
- 枚举含义在 [table-design.md](table-design.md) 对应表的字段说明中列出。

## 6. 变更记录

| 日期 | 变更内容 | 变更人 |
| --- | --- | --- |
| 2026-12-03 | 建立命名规范 | - |
