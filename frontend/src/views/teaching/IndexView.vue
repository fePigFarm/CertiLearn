<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { TEACHING_MENU } from '@/utils/menu'

/**
 * 教学运营后台工作台（首页）。
 *
 * <h3>为什么这里的数据从 menu.ts 派生，而不是自己再定义一份</h3>
 * <p>侧边栏已经渲染了完整的模块列表，首页如果自己再写一份「模块名 + 路径」，
 * 就会出现两处需要同步维护的数据。新增模块时忘了改首页，运营会看到侧边栏有、
 * 首页没有的矛盾现象。</p>
 *
 * <p>所以这里统一从 {@link TEACHING_MENU} 派生：首页只负责「换一种呈现方式」
 * （卡片 + 进度统计），不负责定义菜单结构。</p>
 */

const router = useRouter()

/** 所有模块平铺，用于统计与卡片渲染 */
const allItems = computed(() => TEACHING_MENU.flatMap((group) => group.items))

/** 已可用的模块 */
const availableItems = computed(() => allItems.value.filter((item) => item.available))

/** 建设进度 */
const progress = computed(() => {
  const total = allItems.value.length
  const done = availableItems.value.length
  return {
    done,
    total,
    percent: total === 0 ? 0 : Math.round((done / total) * 100),
  }
})

/** 按分组组织卡片，保留业务域的层次 */
const groupsWithCards = computed(() =>
  TEACHING_MENU.map((group) => ({
    title: group.title,
    items: group.items,
    availableCount: group.items.filter((item) => item.available).length,
  })),
)

function handleClick(path?: string) {
  if (path) {
    router.push(path)
  }
}
</script>

<template>
  <div class="page-container">
    <!-- 建设进度概览 -->
    <el-card shadow="never" class="progress-card">
      <div class="progress-head">
        <div>
          <div class="progress-title">V1.0 建设进度</div>
          <div class="progress-desc">已完成 {{ progress.done }} / {{ progress.total }} 个模块</div>
        </div>
        <el-tag type="info" effect="plain">{{ progress.percent }}%</el-tag>
      </div>
      <el-progress
        :percentage="progress.percent"
        :stroke-width="8"
        :show-text="false"
        class="progress-bar"
      />
    </el-card>

    <!-- 各业务域模块卡片 -->
    <el-card v-for="group in groupsWithCards" :key="group.title" shadow="never" class="group-card">
      <template #header>
        <div class="group-head">
          <span class="group-title">{{ group.title }}</span>
          <span class="group-count">{{ group.availableCount }} / {{ group.items.length }}</span>
        </div>
      </template>

      <div class="module-grid">
        <div
          v-for="item in group.items"
          :key="item.title"
          class="module-card"
          :class="{ 'is-ready': item.available }"
          @click="handleClick(item.path)"
        >
          <div class="module-name">
            {{ item.title }}
            <el-tag v-if="item.available" type="success" size="small" disable-transitions>
              可用
            </el-tag>
            <el-tag v-else type="info" size="small" disable-transitions>待开发</el-tag>
          </div>
          <div class="module-desc">{{ item.desc }}</div>
        </div>
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.progress-card {
  margin-bottom: 16px;
}

.progress-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 12px;
}

.progress-title {
  font-size: 15px;
  font-weight: 600;
}

.progress-desc {
  font-size: 13px;
  color: var(--el-text-color-secondary);
  margin-top: 4px;
}

.progress-bar {
  margin-top: 4px;
}

.group-card {
  margin-bottom: 16px;
}

.group-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.group-title {
  font-size: 15px;
  font-weight: 600;
}

.group-count {
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.module-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(180px, 1fr));
  gap: 12px;
}

.module-card {
  padding: 12px 14px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 6px;
  cursor: default;
  transition:
    border-color 0.15s ease,
    background-color 0.15s ease;
}

.module-card.is-ready {
  cursor: pointer;
}

.module-card.is-ready:hover {
  border-color: var(--el-color-primary);
  background-color: var(--el-color-primary-light-9);
}

.module-name {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  font-weight: 500;
}

.module-desc {
  margin-top: 6px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--el-text-color-secondary);
}
</style>
