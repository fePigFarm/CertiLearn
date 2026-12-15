package com.certilearn.exam.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 考试项目新增 / 修改的请求参数。
 *
 * <p>新增与修改共用一个 DTO，靠 {@code id} 是否为 null 区分：</p>
 * <ul>
 *   <li>{@code id == null} → 新增，Service 忽略 {@code id} 走插入</li>
 *   <li>{@code id != null} → 修改，Service 走按主键更新</li>
 * </ul>
 *
 * <p>为什么不用两个 DTO：两者字段完全一致，拆开只会增加重复代码与转换逻辑。
 * 若将来修改场景出现"某些字段不允许改"的规则（如 {@code code} 创建后不可变），
 * 届时再拆分，或用分组校验（{@code @Validated} + validation groups）区分。</p>
 *
 * <p>关于校验注解：{@code message} 里写的是给最终用户看的提示，
 * 会被 {@code GlobalExceptionHandler} 取出并拼成 "字段名: 提示" 返回前端。</p>
 */
@Data
public class ExamProjectSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键。新增时必须为 null，修改时必填。
     *
     * <p>这里不加 {@code @NotNull}，因为新增场景下它就是 null；
     * "修改时必须有 id"的约束由 Service 层根据调用来源判断（新增/修改是不同的方法），
     * 而不是靠 DTO 校验表达。</p>
     *
     * <p>标 {@code @JsonLongToString} 不适用（那是序列化方向的注解），
     * 反序列化时前端传字符串 Jackson 能自动转成 {@code Long}。</p>
     */
    private Long id;

    /** 考试项目名称 */
    @NotBlank(message = "项目名称不能为空")
    @Size(max = 100, message = "项目名称不能超过 100 个字符")
    private String name;

    /**
     * 考试项目编码，业务唯一。
     *
     * <p>允许为空（表中 `code` 可为 null），非空时由数据库唯一索引
     * {@code uk_code} 兜底，重复会被 {@code DuplicateKeyException} 捕获并返回 409。</p>
     */
    @Size(max = 50, message = "项目编码不能超过 50 个字符")
    private String code;

    /** 考试项目描述 */
    @Size(max = 500, message = "项目描述不能超过 500 个字符")
    private String description;

    /**
     * 主推年度，如 2026。
     *
     * <p>展示语义，可为空。非空时应落在合理区间：这里用 2000-2100 做粗粒度约束，
     * 防止前端传 {@code 0} 或 {@code 99999999} 这类明显异常值。
     * 精确的"必须是本项目已有年度"由 Service 层校验（需要查库，不适合放注解）。</p>
     */
    @Min(value = 2000, message = "主推年度不能早于 2000")
    @Max(value = 2100, message = "主推年度不能晚于 2100")
    private Integer mainYear;

    /** 排序值，越小越靠前 */
    @Min(value = 0, message = "排序值不能为负数")
    private Integer sort;

    /** 展示状态：ENABLED-启用，DISABLED-停用 */
    @NotNull(message = "展示状态不能为空")
    @Size(max = 20, message = "展示状态长度不能超过 20")
    private String status;
}
