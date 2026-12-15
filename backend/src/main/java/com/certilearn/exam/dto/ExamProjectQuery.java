package com.certilearn.exam.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.io.Serializable;

/**
 * 考试项目列表的查询条件。
 *
 * <p>为什么不直接复用 {@code ExamProjectSaveDTO}：查询条件的形态与写入参数完全不同。</p>
 * <ul>
 *   <li>列表要分页，写入不需要</li>
 *   <li>查询用模糊匹配（{@code keyword}），写入用的是精确字段</li>
 *   <li>查询条件全部可选，写入有必填项</li>
 * </ul>
 *
 * <p>分页参数校验放在这里而不是 Controller 方法参数上，好处是校验失败时
 * 错误信息会带上字段名（如 {@code pageSize: 每页条数不能超过 100}），
 * 走 {@code MethodArgumentNotValidException} 分支。</p>
 */
@Data
public class ExamProjectQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 页码，从 1 开始 */
    @Min(value = 1, message = "页码不能小于 1")
    private Long pageNum = 1L;

    /** 每页条数，上限 100 */
    @Min(value = 1, message = "每页条数不能小于 1")
    @Max(value = 100, message = "每页条数不能超过 100")
    private Long pageSize = 10L;

    /**
     * 关键字，同时匹配项目名称与项目编码（模糊查询）。
     */
    private String keyword;

    /** 展示状态筛选：ENABLED / DISABLED，为空表示不限 */
    private String status;

    /** 主推年度筛选，为空表示不限 */
    private Integer mainYear;
}
