package com.certilearn.security;

/**
 * 权限码常量。
 *
 * <h3>为什么需要这个类</h3>
 * <p>{@code @PreAuthorize("hasAuthority('exam:project:add')")} 里的字符串是<b>精确匹配</b>：
 * 大小写、冒号、连字符错一个字符，就永远匹配不上。而<b>拼错不会报错、不会警告，
 * 只是静默拒绝访问</b>——排查时会误以为是权限配置问题，实际是字符串打错。</p>
 *
 * <p>用常量后，拼错常量名会<b>编译报错</b>，问题在写代码时就暴露。</p>
 *
 * <h3>注解里的写法</h3>
 * <pre>{@code
 * @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).PROJECT_ADD)")
 * }</pre>
 * <p>{@code T(...)} 是 SpEL 语法，表示「取该类的静态成员」。注解里不能用字符串拼接，
 * 所以只能这样引用常量。</p>
 *
 * <h3>命名规则：模块:资源:动作</h3>
 * <pre>
 * exam : project : add
 * └─┬─┘ └───┬───┘ └┬┘
 *   │       │      └── 动作 view / add / update / delete
 *   │       └───────── 资源
 *   └───────────────── 模块
 * </pre>
 *
 * <p><b>每个资源 4 个码</b>：列表和详情共用一个 {@code view}。
 * 能看列表却不能看详情在业务上说不通；需要区分字段可见性时应该做字段级权限，
 * 而不是拆接口。</p>
 *
 * <p><b>常量值必须与 {@code sys_permission.code} 完全一致</b>。
 * 改这里时记得同步种子数据脚本 {@code docs/database/sql/seed_rbac.sql}。</p>
 */
public final class PermissionCodes {

    private PermissionCodes() {
        // 常量类不允许实例化
    }

    // =====================================================================
    // 考试项目
    // =====================================================================

    public static final String PROJECT_VIEW = "exam:project:view";
    public static final String PROJECT_ADD = "exam:project:add";
    public static final String PROJECT_UPDATE = "exam:project:update";
    public static final String PROJECT_DELETE = "exam:project:delete";

    // =====================================================================
    // 考试科目
    // =====================================================================

    public static final String SUBJECT_VIEW = "exam:subject:view";
    public static final String SUBJECT_ADD = "exam:subject:add";
    public static final String SUBJECT_UPDATE = "exam:subject:update";
    public static final String SUBJECT_DELETE = "exam:subject:delete";

    // =====================================================================
    // 考试年度
    // =====================================================================

    public static final String YEAR_VIEW = "exam:year:view";
    public static final String YEAR_ADD = "exam:year:add";
    public static final String YEAR_UPDATE = "exam:year:update";
    public static final String YEAR_DELETE = "exam:year:delete";

    // =====================================================================
    // 年度科目
    // =====================================================================

    public static final String YEAR_SUBJECT_VIEW = "exam:year-subject:view";
    public static final String YEAR_SUBJECT_ADD = "exam:year-subject:add";
    public static final String YEAR_SUBJECT_UPDATE = "exam:year-subject:update";
    public static final String YEAR_SUBJECT_DELETE = "exam:year-subject:delete";

    // =====================================================================
    // 专业方向
    // =====================================================================

    public static final String SPECIALTY_VIEW = "exam:specialty:view";
    public static final String SPECIALTY_ADD = "exam:specialty:add";
    public static final String SPECIALTY_UPDATE = "exam:specialty:update";
    public static final String SPECIALTY_DELETE = "exam:specialty:delete";

    // =====================================================================
    // 教学体系 · 讲师
    // ---------------------------------------------------------------------
    // 只有 view / add / update 三个动作，没有 delete。
    //
    // 为什么讲师不能删除：
    //   ① 历史可追溯：三年前的课程是谁讲的，删了讲师就查不到
    //   ② 讲师是业务链起点，几乎被所有课程引用
    //   ③ 行业惯例：师资数据应归档而非删除
    //
    // "下线"通过 status = DISABLED 实现，不占用权限码——
    // 能改讲师的人（update）本来就能改状态，单独一个权限码没有意义。
    // =====================================================================

    public static final String TEACHER_VIEW = "teaching:teacher:view";
    public static final String TEACHER_ADD = "teaching:teacher:add";
    public static final String TEACHER_UPDATE = "teaching:teacher:update";
}
