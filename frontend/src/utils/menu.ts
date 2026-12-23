/**
 * 教学运营后台的菜单配置。
 *
 * <h3>为什么把菜单做成数据，而不是直接写在模板里</h3>
 * <p>菜单是「导航结构的唯一真相」，至少三处要用到：</p>
 * <ul>
 *   <li>侧边栏渲染（本文件的主要消费者）</li>
 *   <li>面包屑：根据当前路由反查所在层级</li>
 *   <li>权限过滤：按后台账号的权限码过滤菜单项</li>
 * </ul>
 *
 * <p>如果写在模板里，这三处就要各自维护一份，必然不同步。</p>
 *
 * <h3>为什么放在 utils 而不是 layouts</h3>
 * <p>菜单数据不依赖任何项目内代码（只有字符串与路径），符合 boundaries 规则里
 * {@code util} 的定义：「纯数据 / 纯函数」。放在 utils 下，{@code layout}、
 * {@code view} 都能引用，而 layout 内部文件无法被 view 引用。</p>
 *
 * <h3>为什么用 available 字段而不是删掉未实现的项</h3>
 * <p>让运营（以及三个月后的自己）看到「平台规划中有哪些模块、现在做到哪了」。
 * 未实现的项渲染为禁用态，不可点击，但可见。</p>
 *
 * <h3>为什么权限码引用常量而不直接写字面量</h3>
 * <p>权限码是精确匹配，写错一个字符就静默失效。用 {@link PERMISSIONS} 里的常量
 * 能在编译期发现拼写错误。</p>
 */

import { PERMISSIONS } from '@/types/permission'

/** 单个菜单项 */
export interface MenuItem {
  /** 菜单标题 */
  title: string
  /** 一句话说明这个模块做什么，用于工作台卡片 */
  desc: string
  /** 路由路径。未实现时可为空 */
  path?: string
  /** 是否已实现。false 时渲染为禁用态 */
  available: boolean
  /**
   * 进入该页面所需的权限码。
   *
   * <p><b>为什么用 view 而不是 add/update</b>：菜单管的是「能不能进这个页面」，
   * 不是「进去后能做什么」。能看列表就够了，具体操作的权限由按钮层控制。</p>
   *
   * <p>为空表示不需要权限（如工作台首页）。</p>
   */
  permission?: string
}

/** 菜单分组。同一 group 内的项归在同一个折叠面板下 */
export interface MenuGroup {
  /** 分组标题 */
  title: string
  /** 分组下的菜单项 */
  items: MenuItem[]
}

/**
 * 教学运营后台菜单。
 *
 * <p>顺序按业务流程排列：先考试体系（最上游的主数据），再教学体系，最后交易。</p>
 */
