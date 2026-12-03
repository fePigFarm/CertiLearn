<script setup lang="ts"></script>

<template>
  <div class="page-container">
    <el-result icon="warning" title="404" sub-title="页面不存在">
      <template #extra>
        <router-link to="/student">
          <el-button type="primary">返回首页</el-button>
        </router-link>
      </template>
    </el-result>
  </div>
</template>
