import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import type { LoginVO, MeVO } from '@/types/auth'

/**
 * 认证状态。
 *
 * <h3>为什么不在这里调 API</h3>
 * <p>项目的 ESLint 架构规则（{@code eslint.config.js} 的 boundaries 策略）规定
 * <b>store 只能依赖 util</b>，不允许 store → api。这是有意的分层：</p>
 * <pre>
 * view / layout  →  api   （发起请求）
 * view / layout  →  store （保存结果）
 * store          →  （纯状态，不发起请求）
 * </pre>
 *
 * <p>所以本 store 只暴露「保存 / 清除 / 判断权限」这类纯状态操作，
 * 请求由调用方（页面或布局）发起后把结果传进来。</p>
 *
 * <h3>token 存哪</h3>
 * <p>存 {@code localStorage}，不存 Cookie。Cookie 会被浏览器自动携带，存在 CSRF 风险；
 * {@code Authorization} 头必须由代码显式设置。</p>
 *
 * <p><b>代价</b>：XSS 可以读到 localStorage。所以真正重要的是不给攻击者注入脚本的机会，
 * 而不是换个存储位置。</p>
 *
 * <h3>为什么权限码不存 localStorage</h3>
 * <p>存内存即可，页面刷新后重新拉取。存 localStorage 会导致管理员改权限后，
 * 前端仍显示旧按钮，直到用户手动清缓存。</p>
 */

const TOKEN_KEY = 'certilearn_token'

/**
 * 权限码缓存 key。
 *
 * <p>为什么要单独缓存到 localStorage：路由守卫在 Pinia 初始化前就可能执行，
 * 从 localStorage 同步读取是唯一可靠的方式。不缓存的话刷新页面后守卫拿不到权限，
 * 权限检查形同虚设。</p>
 *
 * <p><b>注意</b>：这是缓存的权限快照，不是权限的真相。真相在 Redis 会话里，
 * 每次 {@code /auth/me} 都会刷新它。</p>
 */
const PERMISSIONS_KEY = 'certilearn_permissions'

/** 把权限码写入 localStorage 缓存 */
function cachePermissions(permissions: string[]) {
  localStorage.setItem(PERMISSIONS_KEY, JSON.stringify(permissions))
}

/** 清除权限缓存 */
function clearPermissions() {
  localStorage.removeItem(PERMISSIONS_KEY)
}

export const useAuthStore = defineStore('auth', () => {
  // ---- 状态 ----

  /** JWT。初始值从 localStorage 恢复，实现「刷新不掉线」 */
  const token = ref<string>(localStorage.getItem(TOKEN_KEY) ?? '')

  /** 当前用户信息。页面刷新后为空，需调用方拉取后填充 */
  const user = ref<MeVO | null>(null)

  /** 是否已尝试过恢复登录态。用于避免重复拉取 */
  const initialized = ref(false)

  // ---- 派生状态 ----

  /** 是否已登录。仅判断有无 token，不代表 token 仍有效 */
  const isLoggedIn = computed(() => token.value !== '')

  /** 权限码集合。用 Set 而不是数组，判断从 O(n) 降到 O(1) */
  const permissionSet = computed(() => new Set(user.value?.permissions ?? []))

  // ---- 方法 ----

  /**
   * 登录成功后保存状态。
   *
   * <p>登录响应已包含 userId、用户名、昵称、头像、权限码，直接填充，
   * 不必再调一次 {@code /auth/me}。</p>
   *
   * <h3>为什么登录响应要带 avatar</h3>
   * <p>不带的话，登录后 store 里 {@code avatar} 只能是 null，界面显示默认头像。
   * 用户会以为"头像丢了"，必须刷新页面才恢复——体验上是个 bug。</p>
   *
   * @param vo 登录接口的响应
   */
  function applyLogin(vo: LoginVO) {
    token.value = vo.token
    localStorage.setItem(TOKEN_KEY, vo.token)
    user.value = {
      userId: vo.userId,
      username: vo.username,
      nickname: vo.nickname,
      avatar: vo.avatar,
      permissions: vo.permissions,
    }
    // 同步缓存，供路由守卫使用
    cachePermissions(vo.permissions)
    initialized.value = true
  }

  /**
   * 保存当前用户信息（由 {@code /auth/me} 的调用方传入）。
   *
   * @param vo 当前用户信息
   */
  function applyUser(vo: MeVO) {
    user.value = vo
    // 同步缓存。管理员改权限后，用户刷新页面即拿到新权限
    cachePermissions(vo.permissions)
    initialized.value = true
  }

  /**
   * 清除登录态。
   *
   * <p>登出、token 失效时调用。同时清 localStorage，保证刷新后不会残留。</p>
   */
  function clear() {
    token.value = ''
    user.value = null
    localStorage.removeItem(TOKEN_KEY)
    clearPermissions()
    initialized.value = true
  }

  /**
   * 判断是否拥有某个权限码。
   *
   * <p>用于控制按钮显隐。<b>这只是体验优化，不是安全边界</b>——
   * 用户完全可以直接调接口绕过前端。后端每个接口的 {@code @PreAuthorize}
   * 才是真正的防线。</p>
   *
   * @param code 权限码，如 {@code exam:project:add}
   */
  function hasPermission(code: string): boolean {
    return permissionSet.value.has(code)
  }

  return {
    token,
    user,
    initialized,
    isLoggedIn,
    applyLogin,
    applyUser,
    clear,
    hasPermission,
  }
})