export const TEACHING_MENU: MenuGroup[] = [
  {
    title: '考试体系',
    items: [
      {
        title: '考试项目',
        desc: '维护职业资格考试项目、主推年度与展示状态',
        path: '/teaching/exam/projects',
        available: true,
        permission: PERMISSIONS.PROJECT_VIEW,
      },
      {
        title: '考试年度',
        desc: '维护各项目每年的考试安排与报名状态',
        path: '/teaching/exam/years',
        available: true,
        permission: PERMISSIONS.YEAR_VIEW,
      },
      {
        title: '考试科目',
        desc: '维护科目基础档案（名称、编码、展示状态）',
        path: '/teaching/exam/subjects',
        available: true,
        permission: PERMISSIONS.SUBJECT_VIEW,
      },
      {
        title: '年度科目',
        desc: '把科目挂到年度，保存当年名称快照与分类',
        path: '/teaching/exam/year-subjects',
        available: true,
        permission: PERMISSIONS.YEAR_SUBJECT_VIEW,
      },
      {
        title: '专业方向',
        desc: '维护专业科目下的方向（如建筑、市政、机电）',
        path: '/teaching/exam/specialties',
        available: true,
        permission: PERMISSIONS.SPECIALTY_VIEW,
      },
    ],
  },
  {
    title: '教学体系',
    items: [
      {
        title: '讲师',
        desc: '维护自营与外部合作讲师档案',
        path: '/teaching/teachers',
        available: true,
        permission: PERMISSIONS.TEACHER_VIEW,
      },
      { title: '课程与版本', desc: '维护课程、课程版本与年度科目关联', available: false },
      { title: '章节与课时', desc: '维护课程目录结构与课时', available: false },
      { title: '视频资源', desc: '维护视频上传、封面与可播状态', available: false },
    ],
  },
  {
    title: '交易管理',
    items: [
      { title: '商品', desc: '维护单科与套餐商品、销售状态', available: false },
      { title: '订单', desc: '查看订单、商品快照与支付记录', available: false },
      { title: '退款处理', desc: '处理整单模拟退款与权益回收', available: false },
    ],
  },
  {
    title: '系统管理',
    items: [
      {
        title: '用户管理',
        desc: '维护后台账号、启用状态与角色分配',
        path: '/system/users',
        available: true,
        permission: PERMISSIONS.SYS_USER_VIEW,
      },
      {
        title: '角色管理',
        desc: '维护角色及其拥有的权限',
        path: '/system/roles',
        available: true,
        permission: PERMISSIONS.SYS_ROLE_VIEW,
      },
      {
        title: '权限列表',
        desc: '查看系统内全部权限码及其被引用情况',
        path: '/system/permissions',
        available: true,
        permission: PERMISSIONS.SYS_PERMISSION_VIEW,
      },
      {
        title: '操作日志',
        desc: '审计谁在何时对什么做了什么，可按 traceId 追溯到运行日志',
        path: '/system/operation-logs',
        available: true,
        permission: PERMISSIONS.SYS_OPERATION_LOG_VIEW,
      },
    ],
  },
]

/**
 * 教学运营后台的根路径。
 *
 * <p>登录后默认跳这里，也是「首页」菜单项的目标。</p>
 */
export const TEACHING_HOME_PATH = '/teaching'

/**
 * 根据当前路径找到对应的菜单项。
 *
 * <p>用于两件事：</p>
 * <ol>
 *   <li>高亮当前菜单（{@code el-menu} 的 default-active 需要精确的 index）</li>
 *   <li>面包屑：反查当前页在哪个分组下</li>
 * </ol>
 *
 * <p>匹配策略是「最长前缀匹配」而不是全等：将来有详情页
 * {@code /teaching/exam/projects/123} 时，也应高亮到「考试项目」。</p>
 *
 * @param path 当前路由路径
 * @returns 命中的菜单项与其所属分组；未命中时返回 null
 */
export function findMenuItem(path: string): { group: MenuGroup; item: MenuItem } | null {
  let best: { group: MenuGroup; item: MenuItem } | null = null
  let bestLength = 0

  for (const group of TEACHING_MENU) {
    for (const item of group.items) {
      if (!item.path) continue
      // 前缀匹配：当前路径等于菜单路径，或以其加斜杠开头
      const isMatch = path === item.path || path.startsWith(`${item.path}/`)
      if (isMatch && item.path.length > bestLength) {
        best = { group, item }
        bestLength = item.path.length
      }
    }
  }

  return best
}

/**
 * 按权限码过滤菜单。
 *
 * <h3>为什么要过滤而不是全部渲染 + 禁用</h3>
 * <p>「未实现」的项渲染为禁用态是有意义的——让用户看到规划。
 * 但「无权限」的项必须<b>隐藏</b>：一个普通运营看到「系统管理」菜单却点不进去，
 * 只会困惑「是不是系统坏了」。</p>
 *
 * <h3>分组也会被过滤</h3>
 * <p>如果某个分组下所有项都无权限，整个分组应该消失。
 * 否则会留下一个空的分组标题。</p>
 *
 * @param permissions 当前用户的权限码列表
 * @returns 过滤后的菜单；可能为空数组
 */
export function filterMenuByPermissions(permissions: string[]): MenuGroup[] {
  const permissionSet = new Set(permissions)

  return TEACHING_MENU.map((group) => ({
    ...group,
    items: group.items.filter((item) => {
      // 没声明权限要求的项（如未实现的占位项）不过滤
      if (!item.permission) return true
      return permissionSet.has(item.permission)
    }),
  })).filter((group) => group.items.length > 0)
}
