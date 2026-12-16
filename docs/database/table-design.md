# 表结构设计

> 文档目的：逐表描述 CertiLearn 的字段、类型、约束与索引。
> 适用范围：开发、DBA。
> 最后更新：2026-12-03

## 1. 总览

V1.0 共 30 张表，按业务域分 6 个 DDL 脚本，位于 `docs/database/sql/`。

| 脚本 | 业务域 | 表数 | 表清单 |
| --- | --- | --- | --- |
| `01_exam.sql` | 考试体系 | 5 | `exam_project`、`exam_project_year`、`exam_subject`、`exam_year_subject`、`exam_specialty` |
| `02_teaching.sql` | 教学体系 | 7 | `teaching_teacher`、`teaching_course`、`teaching_course_version`、`teaching_course_version_subject`、`teaching_chapter`、`teaching_lesson`、`teaching_video_resource` |
| `03_product.sql` | 商品与购物车 | 4 | `product_product`、`product_item`、`product_cart`、`product_cart_item` |
| `04_order.sql` | 订单与支付 | 6 | `order_main`、`order_item`、`order_item_course`、`order_payment_record`、`order_refund_record`、`order_operation_log` |
| `05_learning.sql` | 学员与学习 | 3 | `learning_student`、`learning_entitlement`、`learning_record` |
| `06_system.sql` | 后台与 RBAC | 5 | `sys_user`、`sys_role`、`sys_permission`、`sys_user_role`、`sys_role_permission` |

ER 图依据：`docs/database/sqlImage/` 下 6 张 mermaid 导出图（考试体系、教学体系、商品购物车、订单支付退款、学习与权益、RBAC）。

## 2. 全局约定

以下约定适用于全部表，各表小节不再重复列出。

| 约定 | 说明 |
| --- | --- |
| 主键 | `id bigint unsigned`，MyBatis-Plus `assign_id` 雪花 ID |
| 时间字段 | `created_at` / `updated_at`，类型 `datetime(3)`，`updated_at` 带 `ON UPDATE` |
| 逻辑删除 | `deleted tinyint`，默认 0 |
| 操作人 | 运营维护类表带 `created_by` / `updated_by`，指向 `sys_user.id` |
| 外键 | **不建物理外键**，关联由应用层保证（见 `database-design.md`） |
| 状态字段 | `varchar(20)`，取值以 `UPPER_SNAKE_CASE` 常量写在字段注释中 |
| 布尔字段 | `tinyint(1)`，0/1 |
| 金额字段 | `decimal(10,2)`，单位元 |
| 索引命名 | `uk_<语义>` / `idx_<语义>` |

## 3. 考试体系

### 3.1 `exam_project` 考试项目

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `name` | varchar(100) | 项目名称，如「一级建造师」 |
| `code` | varchar(50) | 项目编码 |
| `description` | varchar(500) | 项目描述 |
| `main_year` | int | 主推年度（展示语义），如 2026；仅存年份值 |
| `sort` | int | 排序值 |
| `status` | varchar(20) | `ENABLED` / `DISABLED` |

索引：`uk_code(code)`、`idx_status_sort(status, sort)`。

> **`main_year` 是营销 / 展示语义，不是考试语义。**
> 它表示「运营希望用户以为这是哪一年度的内容」，用于决定默认向用户展示哪一年的目录与内容。
> 培训课程内容可能多年复用同一套教材，并不严格对应某个考试年度，因此：
>
> - 不指向 `exam_project_year.id`，只存年份值
> - 与年度记录同年时可以计算展示标记，但不是指向某条记录的外键
> - 年度记录的增删不会自动修改该营销年份，不产生循环引用
> - 培训课程与考试批次解耦，不存在「同年多批次需精确指向」的场景，用关联 ID 属过度设计
>
> **用户实际能学到什么内容，与本字段无关。** 课程内容由课程版本经
> `teaching_course_version_subject` 关联到年度科目后决定。同一个课程版本可同时挂在多个年度的
> 科目下，教材未变时无需复制内容，只增加关联记录 —— 这正是「多年复用同一教材但展示为新年份」的实现方式。
>
> **取值与兜底**：允许为空，不要求数据库必须存在相同年份的年度记录。
> 旧原型里“只能选择已有年度”的限制不作为当前服务端约束；
> C 端缺少对应可见内容时如何展示，留待 C 端实现时确认。

