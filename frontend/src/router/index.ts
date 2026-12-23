import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'
import { PERMISSIONS } from '@/types/permission'

/**
 * 路由按端分区：
 * - /student   学员端
 * - /teaching  教学运营后台（嵌套在 AdminLayout 下）
 * - /system    平台管理后台
 *
 * <h3>为什么后台用嵌套路由</h3>
 * <p>把 {@code AdminLayout} 作为父路由的 component，子页面渲染在布局内的
 * {@code <router-view>} 里。这样切子页面时布局不重建，侧边栏的展开状态、
 * 滚动位置都保留，也避免每个页面重复写导航。</p>
 *
 * <p>学员端与平台管理后台暂时保持扁平结构——它们各自只有一个占位页，
 * 等真正开始建设时再套各自的布局。</p>
 */
const routes: RouteRecordRaw[] = [
  {
    path: '/',
    redirect: '/teaching',
  },

  // ---- 认证 ----
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/auth/LoginView.vue'),
    meta: { title: '登录', public: true },
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/auth/RegisterView.vue'),
    meta: { title: '注册', public: true },
  },

  /**
   * 无权限提示页。
   *
   * <p>{@code public: true}：已登录但无权限的用户要被导到这里，
   * 如果这个页面本身还要求权限，会陷入循环跳转。</p>
   */
  {
    path: '/403',
    name: 'forbidden',
    component: () => import('@/views/ForbiddenView.vue'),
    meta: { title: '无访问权限', public: true },
  },

  // ---- 学员端 ----
  {
    path: '/student',
    name: 'student',
    component: () => import('@/views/student/HomeView.vue'),
    meta: { title: '学员端' },
  },

  // ---- 教学运营后台：嵌套在布局下 ----
  {
    path: '/teaching',
    component: () => import('@/layouts/AdminLayout.vue'),
    children: [
      {
        path: '',
        name: 'teaching-home',
        component: () => import('@/views/teaching/IndexView.vue'),
        meta: { title: '教学运营后台' },
      },
      {
        path: 'exam/projects',
        name: 'teaching-exam-projects',
        component: () => import('@/views/teaching/exam/ProjectListView.vue'),
        meta: { title: '考试项目', permission: PERMISSIONS.PROJECT_VIEW },
      },
      {
        /**
         * 某个项目的年度（原型 T03 的嵌套形态）。
         *
         * <p>与下面的平铺页共用同一个组件，靠路由参数区分形态。
         * {@code menuPath} 让侧边栏高亮仍然落在「考试年度」上——
         * 否则因为路径以 {@code exam/projects} 开头，会被误判成高亮「考试项目」。</p>
         */
        path: 'exam/projects/:projectId/years',
        name: 'teaching-exam-project-years',
        component: () => import('@/views/teaching/exam/YearListView.vue'),
        meta: {
          title: '项目考试年度',
          permission: PERMISSIONS.YEAR_VIEW,
          menuPath: '/teaching/exam/years',
          breadcrumbTail: '项目考试年度',
        },
      },
      {
        path: 'exam/years',
        name: 'teaching-exam-years',
        component: () => import('@/views/teaching/exam/YearListView.vue'),
        meta: { title: '考试年度', permission: PERMISSIONS.YEAR_VIEW },
      },
      /**
       * 考试科目（原型 T04）。
       *
       * <p>平铺在顶层而不是挂在项目下：科目是长期档案，
       * 与年度无关、也不从属于某一次考试，平铺页才能同时
       * 支持「跨项目看全部科目」和「按项目筛选」。</p>
       */
      {
        path: 'exam/subjects',
        name: 'teaching-exam-subjects',
        component: () => import('@/views/teaching/exam/SubjectListView.vue'),
        meta: { title: '考试科目', permission: PERMISSIONS.SUBJECT_VIEW },
      },
      /**
       * 年度科目（原型 T05）。
       *
       * <p>路由是平铺的，年度通过 query {@code ?projectYearId=xxx} 预筛选。
       * 为什么不用原型里的 {@code /exam/years/:id/subjects}：这个页面还要支持
       * 「查某门课被哪些年度开过」的反向筛选，年度只是一个可改的筛选条件，
       * 不是页面身份。用路径参数会暗示「这是年度详情页」，而它不是。</p>
       */
      {
        path: 'exam/year-subjects',
        name: 'teaching-exam-year-subjects',
        component: () => import('@/views/teaching/exam/YearSubjectListView.vue'),
        meta: { title: '年度科目', permission: PERMISSIONS.YEAR_SUBJECT_VIEW },
      },
      /**
       * 专业方向（原型 T06）。
       *
       * <p>同样平铺，年度科目通过 query {@code ?yearSubjectId=xxx} 预筛选。
       * 理由与前两个模块一致：这个页面还要支持「所有建筑工程专业分布在哪些
       * 科目下」的跨科目查询，固定成子路径后那种查询无处安放。</p>
       */
      {
        path: 'exam/specialties',
        name: 'teaching-exam-specialties',
        component: () => import('@/views/teaching/exam/SpecialtyListView.vue'),
        meta: { title: '专业方向', permission: PERMISSIONS.SPECIALTY_VIEW },
      },
      {
        path: 'teachers',
        name: 'teaching-teachers',
        component: () => import('@/views/teaching/teacher/TeacherListView.vue'),
        meta: { title: '讲师', permission: PERMISSIONS.TEACHER_VIEW },
      },
    ],
  },

  // ---- 平台管理后台：同样嵌套在 AdminLayout 下 ----
  {
    path: '/system',
    component: () => import('@/layouts/AdminLayout.vue'),
    children: [
      {
        path: '',
        name: 'system-home',
        component: () => import('@/views/system/IndexView.vue'),
        meta: { title: '平台管理后台' },
      },
      {
        path: 'users',
        name: 'system-users',
        component: () => import('@/views/system/UserListView.vue'),
        meta: { title: '用户管理', permission: PERMISSIONS.SYS_USER_VIEW },
      },
      {
        path: 'roles',
        name: 'system-roles',
        component: () => import('@/views/system/RoleListView.vue'),
        meta: { title: '角色管理', permission: PERMISSIONS.SYS_ROLE_VIEW },
      },
      {
        path: 'permissions',
        name: 'system-permissions',
        component: () => import('@/views/system/PermissionListView.vue'),
        meta: { title: '权限列表', permission: PERMISSIONS.SYS_PERMISSION_VIEW },
      },
      {
        path: 'operation-logs',
        name: 'system-operation-logs',
        component: () => import('@/views/system/OperationLogListView.vue'),
        meta: { title: '操作日志', permission: PERMISSIONS.SYS_OPERATION_LOG_VIEW },
      },
    ],
  },

  // ---- 兜底 ----
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('@/views/NotFoundView.vue'),
    meta: { title: '页面不存在' },
  },
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
  scrollBehavior: () => ({ top: 0 }),
})

