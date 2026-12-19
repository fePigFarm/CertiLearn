import type { Directive, DirectiveBinding } from 'vue'
import { useAuthStore } from '@/stores/auth'

/**
 * 按钮级权限指令。
 *
 * <h3>用法</h3>
 * <pre>{@code
 * <el-button v-permission="PERMISSIONS.PROJECT_ADD">新增</el-button>
 *
 * // 多个权限满足其一即可
 * <el-button v-permission="[PERMISSIONS.PROJECT_UPDATE, PERMISSIONS.PROJECT_DELETE]">操作</el-button>
 * }</pre>
 *
 * <h3>为什么用指令而不是组件</h3>
 * <table border="1">
 *   <caption>三种实现方式对比</caption>
 *   <tr><th>方式</th><th>问题</th></tr>
 *   <tr><td>{@code <PermissionWrapper>} 组件</td>
 *       <td>多一层 DOM，按钮的 flex 布局、外边距容易错位</td></tr>
 *   <tr><td>{@code v-if="hasPermission(...)"}</td>
 *       <td>每个按钮手写一遍，容易漏；模板里混入逻辑判断</td></tr>
 *   <tr><td><b>指令</b></td><td>无额外 DOM，集中实现，模板干净</td></tr>
 * </table>
 *
 * <h3>为什么移除 DOM 而不是隐藏</h3>
 * <p>{@code display: none} 的元素仍在 DOM 里，用户按 F12 改一下 style
 * 就能看见并点击。移除更彻底。</p>
 *
 * <p><b>但两者都不是安全边界</b>：用户可以直接调接口。真正的防线是后端
 * {@code @PreAuthorize}。这个指令的作用是「不让用户看到自己做不了的事」，
 * 属于体验优化。</p>
 *
 * <h3>为什么在 mounted 阶段处理</h3>
 * <p>{@code mounted} 时元素已插入 DOM，此时 {@code parentNode} 一定存在，
 * 可以安全移除。{@code beforeMount} 时还没有父节点。</p>
 *
 * <h3>局限：权限变化后不会自动更新</h3>
 * <p>指令只在挂载时执行一次。如果用户停留在页面上时权限被改变，
 * 按钮不会消失，直到他刷新或重新进入页面。</p>
 *
 * <p>这个局限在当前场景可接受：权限变更本身就需要用户重新拉取数据才生效。
 * 如果将来需要实时响应，应改用 {@code v-if} 配合响应式权限判断。</p>
 */
export const permissionDirective: Directive<HTMLElement, string | string[]> = {
  mounted(el: HTMLElement, binding: DirectiveBinding<string | string[]>) {
    const authStore = useAuthStore()
    const required = binding.value

    // 没传值：视为配置错误，保留元素并给出提示
    if (!required || (Array.isArray(required) && required.length === 0)) {
      console.warn('[v-permission] 未提供权限码，元素将始终显示', el)
      return
    }

    const codes = Array.isArray(required) ? required : [required]
    // 多个权限码时，满足任意一个即可显示
    const allowed = codes.some((code) => authStore.hasPermission(code))

    if (!allowed) {
      // 移除而不是隐藏：元素彻底不存在，无法通过改样式恢复
      el.parentNode?.removeChild(el)
    }
  },
}

/**
 * 注册到 app 时的名字。
 *
 * <p>单独导出是为了 {@code main.ts} 和类型声明能共用同一个字符串，
 * 避免两处写的不一致。</p>
 */
export const PERMISSION_DIRECTIVE_NAME = 'permission'