### 3.2 `exam_project_year` 项目考试年度

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `project_id` | bigint unsigned | 所属项目 |
| `exam_year` | int | 考试年度，如 2026 |
| `enrollment_status` | varchar(20) | `NOT_STARTED` / `IN_PROGRESS` / `FINISHED` |
| `description` | varchar(500) | 年度说明 |
| `display_status` | varchar(20) | `ENABLED` / `DISABLED` |
| `active_unique` | tinyint（虚拟生成列） | 未删除为 1，已删除为 NULL；仅用于唯一约束，应用不读写 |

索引：`uk_project_year(project_id, exam_year, active_unique)`、`idx_exam_year`。

同项目同年份只允许一条**未删除**记录。逻辑删除后允许创建新的年度记录，旧记录保留。
MySQL 唯一索引允许多个含 NULL 的键，因此历史记录不占用有效年度；不能简单把
`deleted` 加入唯一键，否则同年份第二次删除仍会冲突。

已有库需单独执行增量迁移，重新执行带 `IF NOT EXISTS` 的建表脚本不会更新旧表。
在 mysql 中先 `USE certilearn;`，再执行：

```sql
SOURCE /Users/faith/workspace/current/CertiLearn/docs/database/sql/migrations/20261209_exam_project_year_active_unique.sql;
```

迁移会隐式提交 DDL，但不改动业务行；脚本支持重复执行。
本地开发库 `certilearn` 已执行过该迁移（2026-12-09），`active_unique` 列与
`uk_project_year(project_id, exam_year, active_unique)` 已生效；其他环境仍需自行执行。

年度有有效 `exam_year_subject` 引用时，禁止换项目和删除，不做静默级联删除。
没有有效引用时可以换项目，仍需通过目标项目存在与年度唯一校验。
`description` 为可清空字段：PUT 中省略或传 null 均清空，其他必填字段须完整提交。

### 3.3 `exam_subject` 考试科目

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `project_id` | bigint unsigned | 所属项目 |
| `name` | varchar(100) | 科目名称 |
| `code` | varchar(50) | 科目编码，项目内唯一 |
| `description` | varchar(500) | 科目描述 |
| `status` | varchar(20) | `ENABLED` / `DISABLED` |

索引：`uk_project_code(project_id, code)`、`idx_project_id`。

> 科目独立管理，不直接归属某个年度；与年度的关系由 `exam_year_subject` 承载。

### 3.4 `exam_year_subject` 年度科目

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `project_year_id` | bigint unsigned | 所属项目考试年度 |
| `subject_id` | bigint unsigned | 关联考试科目 |
| `name_snapshot` | varchar(100) | 当年科目名称快照 |
| `sort` | int | 排序值 |
| `is_specialty` | tinyint(1) | 1=专业科目，0=公共科目 |
| `description` | varchar(500) | 本年度科目说明 |
| `status` | varchar(20) | `ENABLED` / `DISABLED` |

索引：`uk_year_subject(project_year_id, subject_id, active_unique)`、`idx_subject_id`。

> `active_unique` 是虚拟生成列（未删除=1、已删除=NULL），只用于唯一约束，
> 应用不读写。它让「删掉某年度的某门课再加回来」成为可能——原两列唯一索引
> 会让已删除的旧行继续占用组合键。已有库需执行：
> `migrations/20261215_exam_year_subject_active_unique.sql`。

> 保存名称快照，是为了官方调整科目名称时不同年度各自保留当年名称（需求 3.1 规则 5、6）。

