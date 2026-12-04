import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'

/**
 * 路由按端分区：
 * - /student   学员端
 * - /teaching  教学运营后台
 * - /system    平台管理后台
 */
const routes: RouteRecordRaw[] = [
  {
    path: '/',
    redirect: '/student',
  },
  {
    path: '/student',
    name: 'student',
    component: () => import('@/views/student/HomeView.vue'),
    meta: { title: '学员端' },
  },
  {
    path: '/teaching',
    name: 'teaching',
    component: () => import('@/views/teaching/IndexView.vue'),
    meta: { title: '教学运营后台' },
  },
  {
    path: '/teaching/exam/projects',
    name: 'teaching-exam-projects',
    component: () => import('@/views/teaching/exam/ProjectListView.vue'),
    meta: { title: '考试项目' },
  },
  {
    path: '/system',
    name: 'system',
    component: () => import('@/views/system/IndexView.vue'),
    meta: { title: '平台管理后台' },
  },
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
