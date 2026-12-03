-- ============================================================================
-- CertiLearn 03 - 商品与购物车（product_）
-- ----------------------------------------------------------------------------
-- 依据：docs/database/sqlImage/mermaid-diagram (4).png
-- 商品与课程版本多对多，通过 product_item 建立关联
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 商品
-- 类型：单科商品（通常含 1 个课程版本）/ 套餐商品（含多个课程版本）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `product_product`
(
    `id`                      bigint unsigned NOT NULL COMMENT '商品ID',
    `name`                    varchar(200)    NOT NULL COMMENT '商品名称',
    `type`                    varchar(20)     NOT NULL COMMENT '商品类型：SINGLE-单科商品，BUNDLE-套餐商品',
    `price`                   decimal(10, 2)  NOT NULL DEFAULT 0.00 COMMENT '商品售价，单位：元',
    `sale_status`             varchar(20)     NOT NULL DEFAULT 'OFF_SHELF' COMMENT '销售状态：ON_SALE-销售中，OFF_SHELF-已下架',
    `sale_start_time`         datetime(3)              DEFAULT NULL COMMENT '开始销售时间',
    `sale_end_time`           datetime(3)              DEFAULT NULL COMMENT '结束销售时间',
    `description`             varchar(1000)            DEFAULT NULL COMMENT '商品说明，用于列表展示',
    `detail`                  text                     DEFAULT NULL COMMENT '商品详情，富文本',
    `cover`                   varchar(1000)            DEFAULT NULL COMMENT '商品封面地址',
    `entitlement_description` varchar(1000)            DEFAULT NULL COMMENT '权益说明，告知购买后可获得的观看资格',
    `created_by`              bigint unsigned          DEFAULT NULL COMMENT '创建人，指向 sys_user.id',
    `updated_by`              bigint unsigned          DEFAULT NULL COMMENT '更新人，指向 sys_user.id',
    `created_at`              datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `updated_at`              datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    `deleted`                 tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    KEY `idx_sale_status_time` (`sale_status`, `sale_start_time`, `sale_end_time`),
    KEY `idx_name` (`name`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='商品';

-- ----------------------------------------------------------------------------
-- 商品明细
-- 商品与课程版本的关联，决定购买该商品后获得哪些课程版本权益
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `product_item`
(
    `id`                bigint unsigned NOT NULL COMMENT '商品明细ID',
    `product_id`        bigint unsigned NOT NULL COMMENT '所属商品ID，指向 product_product.id',
    `course_version_id` bigint unsigned NOT NULL COMMENT '包含的课程版本ID，指向 teaching_course_version.id',
    `sort`              int             NOT NULL DEFAULT 0 COMMENT '明细排序，越小越靠前',
    `created_by`        bigint unsigned          DEFAULT NULL COMMENT '创建人，指向 sys_user.id',
    `updated_by`        bigint unsigned          DEFAULT NULL COMMENT '更新人，指向 sys_user.id',
    `created_at`        datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `updated_at`        datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    `deleted`           tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_product_version` (`product_id`, `course_version_id`),
    KEY `idx_course_version_id` (`course_version_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='商品明细';

-- ----------------------------------------------------------------------------
-- 购物车
-- 每个学员严格拥有一个购物车（student_id 唯一）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `product_cart`
(
    `id`         bigint unsigned NOT NULL COMMENT '购物车ID',
    `student_id` bigint unsigned NOT NULL COMMENT '所属学员ID，指向 learning_student.id',
    `created_at` datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `updated_at` datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_student_id` (`student_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='购物车';

-- ----------------------------------------------------------------------------
-- 购物车明细
-- 一个购物车可包含多个商品；同一购物车内同一商品只保留一条
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `product_cart_item`
(
    `id`         bigint unsigned NOT NULL COMMENT '购物车明细ID',
    `cart_id`    bigint unsigned NOT NULL COMMENT '所属购物车ID，指向 product_cart.id',
    `product_id` bigint unsigned NOT NULL COMMENT '商品ID，指向 product_product.id',
    `created_at` datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '加入购物车时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_cart_product` (`cart_id`, `product_id`),
    KEY `idx_product_id` (`product_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='购物车明细';