> **`is_specialty` 取代了原型的 `is_required`（必考标志）。**
> 原型的 T05 页面有「必考科目」复选框，但职业资格考试的所有科目本来就是必考的
> ——不打算考过就不会买课，这个字段在样例数据里恒为 `true`，从未表达过有效信息。
> 真正需要区分的是**公共科目与专业科目**：一级建造师的管理/法规/经济是公共课，
> 「专业工程管理与实务」是专业课并且还需要继续选专业方向（建筑工程、市政等）。
> 因此把该列改为 `is_specialty`，1 表示专业科目。将来若真出现选考场景，
> 应单独新增字段，不要复用这一列。

### 3.5 `exam_specialty` 专业

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `year_subject_id` | bigint unsigned | 所属年度科目 |
| `name` | varchar(100) | 专业名称 |
| `code` | varchar(50) | 专业编码，同科目内唯一 |
| `status` | varchar(20) | `ENABLED` / `DISABLED` |
| `active_unique` | tinyint（虚拟生成列） | 未删除为 1，已删除为 NULL；仅用于唯一约束，应用不读写 |

索引：`uk_subject_code(year_subject_id, code, active_unique)`、`idx_year_subject_id`。

> **只能挂在「专业科目」下。** 公共科目（建设工程经济、法规）所有考生都要考，
> 不存在选方向的问题。把专业挂到公共课上会产生「建设工程经济 · 建筑工程」
> 这种荒谬组合，而且列表里会误导运营。
>
> 这条规则**数据库表达不了**（要跨表读 `exam_year_subject.is_specialty`），
> 由 Service 校验。前端虽然会过滤下拉候选，但那只是方便，不是校验 ——
> 直接调接口就能绕过。
>
> **专业是业务链的叶子节点。** 课程版本关联的是「年度科目」而非专业，
> 所以没有下游表引用它，删除时不需要引用保护。这与前面几张表不同。
>
> `active_unique` 的加入理由同前：原唯一索引不含 `deleted`，逻辑删除后
> 旧行仍占用组合键，导致「删了再加回来」失败。已有库需执行：
>
> ```sql
> SOURCE docs/database/sql/migrations/20261216_exam_specialty_active_unique.sql;
> ```

## 4. 教学体系

层级：`teaching_course` → `teaching_course_version` → `teaching_chapter` → `teaching_lesson`。

### 4.1 `teaching_teacher` 讲师

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `name` | varchar(50) | 讲师姓名 |
| `cooperation_type` | varchar(20) | `INTERNAL` 自营 / `EXTERNAL` 外部合作 |
| `introduction` | varchar(1000) | 简介 |
| `expertise` | varchar(200) | 擅长领域 |
| `status` | varchar(20) | `ENABLED` / `DISABLED` |

索引：`idx_status`、`idx_name`。

> 讲师是业务档案，不建登录账号（需求 2.3）。

### 4.2 `teaching_course` 课程

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `teacher_id` | bigint unsigned | 负责讲师 |
| `name` | varchar(200) | 课程名称 |
| `source_type` | varchar(20) | `INTERNAL` 自营 / `EXTERNAL` 外部合作 |
| `cooperation_agreement` | varchar(200) | 合作协议引用 |
| `maintenance_responsibility` | varchar(200) | 维护责任 |
| `status` | varchar(20) | `DRAFT` / `PUBLISHED` / `OFFLINE` |
| `description` | varchar(1000) | 课程简介 |

索引：`idx_teacher_id`、`idx_status`、`idx_name`。

> 讲师与课程为一对多：`teacher_id` 直接放在课程上。

### 4.3 `teaching_course_version` 课程版本

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `course_id` | bigint unsigned | 所属课程 |
| `name` | varchar(200) | 版本名称 |
| `description` | varchar(1000) | 版本说明 |
| `status` | varchar(20) | `DRAFT` / `PUBLISHED` / `OFFLINE` |

索引：`idx_course_id`、`idx_status`。

> 版本不关联专业；与年度科目的多对多关系由 4.4 承载。

