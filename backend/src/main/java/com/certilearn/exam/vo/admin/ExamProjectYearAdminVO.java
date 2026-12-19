package com.certilearn.exam.vo.admin;

import com.certilearn.common.jackson.JsonLongToString;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 项目考试年度视图对象 —— <b>管理端专用</b>（原型 T03）。
 *
 * <h3>为什么带 {@code projectName}</h3>
 * <p>平铺列表要显示「所属项目」列（原型 T03 的第 2 列）。如果只返回 {@code projectId}，
 * 前端拿到一串雪花ID 无法展示，还得自己再查一次项目表——那是 N+1 请求。</p>
 *
 * <p>所以后端把名称一并带上。这里体现的原则：
 * <b>列表中要展示的关联字段，由后端一次查好，不要留给前端补。</b></p>
 *
 * <h3>两个派生字段</h3>
 * <table border="1">
 *   <caption>为什么在后端算</caption>
 *   <tr><th>字段</th><th>来源</th><th>理由</th></tr>
 *   <tr><td>{@code enrollmentStatusLabel}</td><td>枚举翻译</td>
 *       <td>三个端各写一份中文映射，迟早不一致</td></tr>
 *   <tr><td>{@code isMainYear}</td><td>与 {@code project.mainYear} 比对</td>
 *       <td>需要项目数据，前端单独从年度接口拿不到</td></tr>
 * </table>
 */
@Data
public class ExamProjectYearAdminVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 项目考试年度ID */
    @JsonLongToString
    private Long id;

    /** 所属考试项目ID */
    @JsonLongToString
    private Long projectId;

    /**
     * 所属项目名称，用于列表展示。
     *
     * <p>项目已被删除（逻辑删除）时为 null，前端应展示「已删除项目」之类的兜底文案。</p>
     */
    private String projectName;

    /** 所属项目编码，便于运营在有重名项目时区分 */
    private String projectCode;

    /** 考试年度，如 2026 */
    private Integer examYear;

    /** 报名状态码：NOT_STARTED / IN_PROGRESS / FINISHED */
    private String enrollmentStatus;

    /** 报名状态中文标签，如「进行中」 */
    private String enrollmentStatusLabel;

    /** 展示状态码：ENABLED / DISABLED */
    private String displayStatus;

    /** 是否为该项目的「主推年度」 */
    private Boolean isMainYear;

    /** 年度说明 */
    private String description;

    /** 创建人ID */
    @JsonLongToString
    private Long createdBy;

    /** 更新人ID */
    @JsonLongToString
    private Long updatedBy;

    /** 创建人显示名：昵称优先，为空时用账号；用户已删除时为 null */
    private String createdByName;

    /** 更新人显示名：昵称优先，为空时用账号；用户已删除时为 null */
    private String updatedByName;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
