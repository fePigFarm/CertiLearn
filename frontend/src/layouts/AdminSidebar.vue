<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { TEACHING_HOME_PATH, filterMenuByPermissions, findMenuItem } from '@/utils/menu'
import { fetchMe, logout, uploadAvatar } from '@/api/auth'
import { toFileUrl } from '@/utils/file'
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

// ==================== 头像上传 ====================

/** 头像上传中的状态，用于显示 loading */
const uploadingAvatar = ref(false)

/** 隐藏的文件输入框引用，用于程序化触发点击 */
const avatarInputRef = ref<HTMLInputElement | null>(null)

/**
 * 头像的可访问 URL。
 *
 * <p>后端返回相对路径，需要拼前缀。为 null 时返回空串，
 * 模板据此显示默认头像（首字母）。</p>
 */
const avatarUrl = computed(() => toFileUrl(authStore.user?.avatar))

/** 默认头像显示的文字：昵称或账号的首字符 */
const avatarFallback = computed(() => {
  const name = authStore.user?.nickname || authStore.user?.username || '?'
  return name.charAt(0).toUpperCase()
})

/** 点击头像时触发隐藏 input 的点击事件 */
function triggerAvatarPick() {
  if (uploadingAvatar.value) return
  avatarInputRef.value?.click()
}

/**
 * 前端预校验，与后端规则保持一致。
 *
 * <h3>为什么前端也要校验</h3>
 * <p>不是安全措施（后端一定会再查一遍），而是<b>体验优化</b>：
 * 用户选了一个 5MB 的图，传完才被拒绝，白等几十秒。
 * 本地先拦一下，立即给出提示。</p>
 *
 * <p><b>两边规则必须一致</b>：不一致时会出现"前端放行、后端拒绝"的困惑。
 * 后端的权威定义在 {@code FileValidator}。</p>
 *
 * @returns 错误提示；通过校验时返回 null
 */
function validateFile(file: File): string | null {
  const MAX_SIZE = 2 * 1024 * 1024
  const ALLOWED = ['image/jpeg', 'image/png', 'image/gif', 'image/webp']

  if (file.size === 0) {
    return '文件为空'
  }
  if (file.size > MAX_SIZE) {
    return '图片大小不能超过 2MB'
  }
  if (!ALLOWED.includes(file.type)) {
    return '只支持 JPG / PNG / GIF / WEBP 格式'
  }
  return null
}

/**
 * 处理文件选择。
 *
 * <p>流程：本地校验 → 上传 → 成功后刷新用户信息。</p>
 *
 * <p><b>为什么成功后要重新拉 /auth/me</b>：上传接口只返回新的相对路径，
 * 但 store 里的 user 对象还带着旧 avatar。重新拉一次能保证前端状态与后端一致，
 * 也顺便验证了 token 仍然有效。</p>
 */
async function handleAvatarChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  // 立即清空 input 的 value：否则用户选同一个文件两次时不会触发 change 事件
  input.value = ''
  if (!file) return

  const error = validateFile(file)
  if (error) {
    ElMessage.error(error)
    return
  }

  uploadingAvatar.value = true
  try {
    await uploadAvatar(file)
    // 重新拉用户信息，让 store 里的 avatar 更新
    const me = await fetchMe()
    authStore.applyUser(me)
    ElMessage.success('头像已更新')
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '上传失败')
  } finally {
    uploadingAvatar.value = false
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
      <!--
        头像：点击触发文件选择。
        不用 el-upload：它的 action 属性会绕过项目的 axios 拦截器，
        拿不到统一响应体，也无法自动附带 Authorization 头。
        直接用一个隐藏的 input[type=file] 更可控。
      -->
      <div class="avatar-wrapper" @click="triggerAvatarPick">
        <el-avatar v-if="avatarUrl" :size="36" :src="avatarUrl" />
        <el-avatar v-else :size="36" class="avatar-fallback">{{ avatarFallback }}</el-avatar>
        <div v-if="uploadingAvatar" class="avatar-loading">
          <span class="avatar-loading-text">…</span>
        </div>
      </div>

      <!-- 真正的文件选择器，隐藏起来由上面的头像点击触发 -->
      <input
        ref="avatarInputRef"
        type="file"
        accept="image/jpeg,image/png,image/gif,image/webp"
        style="display: none"
        @change="handleAvatarChange"
      />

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

/* 头像容器：相对定位是为了让 loading 遮罩能盖在上面 */
.avatar-wrapper {
  position: relative;
  flex-shrink: 0;
  cursor: pointer;
  border-radius: 50%;
  /* 悬停时给一个视觉反馈，暗示可点击 */
  transition: opacity 0.2s;
}

.avatar-wrapper:hover {
  opacity: 0.8;
}

/* 没有头像时的默认样式：首字母 + 主题色背景 */
.avatar-fallback {
  background-color: var(--el-color-primary);
  color: #ffffff;
  font-size: 15px;
  font-weight: 600;
}

/* 上传中的半透明遮罩，覆盖整个头像 */
.avatar-loading {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background-color: rgba(0, 0, 0, 0.45);
  color: #ffffff;
  font-size: 14px;
}

.avatar-loading-text {
  animation: avatar-blink 1s ease-in-out infinite;
}

@keyframes avatar-blink {
  0%,
  100% {
    opacity: 0.3;
  }
  50% {
    opacity: 1;
  }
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