### 4.4 `teaching_course_version_subject` 课程版本年度科目关联

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `course_version_id` | bigint unsigned | 课程版本 |
| `year_subject_id` | bigint unsigned | 年度科目 |

索引：`uk_version_year_subject(course_version_id, year_subject_id)`、`idx_year_subject_id`。

### 4.5 `teaching_chapter` 章节

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `course_version_id` | bigint unsigned | 所属课程版本 |
| `name` | varchar(200) | 章节名称 |
| `sort` | int | 排序值 |
| `status` | varchar(20) | `ENABLED` / `DISABLED` |

索引：`idx_version_sort(course_version_id, sort)`。

### 4.6 `teaching_lesson` 课时

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `chapter_id` | bigint unsigned | 所属章节 |
| `video_id` | bigint unsigned | 关联视频资源，可空 |
| `name` | varchar(200) | 课时名称 |
| `sort` | int | 排序值 |
| `status` | varchar(20) | `ENABLED` / `DISABLED` |

索引：`idx_chapter_sort(chapter_id, sort)`、`idx_video_id`。

> `video_id` 允许为空，支持先建课时后上传视频。

### 4.7 `teaching_video_resource` 视频资源

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `name` | varchar(200) | 视频名称 |
| `object_key` | varchar(500) | 对象存储标识 |
| `url` | varchar(1000) | 访问地址 |
| `format` | varchar(20) | 格式，如 mp4 / m3u8 |
| `duration` | int | 时长（秒） |
| `size` | bigint | 文件大小（字节） |
| `cover` | varchar(1000) | 封面地址 |
| `width` / `height` | int | 宽高（像素） |
| `status` | varchar(20) | `UPLOADING` / `READY` / `FAILED` |

索引：`idx_status`、`idx_name`。

> 同一视频资源可被多个课时引用（一对多，不做唯一约束）。

## 5. 商品与购物车

### 5.1 `product_product` 商品

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `name` | varchar(200) | 商品名称 |
| `type` | varchar(20) | `SINGLE` 单科 / `BUNDLE` 套餐 |
| `price` | decimal(10,2) | 售价 |
| `sale_status` | varchar(20) | `ON_SALE` / `OFF_SHELF` |
| `sale_start_time` / `sale_end_time` | datetime(3) | 销售起止时间 |
| `description` | varchar(1000) | 商品说明 |
| `detail` | text | 商品详情（富文本） |
| `cover` | varchar(1000) | 封面地址 |
| `entitlement_description` | varchar(1000) | 权益说明 |

索引：`idx_sale_status_time(sale_status, sale_start_time, sale_end_time)`、`idx_name`。

> 商品不直接关联年度科目和专业，实际销售内容以 `product_item` 为准。

### 5.2 `product_item` 商品明细

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `product_id` | bigint unsigned | 所属商品 |
| `course_version_id` | bigint unsigned | 包含的课程版本 |
| `sort` | int | 排序值 |

索引：`uk_product_version(product_id, course_version_id)`、`idx_course_version_id`。

> 商品与课程版本的多对多关联表。

### 5.3 `product_cart` 购物车

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `student_id` | bigint unsigned | 所属学员 |

索引：`uk_student_id(student_id)`。

> **一对一强约束**：`student_id` 建唯一索引，保证「每个学员只拥有一个购物车」（需求 5.8）。
> 本表无 `deleted`，购物车不删除，清空只删明细。

### 5.4 `product_cart_item` 购物车明细

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `cart_id` | bigint unsigned | 所属购物车 |
| `product_id` | bigint unsigned | 商品 |
| `created_at` | datetime(3) | 加入时间 |

索引：`uk_cart_product(cart_id, product_id)`、`idx_product_id`。

## 6. 订单、支付与退款

