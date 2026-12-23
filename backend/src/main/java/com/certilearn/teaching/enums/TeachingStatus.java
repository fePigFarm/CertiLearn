package com.certilearn.teaching.enums;

/**
 * 启用 / 停用状态。对应 {@code teaching_teacher.status}。
 *
 * <h3>为什么不复用 {@code exam.enums.DisplayStatus}</h3>
 * <p>两者取值完全相同（{@code ENABLED} / {@code DISABLED}），但分属不同业务模块。
 * 让 {@code teaching} 依赖 {@code exam} 会形成跨模块耦合：</p>
 *
 * <ul>
 *   <li>exam 模块改动枚举时，可能意外影响 teaching</li>
 *   <li>将来 teaching 需要第三态（如 {@code ARCHIVED}）时，要么污染 exam 的枚举，
 *       要么拆开——不如一开始就各管各的</li>
 * </ul>
 *
 * <p>重复几行常量，换来模块独立，是值得的。若将来这样的枚举超过三份，
 * 再考虑上提到 {@code common} 包统一管理。</p>
 */
public enum TeachingStatus {

    /** 启用：可被新课程选用 */
    ENABLED("启用"),

    /** 停用：不能被新课程选用，已关联的课程不受影响 */
    DISABLED("停用");

    private final String label;

    TeachingStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /**
     * 判断字符串是否是合法取值。
     *
     * <p>不抛异常，由调用方决定抛什么业务异常。</p>
     *
     * @param value 待校验的值，允许为 null
     * @return true 表示是合法取值
     */
    public static boolean isValid(String value) {
        if (value == null) {
            return false;
        }
        for (TeachingStatus status : values()) {
            if (status.name().equals(value)) {
                return true;
            }
        }
        return false;
    }
}
