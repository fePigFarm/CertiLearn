<script setup lang="ts">
const modules = ['考试体系', '教学体系', '商品与购物车', '订单与支付']
</script>

<template>
  <div class="page-container">
    <el-card shadow="never">
      <template #header>
        <span class="title">教学运营后台</span>
      </template>
      <el-alert
        title="骨架占位页面"
        type="info"
        :closable="false"
        description="此端用于教学内容的运营维护，具体页面在需求确定后按业务模块补充。"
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
