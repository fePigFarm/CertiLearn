package com.certilearn.teaching.enums;

/**
 * 合作类型。对应 {@code teaching_teacher.cooperation_type}。
 *
 * <h3>为什么用枚举而不是 {@code @Pattern} 校验字符串</h3>
 * <p>{@code @Pattern(regexp = "INTERNAL|EXTERNAL")} 也能挡住非法值，
 * 但取值清单会分散在 DTO、Service、前端三处。用枚举后，
 * 清单只有这一份，前端也能通过接口文档拿到候选值。</p>
 *
 * <h3>为什么与 {@code status} 分开定义</h3>
 * <p>{@code status}（启用/停用）几乎所有表都有，可以共用一个枚举；
 * 而合作类型是讲师特有的业务分类，只有本模块使用，独立定义更清晰。</p>
 */
public enum CooperationType {

    /** 自营：内容由平台自己生产或买断 */
    INTERNAL,

    /** 外部合作：内容由第三方提供，涉及分成结算 */
    EXTERNAL;

    /**
     * 判断字符串是否是合法的合作类型。
     *
     * <p>用于 Service 层校验。不抛异常、只返回布尔值，
     * 让调用方决定抛什么业务异常（不同场景的提示语不同）。</p>
     *
     * @param value 待校验的值，允许为 null
     * @return true 表示是合法取值
     */
    public static boolean isValid(String value) {
        if (value == null) {
            return false;
        }
        for (CooperationType type : values()) {
            if (type.name().equals(value)) {
                return true;
            }
        }
        return false;
    }
}
