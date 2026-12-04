<script setup lang="ts">
import { useRouter } from 'vue-router'

/**
 * 教学运营后台首页。
 *
 * <p>V1.0 逐模块建设，这里列出规划中的模块，已完成的做成可点击入口，
 * 未完成的置灰显示，让运营能看清整体进度。</p>
 */

const router = useRouter()

interface ModuleEntry {
  title: string
  desc: string
  path?: string
}

const modules: ModuleEntry[] = [
  {
    title: '考试项目',
    desc: '维护职业资格考试项目、主推年度与展示状态',
    path: '/teaching/exam/projects',
  },
  { title: '考试年度', desc: '维护各项目每年的考试安排与报名状态' },
  { title: '考试科目', desc: '维护科目与年度科目快照' },
  { title: '专业', desc: '维护年度科目下的专业范围' },
  { title: '讲师', desc: '维护自营与外部合作讲师档案' },
  { title: '课程与版本', desc: '维护课程、课程版本与年度科目关联' },
  { title: '章节与课时', desc: '维护课程目录结构与视频资源' },
  { title: '商品', desc: '维护单科与套餐商品、销售状态' },
  { title: '订单与退款', desc: '查看订单、处理模拟退款' },
]

function handleClick(item: ModuleEntry) {
  if (item.path) {
    router.push(item.path)
  }
}
</script>

<template>
  <div class="page-container">
    <el-card shadow="never">
      <template #header>
        <span class="card-title">教学运营后台</span>
      </template>

      <el-alert
        title="V1.0 建设中"
        type="info"
        :closable="false"
        description="按业务模块逐个建设，已完成的可点击进入，灰色为待开发模块。"
        show-icon
        class="intro"
      />

      <el-row :gutter="16">
        <el-col v-for="item in modules" :key="item.title" :xs="24" :sm="12" :md="8">
          <el-card
            shadow="hover"
            class="module-card"
            :class="{ 'is-ready': !!item.path }"
            @click="handleClick(item)"
          >
            <div class="module-title">
              {{ item.title }}
              <el-tag v-if="item.path" type="success" size="small" disable-transitions>
                可用
              </el-tag>
              <el-tag v-else type="info" size="small" disable-transitions>待开发</el-tag>
            </div>
            <div class="module-desc">{{ item.desc }}</div>
          </el-card>
        </el-col>
      </el-row>
    </el-card>
  </div>
</template>

<style scoped>
.card-title {
  font-size: 16px;
  font-weight: 600;
}

.intro {
  margin-bottom: 20px;
}

.module-card {
  margin-bottom: 16px;
  cursor: default;
  transition:
    transform 0.15s ease,
    box-shadow 0.15s ease;
}

.module-card.is-ready {
  cursor: pointer;
}

.module-card.is-ready:hover {
  transform: translateY(-2px);
}

.module-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 15px;
  font-weight: 600;
  margin-bottom: 8px;
}

.module-desc {
  font-size: 13px;
  color: var(--el-text-color-secondary);
  line-height: 1.6;
}
</style>
