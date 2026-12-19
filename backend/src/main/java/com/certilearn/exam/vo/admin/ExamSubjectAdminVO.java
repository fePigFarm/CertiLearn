package com.certilearn.exam.vo.admin;

import com.certilearn.common.jackson.JsonLongToString;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 考试科目视图对象 —— <b>管理端专用</b>（原型 T04）。
 *
 * <h3>为什么带 {@code projectName}</h3>
 * <p>原型 T04 的列表第二列就是「所属项目」。只返回 {@code projectId} 的话，
 * 前端拿到一串 19 位雪花 ID 没法展示，还得自己再查一次项目表 —— 那是 N+1 请求。</p>
 *
 * <p>所以名称由后端补齐。原则：<b>列表要展示的关联字段，后端一次查好，不要留给前端补。</b></p>
 *
 * <h3>为什么没有 {@code statusLabel}</h3>
 * <p>年度 VO 里有 {@code enrollmentStatusLabel}，是因为报名状态有三个值
 * （未开始 / 进行中 / 已结束），前端自己维护一份中文映射容易和后端不同步。
 * 而展示状态只有「启用 / 停用」两个值，且原型里就是个固定 badge，
 * 前端映射的成本极低 —— 不为两个值再加一个字段。</p>
 *
 * <p>这是一致性上的小让步：两个模块对"要不要翻译"的判断不同，
 * 依据是<b>取值的数量和变化频率</b>，而不是为了整齐划一。</p>
 *
 * <h3>暴露了 createdBy / updatedBy</h3>
 * <p>和项目 VO 一样保留 ID（不是名称）。创建与修改都是后台运营操作，
 * 现在恒为 null（尚未接入登录），等 RBAC 完成后才有值。</p>
 */
@Data
public class ExamSubjectAdminVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 科目ID */
    @JsonLongToString
    private Long id;

    /** 所属考试项目ID */
    @JsonLongToString
    private Long projectId;

    /**
     * 所属项目名称，用于列表展示。
     *
     * <p>项目已被逻辑删除时为 null，前端应展示「已删除项目」之类的兜底文案。</p>
     */
    private String projectName;

    /** 所属项目编码，便于运营在有重名项目时区分 */
    private String projectCode;

    /** 科目名称，如：建设工程经济 */
    private String name;

    /** 科目编码，同项目内唯一；可为空 */
    private String code;

    /** 科目描述 */
    private String description;

    /** 展示状态码：ENABLED / DISABLED */
    private String status;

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
