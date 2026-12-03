<script setup lang="ts">
const modules = ['后台账号', '角色与权限', '平台配置', '日志审计']
</script>

<template>
  <div class="page-container">
    <el-card shadow="never">
      <template #header>
        <span class="title">平台管理后台</span>
      </template>
      <el-alert
        title="骨架占位页面"
        type="info"
        :closable="false"
        description="此端用于平台级管理（账号、RBAC、配置），具体页面在需求确定后按业务模块补充。"
        show-icon
      />
      <div class="blocks">
        <el-tag v-for="item in modules" :key="item" size="large" type="info" effect="plain">
          {{ item }}
        </el-tag>
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.title {
  font-size: 16px;
  font-weight: 600;
}

.blocks {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 20px;
}
</style>
