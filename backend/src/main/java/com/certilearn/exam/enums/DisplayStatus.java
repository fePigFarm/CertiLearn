package com.certilearn.exam.enums;

/**
 * 通用启用 / 停用状态。
 *
 * <h3>哪些字段用这个枚举</h3>
 * <table border="1">
 *   <caption>共用同一套取值的字段</caption>
 *   <tr><th>表</th><th>字段</th><th>语义</th></tr>
 *   <tr><td>{@code exam_project}</td><td>{@code status}</td><td>项目是否展示</td></tr>
 *   <tr><td>{@code exam_project_year}</td><td>{@code display_status}</td><td>年度是否展示</td></tr>
 *   <tr><td>{@code exam_subject}</td><td>{@code status}</td><td>科目是否启用</td></tr>
 * </table>
 *
 * <p>这些字段的取值完全一致（{@code ENABLED} / {@code DISABLED}），语义也一致
 * （「这个资源当前是否对外可见/可用」），因此共用一个枚举而不是各建一个。
 * 如果将来某个字段需要第三态（如 {@code ARCHIVED}），届时再拆。</p>
 *
 * <h3>为什么不叫 Status</h3>
 * <p>{@code Status} 太泛，任何「状态」都能叫 Status。{@code DisplayStatus} 明确表达
 * 「这是控制可见性的状态」，避免与 {@link EnrollmentStatus} 这类业务阶段状态混淆。</p>
 */
public enum DisplayStatus {

    /** 展示：对学员可见 */
    ENABLED("启用"),

    /** 隐藏：不对学员展示，但数据保留 */
    DISABLED("停用");

    private final String label;

    DisplayStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /**
     * 校验字符串是否是合法的展示状态。
     */
    public static boolean isValid(String value) {
        if (value == null) {
            return false;
        }
        for (DisplayStatus status : values()) {
            if (status.name().equals(value)) {
                return true;
            }
        }
        return false;
    }
}
