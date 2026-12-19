package com.certilearn.common.audit;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import org.apache.ibatis.reflection.MetaObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * MyBatis-Plus 的自动填充处理器。
 *
 * <h3>它负责什么</h3>
 * <p>在使用 {@code BaseMapper} 的 {@code insert} / {@code updateById} 时，
 * 自动把当前登录用户写入 {@code createdBy} / {@code updatedBy}。</p>
 *
 * <h3>生效的前提条件</h3>
 * <p><b>实体字段必须标注解</b>，否则本处理器不会被触发：</p>
 * <pre>{@code
 * @TableField(fill = FieldFill.INSERT)
 * private Long createdBy;
 *
 * @TableField(fill = FieldFill.INSERT_UPDATE)
 * private Long updatedBy;
 * }</pre>
 *
 * <p>{@code INSERT} 表示只在插入时填，{@code INSERT_UPDATE} 表示插入和更新都填。</p>
 *
 * <h3>它管不到什么</h3>
 * <p><b>手写 SQL 完全不受本类管辖</b>——无论是 XML 还是 {@code @Insert} 注解，
 * MyBatis-Plus 都不会调用本处理器。手写 SQL 的审计字段由
 * {@link AuditParamInterceptor} 处理。</p>
 *
 * <h3>为什么用 strictInsertFill 而不是 setFieldValByName</h3>
 * <p>{@code strictInsertFill} 会检查字段是否已标注对应的 {@code fill} 策略，
 * 没标注就跳过。而 {@code setFieldValByName} 是无条件赋值，
 * 会给没有该字段的实体报错（如关联表的结果对象）。</p>
 *
 * <h3>为什么取不到用户时跳过而不是抛异常</h3>
 * <p>定时任务、初始化脚本、单元测试都没有登录态。抛异常会让这些场景无法写库，
 * 而留 {@code null} 只是少了一列审计信息，不影响业务。</p>
 */
@Component
public class AuditMetaObjectHandler implements MetaObjectHandler {

    private static final Logger log = LoggerFactory.getLogger(AuditMetaObjectHandler.class);

    /** 创建人字段名 */
    private static final String FIELD_CREATED_BY = "createdBy";

    /** 更新人字段名 */
    private static final String FIELD_UPDATED_BY = "updatedBy";

    @Override
    public void insertFill(MetaObject metaObject) {
        Long userId = CurrentUserHolder.getUserId();
        if (userId == null) {
            // 未登录（定时任务、测试、初始化），跳过填充
            log.debug("插入时无登录用户，跳过审计字段填充");
            return;
        }

        // strictInsertFill 只在字段标注了 FieldFill.INSERT / INSERT_UPDATE 时才赋值
        this.strictInsertFill(metaObject, FIELD_CREATED_BY, Long.class, userId);
        this.strictInsertFill(metaObject, FIELD_UPDATED_BY, Long.class, userId);
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        Long userId = CurrentUserHolder.getUserId();
        if (userId == null) {
            log.debug("更新时无登录用户，跳过审计字段填充");
            return;
        }

        // 更新时只动 updatedBy，createdBy 应该保持原值
        this.strictUpdateFill(metaObject, FIELD_UPDATED_BY, Long.class, userId);
    }
}
