package com.certilearn.exam.vo.admin;

import com.certilearn.common.jackson.JsonLongToString;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 考试项目视图对象 —— <b>管理端专用</b>（教学运营后台 T02）。
 *
 * <h3>为什么放在 {@code vo.admin} 包下</h3>
 * <p>本项目按「API 面」拆分 VO，而不是按「端」拆分。学员 PC、微信小程序、App 共用同一套
 * 学员端 API（原型 specs 中 S01–S18 为同一组），因此实际需要区分的是三个 API 面：</p>
 * <ul>
 *   <li>{@code vo.admin} —— 教学运营后台（T 系列页面）</li>
 *   <li>{@code vo.portal} —— 学员端（S 系列页面，Web / 小程序 / App 共用）</li>
 *   <li>{@code vo.system} —— 平台管理后台（A 系列页面）</li>
 * </ul>
 *
 * <p><b>不同端的 VO 不共用、不继承。</b> 理由：两端的字段会朝不同方向演进——管理端可能
 * 增加「最后修改人」「被多少商品引用」，学员端可能增加「已购数量」「热门标签」。
 * 一旦共用，任何一侧的需求变更都会污染另一侧的接口契约。宁可字段重复，也不要耦合。</p>
 *
 * <h3>字段裁剪说明</h3>
 * <ul>
 *   <li>排除 {@code deleted}：逻辑删除标记属于内部实现，绝不能出网关。
 *       若前端能读到 {@code deleted}，配合可写的接口等于把"删数据"的能力暴露给浏览器。</li>
 *   <li>ID 类字段标 {@link JsonLongToString}：雪花 ID 是 19 位，超出 JS 的
 *       {@code Number.MAX_SAFE_INTEGER}（16 位），不转字符串会被静默截断。</li>
 *   <li>{@code mainYear} 是 {@code Integer} 不是 ID，保持数字类型，前端可能做年份比较。</li>
 *   <li>{@code sort} 保持数字，前端可能参与排序或计算。</li>
 * </ul>
 *
 * <p>{@code createdBy} / {@code updatedBy} 保留为 ID：创建与修改都是后台运营或管理人员操作，
 * 需要展示姓名时由前端按 ID 查后台账号接口，或后续扩展联表字段。</p>
 *
 * @see com.certilearn.exam.vo.portal 学员端视图对象（待建设）
 */
@Data
public class ExamProjectAdminVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 考试项目ID */
    @JsonLongToString
    private Long id;

    /** 考试项目名称，如：一级建造师 */
    private String name;

    /** 考试项目编码，业务唯一 */
    private String code;

    /** 考试项目描述 */
    private String description;

    /**
     * 主推年度，如 2026。
     *
     * <p>展示语义：决定默认向用户展示哪一年的内容，不表示课程内容实际编制年度。
     * 为 {@code null} 时前端按「报名中 &gt; 最近未来年度 &gt; 最近过去年度」兜底。</p>
     */
    private Integer mainYear;

    /** 排序值，越小越靠前 */
    private Integer sort;

    /** 展示状态：ENABLED-启用，DISABLED-停用 */
    private String status;

    /** 创建人ID，指向 {@code sys_user.id} */
    @JsonLongToString
    private Long createdBy;

    /** 更新人ID，指向 {@code sys_user.id} */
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