### 6.1 `order_main` 订单

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `order_no` | varchar(32) | 订单编号 |
| `student_id` | bigint unsigned | 下单学员 |
| `order_amount` | decimal(10,2) | 订单金额 |
| `discount_amount` | decimal(10,2) | 优惠金额 |
| `actual_amount` | decimal(10,2) | 实收金额 |
| `status` | varchar(20) | `PENDING_PAYMENT` / `PAID` / `CLOSED` / `REFUNDED` |
| `paid_at` | datetime(3) | 支付时间 |
| `expired_at` | datetime(3) | 有效期截止 |
| `close_reason` | varchar(200) | 关闭原因 |

索引：`uk_order_no`、`idx_student_created(student_id, created_at)`、`idx_status_expired(status, expired_at)`。

> `idx_status_expired` 服务于「超时未支付自动关闭」的定时扫描。

### 6.2 `order_item` 订单明细

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `order_id` | bigint unsigned | 所属订单 |
| `product_id` | bigint unsigned | 原商品 ID（仅做追溯，不用于渲染） |
| `product_name_snapshot` | varchar(200) | 商品名称快照 |
| `product_type_snapshot` | varchar(20) | 商品类型快照 |
| `price_snapshot` | decimal(10,2) | 商品原价快照 |
| `actual_price` | decimal(10,2) | 成交金额 |

索引：`idx_order_id`、`idx_product_id`。

### 6.3 `order_item_course` 订单课程快照

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `order_item_id` | bigint unsigned | 所属订单明细 |
| `course_version_id` | bigint unsigned | 课程版本 |
| `course_name_snapshot` | varchar(200) | 课程名称快照 |

索引：`uk_item_version(order_item_id, course_version_id)`、`idx_course_version_id`。

> 支付成功后发放权益的依据就是这张表，商品明细后续调整不影响历史订单（需求 5.1、5.2）。

### 6.4 `order_payment_record` 支付记录

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `order_id` | bigint unsigned | 所属订单 |
| `payment_no` | varchar(64) | 支付流水号 |
| `amount` | decimal(10,2) | 支付金额 |
| `channel` | varchar(20) | `MOCK` 模拟支付 |
| `status` | varchar(20) | `PENDING` / `SUCCESS` / `FAILED` |
| `result` | varchar(500) | 处理结果说明 |
| `paid_at` | datetime(3) | 完成时间 |

索引：`uk_payment_no`、`idx_order_id`。

> 一个订单可有多条支付记录，用于记录多次支付尝试。

### 6.5 `order_refund_record` 退款记录

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `order_id` | bigint unsigned | 所属订单 |
| `refund_no` | varchar(64) | 退款单号 |
| `amount` | decimal(10,2) | 退款金额 |
| `status` | varchar(20) | `PENDING` / `SUCCESS` / `FAILED` |
| `reason` | varchar(500) | 退款原因 |

索引：`uk_order_id(order_id)`、`uk_refund_no`。

> **`order_id` 唯一索引** 在数据库层兜住「一个订单最多退款一次」（需求 5.7），不只依赖应用层判断。

### 6.6 `order_operation_log` 订单操作记录

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `order_id` | bigint unsigned | 所属订单 |
| `operator_type` | varchar(20) | `STUDENT` / `ADMIN` / `SYSTEM` |
| `operator_id` | bigint unsigned | 操作人 ID（按类型指向不同表） |
| `operator_name` | varchar(50) | 操作人名称快照 |
| `operation_type` | varchar(30) | `CREATE` / `PAY` / `CLOSE` / `REFUND` |
| `before_status` / `after_status` | varchar(20) | 操作前后状态 |
| `remark` | varchar(500) | 备注 |

索引：`idx_order_created(order_id, created_at)`。

> ER 图中操作人只有一个字符串字段，此处拆成 `operator_type` + `operator_id` + `operator_name`：
> 操作人可能是学员也可能是后台用户，单靠字符串无法关联查询，名称另存快照用于历史展示。

## 7. 学员、课程权益与学习记录

