<script setup lang="ts">
import { onMounted } from 'vue'
import { fetchMe } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'

/**
 * 应用根组件。
 *
 * <h3>为什么在这里恢复登录态</h3>
 * <p>页面刷新后，Pinia 里的 {@code user} 是空的（token 从 localStorage 恢复了，
 * 但用户信息没有）。侧边栏要显示昵称、按钮要按权限显隐，都需要这份数据。</p>
 *
 * <p>放在 App.vue 的 {@code onMounted} 而不是路由守卫里，原因：</p>
 * <ul>
 *   <li>守卫是同步决策点，等接口返回会拖慢每次跳转</li>
 *   <li>恢复只需在应用启动时做一次，之后由各操作自行维护</li>
 * </ul>
 *
 * <h3>为什么这里直接调 api 而不是走 store</h3>
 * <p>boundaries 规则禁止 store 依赖 api。分工是：这里发起请求，拿到结果交给 store 保存。</p>
 *
 * <h3>失败时不额外处理</h3>
 * <p>401 时 {@code request.ts} 的拦截器会清 localStorage 并跳登录页，
 * 这里只需吞掉 rejection 避免控制台报未捕获异常。</p>
 */
const authStore = useAuthStore()

onMounted(async () => {
  if (!authStore.token) {
    authStore.initialized = true
    return
  }
  try {
    const me = await fetchMe()
    authStore.applyUser(me)
  } catch {
    // 已由拦截器处理（跳登录页），这里吞掉即可
  }
})
</script>

<template>
  <router-view />
</template>
