<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { TEACHING_HOME_PATH, filterMenuByPermissions, findMenuItem } from '@/utils/menu'
import { logout } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'

/**
 * 教学运营后台侧边栏。
 *
 * <h3>为什么这里可以直接 import vue-router</h3>
 * <p>boundaries 规则限制的是「项目内模块」的依赖方向（{@code @/...} 别名路径），
 * 对第三方包不做限制。{@code vue-router} 是外部依赖，因此 {@code component}
 * 可以正常使用 {@code useRouter} / {@code useRoute}。</p>
 *
 * <p>但 {@code @/router} 是项目内文件，{@code component} 引用它会被规则拦下。
 * 这正是我们要的：组件不该知道路由表的完整结构，只需要能做跳转。</p>
 *
 * <h3>高亮当前菜单为什么用 computed 而不是 ref</h3>
 * <p>当前激活项是路由的派生状态，不是独立状态。用 computed 让它随路由变化自动更新，
 * 无需手动监听 {@code route.path}。</p>
 */

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

/**
 * 按权限过滤后的菜单。
 *
 * <h3>为什么要过滤而不是禁用</h3>
 * <p>「未实现」的项渲染为禁用态是有意义的——让用户看到规划。
 * 但「无权限」的项必须隐藏：一个普通运营看到「系统管理」却点不进去，
 * 只会以为系统坏了。</p>
 *
 * <h3>为什么用 computed</h3>
 * <p>权限码来自 {@code authStore.user}，会在 {@code /auth/me} 返回后填充。
 * 用 computed 让它随权限变化自动重算，无需手动触发。</p>
 *
 * <h3>为什么依赖 authStore.user 而不是 permissions 变量</h3>
 * <p>{@code user} 是 ref，Vue 能追踪它的变化。如果解构出 permissions 数组，
 * 会丢失响应性，菜单不会随权限更新而刷新。</p>
 */
const menuGroups = computed(() => filterMenuByPermissions(authStore.user?.permissions ?? []))

/**
 * 当前应该高亮的菜单路径。
 *
 * <p>优先读路由 meta 上的 {@code menuPath}：嵌套路由（如
 * {@code /teaching/exam/projects/:id/years}）的路径以 {@code exam/projects} 开头，
 * 单靠前缀匹配会把「考试年度」误高亮成「考试项目」。</p>
 *
 * <p>没有 {@code menuPath} 时退回 {@link findMenuItem} 的前缀反查，
 * 详情页 {@code /teaching/exam/projects/123} 仍能正确高亮到「考试项目」。</p>
 */
const activeMenu = computed(() => {
  const declared = route.meta.menuPath
  if (typeof declared === 'string') return declared
  const found = findMenuItem(route.path)
  return found?.item.path ?? route.path
})

/** 点击菜单项跳转。未实现的项不可点击，由模板中的 disabled 属性保证 */
function handleSelect(path: string) {
  if (path === route.path) return
  router.push(path)
}

/** 显示名：优先昵称，没有则用账号 */
const displayName = computed(() => authStore.user?.nickname || authStore.user?.username || '未登录')

const loggingOut = ref(false)

/**
 * 退出登录。
 *
 * <p>顺序很重要：先调后端删 Redis 会话（使 token 立即失效），再清本地状态。
 * 如果先清本地，请求就发不出去了（拦截器读不到 token）。</p>
 *
 * <p><b>后端失败也要清本地</b>：网络异常时会话可能还在，但用户已明确表达退出意图，
 * 不该让他卡在登录态。残留会话会在 TTL 到期后自动消失。</p>
 */
async function handleLogout() {
  loggingOut.value = true
  try {
    await logout()
  } catch {
    // 忽略：后端可能已失效，本地状态必须清
  } finally {
    authStore.clear()
    loggingOut.value = false
    await router.replace('/login')
  }
}
</script>

<template>
  <aside class="sidebar">
    <!-- 品牌区 -->
    <div class="brand" @click="router.push(TEACHING_HOME_PATH)">
      <div class="brand-name">CertiLearn</div>
      <div class="brand-sub">教学运营后台</div>
    </div>

    <!-- 菜单 -->
    <el-scrollbar class="menu-scroll">
      <el-menu :default-active="activeMenu" class="menu" @select="handleSelect">
        <!-- 首页 -->
        <el-menu-item :index="TEACHING_HOME_PATH">
          <span>工作台</span>
        </el-menu-item>

        <!-- 按业务域分组。menuGroups 已按权限过滤，无权限的项不会出现 -->
        <el-menu-item-group v-for="group in menuGroups" :key="group.title" :title="group.title">
          <el-menu-item
            v-for="item in group.items"
            :key="item.title"
            :index="item.path ?? item.title"
            :disabled="!item.available"
          >
            <span class="item-label">{{ item.title }}</span>
            <span v-if="!item.available" class="item-badge">待开发</span>
          </el-menu-item>
        </el-menu-item-group>
      </el-menu>
    </el-scrollbar>

    <!--
      底部用户区：显示当前账号 + 退出按钮。
      放在侧边栏底部而不是顶部，是因为它是低频操作，
      占据顶部会挤压菜单的视觉优先级。
    -->
    <div class="user-panel">
      <div class="user-info">
        <div class="user-name">{{ displayName }}</div>
        <div class="user-account">{{ authStore.user?.username }}</div>
      </div>
      <el-button text size="small" :loading="loggingOut" @click="handleLogout">退出</el-button>
    </div>
  </aside>
</template>

<style scoped>
.sidebar {
  display: flex;
  flex-direction: column;
  height: 100%;
  background-color: #ffffff;
  border-right: 1px solid var(--el-border-color-light);
}

.brand {
  padding: 18px 20px;
  border-bottom: 1px solid var(--el-border-color-lighter);
  cursor: pointer;
  user-select: none;
}

.brand-name {
  font-size: 17px;
  font-weight: 700;
  color: var(--el-color-primary);
  letter-spacing: 0.3px;
}

.brand-sub {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-top: 2px;
}

.menu-scroll {
  flex: 1;
  overflow: hidden;
}

/*
 * Element Plus 的 el-menu 默认带右边框，与外层 sidebar 的边框重复，去掉。
 * 同时去掉默认的 100% 宽度限制以外的问题，让菜单铺满侧栏。
 */
.menu {
  border-right: none;
}

.item-label {
  flex: 1;
}

/*
 * 「待开发」角标。
 * 用极小的字体和淡色，避免视觉重量超过菜单标题本身。
 */
.item-badge {
  font-size: 10px;
  line-height: 1;
  padding: 2px 5px;
  border-radius: 3px;
  background-color: var(--el-fill-color);
  color: var(--el-text-color-placeholder);
  white-space: nowrap;
}

/*
 * 底部用户区。
 * 与菜单之间用上边框分隔，视觉上归为「页面框架」而不是「菜单项」。
 */
.user-panel {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 16px;
  border-top: 1px solid var(--el-border-color-lighter);
}

.user-info {
  flex: 1;
  min-width: 0;
}

/* 名字可能较长，超出用省略号，避免撑破侧栏宽度 */
.user-name {
  font-size: 13px;
  font-weight: 500;
  color: var(--el-text-color-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-account {
  font-size: 11px;
  color: var(--el-text-color-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
