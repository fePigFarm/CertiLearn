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
        path: 'exam/years',
        name: 'teaching-exam-years',
        component: () => import('@/views/teaching/exam/YearListView.vue'),
        meta: { title: '考试年度' },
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
