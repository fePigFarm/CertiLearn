import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'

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
    redirect: '/student',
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
        meta: { title: '考试项目' },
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
          menuPath: '/teaching/exam/years',
          breadcrumbTail: '项目考试年度',
        },
      },
      {
        path: 'exam/years',
        name: 'teaching-exam-years',
        component: () => import('@/views/teaching/exam/YearListView.vue'),
        meta: { title: '考试年度' },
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
        meta: { title: '考试科目' },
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
        meta: { title: '年度科目' },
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
        meta: { title: '专业方向' },
      },
    ],
  },

  // ---- 平台管理后台 ----
  {
    path: '/system',
    name: 'system',
    component: () => import('@/views/system/IndexView.vue'),
    meta: { title: '平台管理后台' },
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

router.afterEach((to) => {
  const title = to.meta.title as string | undefined
  document.title = title ? `${title} - CertiLearn` : 'CertiLearn'
})

export default router
