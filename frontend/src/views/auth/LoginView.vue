<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { login } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'

/**
 * 登录页。
 *
 * <h3>为什么 API 调用写在页面而不是 store 里</h3>
 * <p>项目的 boundaries 规则规定 store 不能依赖 api。分工是：
 * 页面发起请求 → 拿到结果 → 交给 store 保存。</p>
 *
 * <h3>为什么表单校验和业务校验分开</h3>
 * <p>表单校验（非空、长度）在提交前就能发现，直接标红对应字段，用户不用等网络往返。
 * 业务校验（账号密码是否正确）必须由后端判断，前端无法也不该知道。</p>
 *
 * <h3>为什么失败提示统一为「账号或密码错误」</h3>
 * <p>后端已经统一了提示文案，前端不要再加判断去区分「用户不存在」和「密码错误」。
 * 分开提示会让攻击者能枚举出哪些账号真实存在。</p>
 */

const router = useRouter()
const authStore = useAuthStore()

const formRef = ref<FormInstance>()
const loading = ref(false)

const form = reactive({
  username: '',
  password: '',
})

const rules: FormRules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

/**
 * 提交登录。
 *
 * <p>成功后跳转逻辑：</p>
 * <ul>
 *   <li>有 {@code redirect} 查询参数（被守卫拦下来的）→ 回到原页面</li>
 *   <li>否则进教学运营后台</li>
 * </ul>
 */
async function handleSubmit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    const vo = await login({ username: form.username, password: form.password })
    authStore.applyLogin(vo)
    ElMessage.success('登录成功')

    const redirect = router.currentRoute.value.query.redirect
    const target = typeof redirect === 'string' ? redirect : '/teaching'
    await router.replace(target)
  } catch (e) {
    // 后端返回的业务错误（如「账号或密码错误」）在拦截器里已转成 Error
    ElMessage.error(e instanceof Error ? e.message : '登录失败')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <el-card class="login-card">
      <template #header>
        <div class="login-header">
          <h2>CertiLearn</h2>
          <p>职业资格考试在线培训平台</p>
        </div>
      </template>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-position="top"
        @submit.prevent="handleSubmit"
      >
        <el-form-item label="账号" prop="username">
          <el-input
            v-model="form.username"
            placeholder="请输入账号"
            autocomplete="username"
            :disabled="loading"
          />
        </el-form-item>

        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="请输入密码"
            show-password
            autocomplete="current-password"
            :disabled="loading"
            @keyup.enter="handleSubmit"
          />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" class="login-button" :loading="loading" @click="handleSubmit">
            登录
          </el-button>
        </el-form-item>

        <div class="login-footer">
          还没有账号？
          <el-link type="primary" @click="router.push('/register')">立即注册</el-link>
        </div>
      </el-form>
    </el-card>
  </div>
</template>

<style scoped>
.login-page {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  background: linear-gradient(135deg, #f5f7fa 0%, #e4e9f2 100%);
}

.login-card {
  width: 400px;
}

.login-header {
  text-align: center;
}

.login-header h2 {
  margin: 0 0 4px;
  font-size: 22px;
  color: var(--el-text-color-primary);
}

.login-header p {
  margin: 0;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.login-button {
  width: 100%;
}

.login-footer {
  text-align: center;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
</style>
