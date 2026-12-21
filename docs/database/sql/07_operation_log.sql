-- ============================================================================
-- CertiLearn 07 - 操作日志（sys_operation_log）
-- ----------------------------------------------------------------------------
-- 定位：记录「谁在什么时候对什么做了什么，结果如何」。
-- 与运行日志（logs/*.log）的区别：
--   运行日志 → 文件，技术细节，30 天滚动删除，开发/运维看
--   操作日志 → 本表，业务事实，长期保留，运营/审计看
--
-- 与 order_operation_log 的区别：
--   order_operation_log 是订单专属的状态机历史（CREATE/PAY/CLOSE/REFUND）
--   本表是全局通用的操作审计，任何模块都能写
--
-- 写入方式：AOP 切面 + 自定义注解，异步落库，不阻塞主流程。
--
-- 可重复执行：CREATE TABLE IF NOT EXISTS，新库旧库都能直接跑。
-- ============================================================================

CREATE TABLE IF NOT EXISTS `sys_operation_log`
(
    `id`             bigint unsigned NOT NULL COMMENT '操作日志ID',
    -- 关联运行日志。拿着这个值去 logs 目录 grep，能看到本次操作的完整执行过程
    `trace_id`       varchar(64)              DEFAULT NULL COMMENT '链路追踪ID，对应 logs 中的 traceId',
    -- 操作人。未登录请求（如登录失败）时为空
    `user_id`        bigint unsigned          DEFAULT NULL COMMENT '操作人ID，指向 sys_user.id',
    -- 快照：用户改名或删号后，历史日志仍要能显示当时是谁操作的
    `username`       varchar(50)              DEFAULT NULL COMMENT '操作人账号快照',
    `module`         varchar(50)     NOT NULL COMMENT '所属模块，如 exam / system / order',
    `operation`      varchar(100)    NOT NULL COMMENT '操作描述，如：新增考试项目',
    `operation_type` varchar(20)     NOT NULL COMMENT '操作类型：CREATE/UPDATE/DELETE/GRANT/LOGIN/LOGOUT/EXPORT',
    -- 操作对象。用类型 + ID 两个字段，而不是拼成一个字符串，才能按对象反查全部历史
    `target_type`    varchar(50)              DEFAULT NULL COMMENT '对象类型，如 exam_project',
    -- 雪花ID是19位Long，超过int范围，用字符串存避免前端精度丢失
    `target_id`      varchar(64)              DEFAULT NULL COMMENT '对象ID',
    -- 请求上下文。出问题时能还原「从哪个入口进来的」
    `http_method`    varchar(10)              DEFAULT NULL COMMENT 'HTTP方法：GET/POST/PUT/DELETE',
    `request_uri`    varchar(500)             DEFAULT NULL COMMENT '请求路径',
    -- 参数快照。必须脱敏后存储：密码、token、验证码一律不落
    `request_params` text COMMENT '请求参数快照（已脱敏）',
    `result`         varchar(20)     NOT NULL DEFAULT 'SUCCESS' COMMENT '执行结果：SUCCESS-成功，FAIL-失败',
    `error_msg`      varchar(1000)            DEFAULT NULL COMMENT '失败原因',
    `ip`             varchar(64)              DEFAULT NULL COMMENT '客户端IP',
    `user_agent`     varchar(500)             DEFAULT NULL COMMENT '浏览器UA，用于区分操作端',
    `cost_ms`        int                      DEFAULT NULL COMMENT '方法执行耗时，单位：毫秒',
    `created_at`     datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '操作时间',
    PRIMARY KEY (`id`),
    -- 「查某个人的操作历史」是最常见的查询：按人 + 时间倒序翻页
    KEY `idx_user_created` (`user_id`, `created_at`),
    -- 「最近发生了什么」：不带人筛选时走这个
    KEY `idx_created_at` (`created_at`),
    -- 「考试模块最近的操作」
    KEY `idx_module_created` (`module`, `created_at`),
    -- 「这条日志对应哪次请求的完整执行过程」
    KEY `idx_trace_id` (`trace_id`),
    -- 「这条数据被谁改过」：按对象反查
    KEY `idx_target` (`target_type`, `target_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='操作日志';

-- ----------------------------------------------------------------------------
-- 设计说明
-- ----------------------------------------------------------------------------
-- 1. 没有 updated_at / deleted / updated_by
--    操作日志是追加型（append-only）数据：写进去就不改、不删。
--    审计表如果允许修改，就失去了作为证据的价值。
--
-- 2. 没有外键，user_id 也不做级联
--    用户被删除后，历史日志必须保留。加了外键反而会阻止删用户或连带删日志。
--    username 存快照就是为了这个场景。
--
-- 3. request_params 用 text 而不是 json 类型
--    MySQL 的 json 类型会校验格式，参数里有特殊字符时可能写入失败。
--    操作日志「宁可不完整也不能丢」，所以用 text 宽容存储。
--    需要按参数内容检索时再考虑加 json 列或全文索引。
--
-- 4. 为什么 trace_id 单独建索引
--    从操作日志跳到运行日志排查问题，是这个表最核心的价值之一。
-- ============================================================================
