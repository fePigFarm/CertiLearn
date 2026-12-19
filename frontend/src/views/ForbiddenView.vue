<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

/**
 * 无权限提示页。
 *
 * <h3>为什么需要独立页面而不是弹个 toast</h3>
 * <p>用户直接输入 URL 或点旧书签时，页面根本不会渲染——没有上下文弹 toast。
 * 独立页面能明确告诉他「你没有权限」，并提供回退路径。</p>
 *
 * <h3>为什么显示来源路径</h3>
 * <p>用户可能从别处复制了链接，不知道这个地址是干什么的。
 * 显示出来便于他判断是不是该找管理员申请权限。</p>
 */

const route = useRoute()
const router = useRouter()

/** 触发 403 的来源路径，由守卫通过 query 传入 */
const from = computed(() => {
  const value = route.query.from
  return typeof value === 'string' ? value : ''
})

/** 回工作台 */
function goHome() {
  router.replace('/teaching')
}
</script>

<template>
  <div class="forbidden-page">
    <el-result icon="warning" title="403" sub-title="你没有访问这个页面的权限">
      <template #extra>
        <div class="forbidden-detail">
          <p v-if="from" class="forbidden-path">
            请求的地址：<code>{{ from }}</code>
          </p>
          <p class="forbidden-hint">如果确实需要访问，请联系管理员分配相应权限。</p>
        </div>
        <el-button type="primary" @click="goHome">返回工作台</el-button>
      </template>
    </el-result>
  </div>
</template>

<style scoped>
.forbidden-page {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  background-color: var(--el-bg-color-page);
}

.forbidden-detail {
  margin-bottom: 20px;
}

.forbidden-path {
  margin: 0 0 8px;
  font-size: 13px;
  color: var(--el-text-color-regular);
}

.forbidden-path code {
  padding: 2px 6px;
  border-radius: 3px;
  background-color: var(--el-fill-color);
  font-family: var(--el-font-family-mono, monospace);
}

.forbidden-hint {
  margin: 0;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
</style>
