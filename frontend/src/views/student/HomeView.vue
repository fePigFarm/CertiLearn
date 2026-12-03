<script setup lang="ts">
const entries = [
  { title: '学员端', path: '/student', desc: '选课、学习、考试报名与订单' },
  { title: '教学运营后台', path: '/teaching', desc: '课程与教学内容维护' },
  { title: '平台管理后台', path: '/system', desc: '账号、角色权限与平台配置' },
]
</script>

<template>
  <div class="page-container">
    <el-card shadow="never">
      <template #header>
        <div class="header">
          <span class="title">CertiLearn</span>
          <span class="subtitle">职业资格考试在线培训平台</span>
        </div>
      </template>

      <p class="intro">
        这是项目骨架阶段的三端入口占位页面。学员端、教学运营后台、平台管理后台在同一个 Vue
        项目中分区，暂不拆分为多个前端工程。
      </p>

      <el-row :gutter="16">
        <el-col v-for="item in entries" :key="item.path" :xs="24" :sm="8">
          <router-link :to="item.path" class="entry">
            <el-card shadow="hover">
              <div class="entry-title">{{ item.title }}</div>
              <div class="entry-desc">{{ item.desc }}</div>
              <div class="entry-path">{{ item.path }}</div>
            </el-card>
          </router-link>
        </el-col>
      </el-row>
    </el-card>
  </div>
</template>

<style scoped>
.header {
  display: flex;
  align-items: baseline;
  gap: 12px;
}

.title {
  font-size: 20px;
  font-weight: 600;
}

.subtitle {
  color: var(--cl-color-text-secondary);
}

.intro {
  margin: 0 0 16px;
  color: var(--cl-color-text-secondary);
  line-height: 1.7;
}

.entry {
  display: block;
  margin-bottom: 16px;
}

.entry-title {
  font-size: 16px;
  font-weight: 600;
  margin-bottom: 8px;
}

.entry-desc {
  color: var(--cl-color-text-secondary);
  margin-bottom: 8px;
}

.entry-path {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
  color: var(--cl-color-primary);
}
</style>
