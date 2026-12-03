-- ============================================================================
-- CertiLearn 04 - 订单、支付与退款（order_）
-- ----------------------------------------------------------------------------
-- 依据：docs/database/sqlImage/mermaid-diagram (5).png
-- 关键约束：
--   1. 订单明细保存商品快照，历史订单不因商品修改而改变
--   2. 订单课程快照保存购买时的课程版本，不受商品明细后续调整影响
--   3. 一个订单最多一条退款记录（order_id 唯一）
--   4. 一个订单可有多条支付记录（记录多次支付尝试）
-- 说明：order 是 MySQL 保留字，统一使用 order_ 前缀
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 订单
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `order_main`
(
    `id`              bigint unsigned NOT NULL COMMENT '订单ID',
    `order_no`        varchar(32)     NOT NULL COMMENT '订单编号，业务唯一',
    `student_id`      bigint unsigned NOT NULL COMMENT '下单学员ID，指向 learning_student.id',
    `order_amount`    decimal(10, 2)  NOT NULL DEFAULT 0.00 COMMENT '订单金额，单位：元',
    `discount_amount` decimal(10, 2)  NOT NULL DEFAULT 0.00 COMMENT '优惠金额，单位：元',
    `actual_amount`   decimal(10, 2)  NOT NULL DEFAULT 0.00 COMMENT '实收金额，单位：元',
    `status`          varchar(20)     NOT NULL DEFAULT 'PENDING_PAYMENT' COMMENT '订单状态：PENDING_PAYMENT-待支付，PAID-已支付，CLOSED-已关闭，REFUNDED-已退款',
    `paid_at`         datetime(3)              DEFAULT NULL COMMENT '支付完成时间',
    `expired_at`      datetime(3)              DEFAULT NULL COMMENT '订单有效期截止时间，超时未支付自动关闭',
    `close_reason`    varchar(200)             DEFAULT NULL COMMENT '关闭原因',
    `created_at`      datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '下单时间',
    `updated_at`      datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_order_no` (`order_no`),
    KEY `idx_student_created` (`student_id`, `created_at`),
    KEY `idx_status_expired` (`status`, `expired_at`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='订单';

-- ----------------------------------------------------------------------------
-- 订单明细
-- 保存下单时的商品信息快照
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `order_item`
(
    `id`                    bigint unsigned NOT NULL COMMENT '订单明细ID',
    `order_id`              bigint unsigned NOT NULL COMMENT '所属订单ID，指向 order_main.id',
    `product_id`            bigint unsigned NOT NULL COMMENT '原商品ID，指向 product_product.id',
    `product_name_snapshot` varchar(200)    NOT NULL COMMENT '商品名称快照',
    `product_type_snapshot` varchar(20)     NOT NULL COMMENT '商品类型快照：SINGLE-单科商品，BUNDLE-套餐商品',
    `price_snapshot`        decimal(10, 2)  NOT NULL DEFAULT 0.00 COMMENT '商品原价快照，单位：元',
    `actual_price`          decimal(10, 2)  NOT NULL DEFAULT 0.00 COMMENT '商品成交金额，单位：元',
    `created_at`            datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_order_id` (`order_id`),
    KEY `idx_product_id` (`product_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='订单明细';

-- ----------------------------------------------------------------------------
-- 订单课程快照
-- 记录下单时商品实际包含的课程版本，用于支付后发放权益
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `order_item_course`
(
    `id`                   bigint unsigned NOT NULL COMMENT '订单课程快照ID',
    `order_item_id`        bigint unsigned NOT NULL COMMENT '所属订单明细ID，指向 order_item.id',
    `course_version_id`    bigint unsigned NOT NULL COMMENT '课程版本ID，指向 teaching_course_version.id',
    `course_name_snapshot` varchar(200)    NOT NULL COMMENT '课程名称快照',
    `created_at`           datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_item_version` (`order_item_id`, `course_version_id`),
    KEY `idx_course_version_id` (`course_version_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='订单课程快照';

-- ----------------------------------------------------------------------------
-- 支付记录
-- V1.0 模拟支付；一个订单可有多条支付记录（多次支付尝试）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `order_payment_record`
(
    `id`         bigint unsigned NOT NULL COMMENT '支付记录ID',
    `order_id`   bigint unsigned NOT NULL COMMENT '所属订单ID，指向 order_main.id',
    `payment_no` varchar(64)     NOT NULL COMMENT '支付流水号，业务唯一',
    `amount`     decimal(10, 2)  NOT NULL DEFAULT 0.00 COMMENT '支付金额，单位：元',
    `channel`    varchar(20)     NOT NULL COMMENT '支付渠道：MOCK-模拟支付',
    `status`     varchar(20)     NOT NULL DEFAULT 'PENDING' COMMENT '支付状态：PENDING-待支付，SUCCESS-成功，FAILED-失败',
    `result`     varchar(500)             DEFAULT NULL COMMENT '支付处理结果说明',
    `paid_at`    datetime(3)              DEFAULT NULL COMMENT '支付完成时间',
    `created_at` datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_payment_no` (`payment_no`),
    KEY `idx_order_id` (`order_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='支付记录';

-- ----------------------------------------------------------------------------
-- 退款记录
-- V1.0 支持模拟退款：一个订单最多退款一次，不支持部分退款
-- order_id 建唯一索引，从数据库层面兜住"一个订单最多一条退款记录"
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `order_refund_record`
(
    `id`         bigint unsigned NOT NULL COMMENT '退款记录ID',
    `order_id`   bigint unsigned NOT NULL COMMENT '所属订单ID，指向 order_main.id',
    `refund_no`  varchar(64)     NOT NULL COMMENT '退款单号，业务唯一',
    `amount`     decimal(10, 2)  NOT NULL DEFAULT 0.00 COMMENT '退款金额，单位：元',
    `status`     varchar(20)     NOT NULL DEFAULT 'PENDING' COMMENT '退款状态：PENDING-退款中，SUCCESS-退款成功，FAILED-退款失败',
    `reason`     varchar(500)             DEFAULT NULL COMMENT '退款原因',
    `created_at` datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '退款申请时间',
    `updated_at` datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_order_id` (`order_id`),
    UNIQUE KEY `uk_refund_no` (`refund_no`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='退款记录';

-- ----------------------------------------------------------------------------
-- 订单操作记录
-- 记录订单状态变化及相关操作，保留交易历史
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `order_operation_log`
(
    `id`             bigint unsigned NOT NULL COMMENT '订单操作记录ID',
    `order_id`       bigint unsigned NOT NULL COMMENT '所属订单ID，指向 order_main.id',
    `operator_type`  varchar(20)     NOT NULL DEFAULT 'SYSTEM' COMMENT '操作人类型：STUDENT-学员，ADMIN-后台用户，SYSTEM-系统',
    `operator_id`    bigint unsigned          DEFAULT NULL COMMENT '操作人ID；operator_type 为 STUDENT 时指向 learning_student.id，为 ADMIN 时指向 sys_user.id',
    `operator_name`  varchar(50)              DEFAULT NULL COMMENT '操作人名称快照',
    `operation_type` varchar(30)     NOT NULL COMMENT '操作类型，如：CREATE-创建，PAY-支付，CLOSE-关闭，REFUND-退款',
    `before_status`  varchar(20)              DEFAULT NULL COMMENT '操作前订单状态',
    `after_status`   varchar(20)              DEFAULT NULL COMMENT '操作后订单状态',
    `remark`         varchar(500)             DEFAULT NULL COMMENT '操作备注',
    `created_at`     datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '操作时间',
    PRIMARY KEY (`id`),
    KEY `idx_order_created` (`order_id`, `created_at`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='订单操作记录';