/**
 * 全局前置守卫：认证 + 授权。
 *
 * <h3>四个判断，顺序不能颠倒</h3>
 * <ol>
 *   <li><b>公开页面直接放行</b>——登录页、注册页如果也要求登录，用户永远进不去</li>
 *   <li><b>没有 token → 跳登录</b>，带上 {@code redirect} 参数，登录后能回到原页面</li>
 *   <li><b>有 token 但无权限 → 跳 403 页</b>（前端拦截，不等到后端返回 403）</li>
 *   <li>其余放行</li>
 * </ol>
 *
 * <h3>为什么权限检查放在前端</h3>
 * <p><b>这不是安全边界，是体验优化。</b>真正的防线是后端每个接口的
 * {@code @PreAuthorize}——用户完全可以绕过前端直接调接口。</p>
 *
 * <p>前端做这层的价值：用户不会「点进页面 → 看到空白表格 → 每个请求都弹 403」，
 * 而是直接被拦在门口并得到明确提示。</p>
 *
 * <h3>为什么权限码从 store 取而不是自己解析 token</h3>
 * <p>权限码来自 Redis 会话（通过 {@code /auth/me} 拿），不是 JWT 的 payload。
 * 这一点很重要：管理员改权限后，用户刷新页面就能拿到新权限，
 * 而 JWT 里的内容在过期前不会变。</p>
 *
 * <h3>权限尚未加载时怎么办</h3>
 * <p>页面刷新后，{@code /auth/me} 是异步的。此时 {@code user} 为 null，
 * 权限码为空。如果直接判定「无权限」会把用户错误地拦在门外。</p>
 *
 * <p>处理方式：<b>权限为空时放行</b>，让页面自己去请求数据——
 * 如果真没权限，第一个 API 请求会返回 403，由页面展示错误。</p>
 *
 * <p>这个取舍的理由：误拦（有权限却被拦）比漏放（无权限进了页面但请求失败）更糟，
 * 因为前者用户完全无法操作，后者至少能看到「没有权限」的具体提示。</p>
 */
router.beforeEach((to) => {
  // ① 公开页面放行
  if (to.meta.public) {
    return true
  }

  // ② 未登录，跳登录页并记住来源
  const token = localStorage.getItem('certilearn_token')
  if (!token) {
    return {
      path: '/login',
      query: to.fullPath === '/' ? undefined : { redirect: to.fullPath },
    }
  }

  // ③ 权限检查。路由上没声明 permission 的（如工作台首页）直接放行
  const required = to.meta.permission
  if (typeof required === 'string') {
    const permissions = readPermissions()
    // 权限尚未加载（刚刷新）时放行，让页面请求去验证
    if (permissions.length > 0 && !permissions.includes(required)) {
      return { path: '/403', query: { from: to.fullPath } }
    }
  }

  return true
})

/**
 * 从 localStorage 读取缓存的权限码。
 *
 * <h3>为什么不直接用 store</h3>
 * <p>路由守卫在 Pinia 完全初始化之前就可能执行（首次导航）。
 * 从 localStorage 读是同步的、一定可用的。</p>
 *
 * <h3>为什么权限要缓存到 localStorage</h3>
 * <p>否则刷新页面后守卫拿不到权限，只能放行，权限检查形同虚设。
 * 缓存后刷新也能正确拦截。</p>
 *
 * <p><b>缓存的风险</b>：管理员撤销权限后，用户在下次 {@code /auth/me} 之前
 * 仍能看到旧菜单。但这只是体验问题——后端会拒绝他的请求。
 * 用户刷新页面即恢复正确状态。</p>
 */
function readPermissions(): string[] {
  try {
    const raw = localStorage.getItem('certilearn_permissions')
    return raw ? (JSON.parse(raw) as string[]) : []
  } catch {
    // 缓存被破坏（手动改过、旧版本格式），当作没有权限
    return []
  }
}

router.afterEach((to) => {
  const title = to.meta.title as string | undefined
  document.title = title ? `${title} - CertiLearn` : 'CertiLearn'
})

export default router