### 7.1 `learning_student` 学员

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `username` | varchar(50) | 登录账号 |
| `password_hash` | varchar(100) | 密码哈希 |
| `nickname` | varchar(50) | 昵称 |
| `name` | varchar(50) | 真实姓名 |
| `phone` | varchar(20) | 手机号 |
| `email` | varchar(100) | 邮箱 |
| `avatar` | varchar(1000) | 头像地址 |
| `status` | varchar(20) | `ENABLED` / `DISABLED` |
| `last_login_at` | datetime(3) | 最近登录时间 |

索引：`uk_username`、`uk_phone`。

> ER 图只有 `id` + `name`，但需求要求学员注册登录，因此补齐账号字段。
> `phone` 建唯一索引，为后续手机号登录预留；若确认不启用手机号登录，可改为普通索引。

### 7.2 `learning_entitlement` 课程权益

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `student_id` | bigint unsigned | 所属学员 |
| `course_version_id` | bigint unsigned | 课程版本 |
| `source_order_id` | bigint unsigned | 来源订单 |
| `status` | varchar(20) | `VALID` 有效 / `REVOKED` 已回收 |
| `granted_at` | datetime(3) | 发放时间 |
| `revoked_at` | datetime(3) | 回收时间 |
| `revoke_reason` | varchar(200) | 回收原因 |

索引：`uk_student_version_order(student_id, course_version_id, source_order_id)`、
`idx_student_status(student_id, status)`、`idx_course_version_id`、`idx_source_order_id`。

> **唯一键为什么带 `source_order_id`**：需求 3.5.1 规则 5 要求「学员通过其他有效订单也拥有同一课程版本时，
> 退款其中一个订单不能影响其他订单产生的权益」。每个订单产生的权益独立成行，退款时
> 按 `source_order_id` 精确回收。若只按「学员 + 课程版本」做唯一键，此规则无法实现。
>
> 权益永久有效，不设到期时间字段（需求 3.5.1 规则 3）。

### 7.3 `learning_record` 学习记录

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `student_id` | bigint unsigned | 所属学员 |
| `lesson_id` | bigint unsigned | 对应课时 |
| `last_position` | int | 最近播放位置（秒） |
| `total_study_duration` | int | 累计学习时长（秒） |
| `is_completed` | tinyint(1) | 是否完成（播放达 90%） |
| `completed_at` | datetime(3) | 完成时间 |
| `last_study_at` | datetime(3) | 最近学习时间 |

索引：`uk_student_lesson(student_id, lesson_id)`、`idx_lesson_id`、
`idx_student_last_study(student_id, last_study_at)`。

> `uk_student_lesson` 对应「同一学员对同一课时只保留一条学习记录」（需求 5.6），
> 增量上报进度时用 `INSERT ... ON DUPLICATE KEY UPDATE` 即可。
> 学习记录不因退款删除，表内无权益字段，能否观看由 `learning_entitlement` 决定。

## 8. 后台账号与 RBAC

### 8.1 `sys_user` 后台用户

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `username` | varchar(50) | 登录账号 |
| `password_hash` | varchar(100) | 密码哈希 |
| `nickname` | varchar(50) | 显示名 |
| `phone` / `email` | varchar | 联系方式 |
| `status` | varchar(20) | `ENABLED` / `DISABLED` |
| `last_login_at` | datetime(3) | 最近登录时间 |

索引：`uk_username`。

> 与 `learning_student` 完全分开，两套账号体系互不影响。

### 8.2 `sys_role` 角色

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `name` | varchar(50) | 角色名称 |
| `code` | varchar(50) | 角色编码，如 `ROLE_ADMIN` |
| `description` | varchar(500) | 角色说明 |
| `status` | varchar(20) | `ENABLED` / `DISABLED` |

索引：`uk_code`。

### 8.3 `sys_permission` 权限

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `parent_id` | bigint unsigned | 父权限，顶级为空 |
| `name` | varchar(50) | 权限名称 |
| `code` | varchar(100) | 权限编码，如 `sys:user:add` |
| `type` | varchar(20) | `MENU` / `BUTTON` / `API` |
| `path` | varchar(200) | 菜单路由或接口路径 |
| `sort` | int | 排序值 |
| `status` | varchar(20) | `ENABLED` / `DISABLED` |

