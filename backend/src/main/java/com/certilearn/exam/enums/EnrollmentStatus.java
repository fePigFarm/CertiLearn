package com.certilearn.exam.enums;

/**
 * 报名状态。
 *
 * <h3>为什么用枚举而不是纯字符串</h3>
 * <p>表里存的是 {@code varchar}，但代码里如果到处写 {@code "IN_PROGRESS"} 字面量，
 * 会有三个问题：</p>
 * <ol>
 *   <li><b>拼错不报错</b>：{@code "IN_PROGRESSS"} 能编译、能入库，直到运营发现筛选没结果</li>
 *   <li><b>无法穷举</b>：想知道一共有几个状态，得全项目搜索字符串</li>
 *   <li><b>校验没有依据</b>：DTO 上要限制取值范围时，只能靠手写正则或另起一份列表</li>
 * </ol>
 *
 * <p>引用枚举常量时有编译期检查；本模块 DTO/Entity 仍使用字符串，
 * 所以请求值还需要 Service 主动校验。枚举提供集中、可遍历的合法值来源。</p>
 *
 * <h3>为什么不直接让 entity 用枚举类型</h3>
 * <p>可以让 MyBatis-Plus 把 {@code varchar} 映射成枚举（配置
 * {@code MybatisEnumTypeHandler}），但当前阶段收益不大：</p>
 * <ul>
 *   <li>查询条件里仍要转成字符串（{@code eq(status, EnrollmentStatus.IN_PROGRESS.name())}）</li>
 *   <li>引入映射配置后，新人读代码会困惑「枚举怎么变成字符串的」</li>
 * </ul>
 *
 * <p>所以这里只把枚举当作<b>取值字典与校验来源</b>，entity 仍用 {@code String}。
 * 等状态机逻辑复杂到需要 {@code switch} 分支时，再考虑让 entity 直接持有枚举。</p>
 */
public enum EnrollmentStatus {

    /** 未开始：年度已建，但尚未开放报名 */
    NOT_STARTED("未开始"),

    /** 进行中：正在接受报名 */
    IN_PROGRESS("进行中"),

    /** 已结束：报名截止 */
    FINISHED("已结束");

    private final String label;

    EnrollmentStatus(String label) {
        this.label = label;
    }

    /** 中文标签，供日志与提示使用 */
    public String getLabel() {
        return label;
    }

    /**
     * 校验字符串是否是合法的报名状态。
     *
     * <p>当前由 Service 调用；DTO 注解只检查必填和长度，不自动检查枚举成员。</p>
     */
    public static boolean isValid(String value) {
        if (value == null) {
            return false;
        }
        for (EnrollmentStatus status : values()) {
            if (status.name().equals(value)) {
                return true;
            }
        }
        return false;
    }
}
