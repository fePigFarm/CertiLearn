<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { TEACHING_HOME_PATH, TEACHING_MENU, findMenuItem } from '@/utils/menu'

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

        <!-- 按业务域分组 -->
        <el-menu-item-group v-for="group in TEACHING_MENU" :key="group.title" :title="group.title">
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
</style>
