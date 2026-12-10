<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import AdminSidebar from '@/layouts/AdminSidebar.vue'
import { findMenuItem } from '@/utils/menu'

/**
 * 教学运营后台布局：左侧固定侧边栏 + 右侧内容区。
 *
 * <h3>为什么需要布局层</h3>
 * <p>现在后台只有一个列表页，导航可以不要。但随着页面增多，如果每个页面自己写顶部栏，
 * 会出现三个问题：</p>
 * <ol>
 *   <li><b>重复</b>：导航结构复制 N 份，改一次要改 N 处</li>
 *   <li><b>不一致</b>：A 页面有返回按钮、B 页面没有，用户会困惑</li>
 *   <li><b>状态丢失</b>：用 {@code router.push} 整页跳转，滚动位置与展开状态重置</li>
 * </ol>
 *
 * <p>用布局 + 嵌套路由（{@code <router-view>}）后，侧边栏只渲染一次，
 * 切页面时左侧菜单不重建，展开状态与滚动位置自然保留。</p>
 *
 * <h3>为什么面包屑要反查菜单而不是写死在路由 meta 里</h3>
 * <p>面包屑的层级本质上是「菜单结构」的投影。反查菜单能保证两者永远一致；
 * 若在 meta 里另写一份，菜单调整后 breadcrumb 会显示不存在的层级。</p>
 */

const route = useRoute()

/**
 * 面包屑。
 *
 * <p>结构固定为「工作台 / 分组 / 页面」。</p>
 *
 * <p>优先用路由 meta 上的 {@code menuPath} 反查分组与菜单项：
 * 嵌套路由 {@code /teaching/exam/projects/:id/years} 的路径以
 * {@code exam/projects} 开头，直接按 path 前缀匹配会错认成「考试项目」。
 * {@code breadcrumbTail} 用于把末级标题换成更精确的说法（如「项目考试年度」）。</p>
 */
const breadcrumb = computed(() => {
  const menuPath = route.meta.menuPath
  const lookupPath = typeof menuPath === 'string' ? menuPath : route.path
  const found = findMenuItem(lookupPath)
  if (!found) return []
  const tail = route.meta.breadcrumbTail
  const lastTitle = typeof tail === 'string' ? tail : found.item.title
  return [found.group.title, lastTitle]
})

/** 是否在后台首页（首页不显示面包屑） */
const isHome = computed(() => route.path === '/teaching')
</script>

<template>
  <div class="admin-layout">
    <!-- 侧边栏：固定宽度，内部独立滚动 -->
    <AdminSidebar class="admin-aside" />

    <!-- 右侧：面包屑 + 内容区 -->
    <div class="admin-main">
      <header v-if="!isHome" class="admin-header">
        <el-breadcrumb separator="/">
          <el-breadcrumb-item :to="{ path: '/teaching' }">工作台</el-breadcrumb-item>
          <el-breadcrumb-item v-for="item in breadcrumb" :key="item">
            {{ item }}
          </el-breadcrumb-item>
        </el-breadcrumb>
      </header>

      <!-- 页面内容由子路由渲染。切换时只替换这一块，侧边栏不重建 -->
      <main class="admin-content">
        <router-view />
      </main>
    </div>
  </div>
</template>

<style scoped>
.admin-layout {
  display: flex;
  height: 100vh;
  overflow: hidden;
}

.admin-aside {
  width: 220px;
  flex-shrink: 0;
}

.admin-main {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0; /* 防止内容区的表格把 flex 容器撑破 */
  overflow: hidden;
}

.admin-header {
  flex-shrink: 0;
  padding: 12px 24px;
  background-color: #ffffff;
  border-bottom: 1px solid var(--el-border-color-lighter);
}

.admin-content {
  flex: 1;
  overflow-y: auto;
}
</style>