索引：`uk_code`、`idx_parent_sort(parent_id, sort)`。

> `parent_id` 自引用构成权限树，满足菜单层级的展示需求。

### 8.4 `sys_user_role` 用户角色关联

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `user_id` | bigint unsigned | 后台用户 |
| `role_id` | bigint unsigned | 角色 |

索引：`uk_user_role(user_id, role_id)`、`idx_role_id`。

### 8.5 `sys_role_permission` 角色权限关联

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `role_id` | bigint unsigned | 角色 |
| `permission_id` | bigint unsigned | 权限 |

索引：`uk_role_permission(role_id, permission_id)`、`idx_permission_id`。

## 9. 关键唯一约束汇总

| 约束 | 对应表 | 落实的业务规则 |
| --- | --- | --- |
| `uk_student_id` | `product_cart` | 每个学员只有一个购物车 |
| `uk_order_id` | `order_refund_record` | 一个订单最多退款一次 |
| `uk_student_lesson` | `learning_record` | 同一学员同一课时只有一条学习记录 |
| `uk_student_version_order` | `learning_entitlement` | 退款不影响其他订单产生的权益 |
| `uk_code` | `sys_role` / `sys_permission` | 角色编码、权限编码唯一 |
| `uk_order_no` / `uk_payment_no` / `uk_refund_no` | 订单 / 支付 / 退款 | 业务单号唯一 |
| `uk_project_year` | `exam_project_year` | 同一项目同一年度仅一条有效记录，已删除历史可保留多条 |
| `uk_year_subject` | `exam_year_subject` | 同一年度同一门课仅一条有效记录，已删除历史可保留多条 |
| `uk_subject_code` | `exam_specialty` | 同一科目下专业编码仅一条有效记录，已删除历史可保留多条 |

## 10. 已确认决策

### 10.1 学员认证方式（对应原型规格 D06）

**决定：V1.0 只做账号密码登录，第三方绑定与小程序 / App 端间账号关联后置到后续版本。**

影响：

- `learning_student.username` 与 `password_hash` 保持 `NOT NULL`，当前 DDL 无需调整。
- V1.0 不建第三方绑定表（如 `learning_student_oauth`）。
- 登录会话（token / sessionId）不单独建表：无状态 JWT 或 Redis 存储，天然带过期。
- 短信验证码不建表：存 Redis，利用 TTL 自动过期。
- 游客购物车不建表：浏览器本地临时清单，登录后合并到 `product_cart`。
- 收货地址不建表：数字商品无物流。

后续风险（做小程序时需一并处理）：

- 微信登录用户没有 username / password，届时需二选一：放宽两列为可空，或注册时自动生成
  占位账号（如 `wx_<openid 前 8 位>`）并标记来源。
- 多端同人合并需要 `unionid` 级别的唯一标识，需要新增绑定表承载
  `provider` / `openid` / `unionid` / `student_id`。
- 规格 D06 中「游客车合并冲突」「找回密码」「账号注销」等细则仍未定，届时需单独设计。

### 10.2 其他已确认

- `learning_student.phone` 保留唯一索引，作为后续手机号登录的预留；V1.0 不作为登录方式。

## 11. 待确认

- 商品是否需要「划线价 / 原价」字段（当前只有 `price`）
- 视频是否需要多清晰度（当前一个资源一条记录，多清晰度需扩展子表）
- `order_main.status` 是否需要 `PARTIAL_REFUND` 等状态（V1.0 不支持部分退款）
- 是否需要独立的文件表（封面、图片等非视频资源）

## 12. 变更记录

| 日期 | 变更内容 | 变更人 |
| --- | --- | --- |
| 2026-12-03 | 建立表结构设计骨架 | - |
| 2026-12-03 | 依据 6 张 ER 图补齐 30 张表的字段与索引设计 | - |
| 2026-12-03 | 确认 D06 学员认证方案（V1.0 仅账号密码），补充已确认决策章节 | - |
