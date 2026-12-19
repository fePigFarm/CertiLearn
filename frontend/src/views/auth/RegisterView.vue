<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { getCaptcha, register } from '@/api/auth'

/**
 * 注册页。
 *
 * <h3>验证码的完整流程</h3>
 * <ol>
 *   <li>进页面时调 {@code GET /auth/captcha}，拿到 {@code captchaKey} 和图片 base64</li>
 *   <li>用户看图输入字符</li>
 *   <li>提交时把 {@code captchaKey} 和输入的字符一起发给后端</li>
 *   <li>后端用 key 去 Redis 取答案比对，<b>比对后立即删除</b></li>
 * </ol>
 *
 * <h3>为什么提交失败要刷新验证码</h3>
 * <p>后端校验后无论对错都会删除 Redis 记录（防止暴力尝试）。
 * 所以一次提交失败后，旧的 {@code captchaKey} 已经作废，
 * 前端必须重新获取，否则用户输对了也会失败。</p>
 *
 * <h3>为什么注册成功不直接登录</h3>
 * <p>后端注册接口不返回 token。让用户去登录页自己再输一次密码，
 * 能确认他记住了——否则下次登录才发现密码记错。</p>
 */

const router = useRouter()

const formRef = ref<FormInstance>()
const loading = ref(false)
const captchaLoading = ref(false)

const form = reactive({
  username: '',
  password: '',
  confirmPassword: '',
  nickname: '',
  captchaCode: '',
})

/** 验证码 key 与图片。图片是 base64，不带 data URI 前缀 */
const captchaKey = ref('')
const captchaImage = ref('')

/**
 * 密码确认校验。
 *
 * <p>用自定义 validator 而不是两次 required：需要在用户输入时实时比对，
 * 且提示要明确指出「两次输入不一致」。</p>
 */
const validateConfirmPassword = (_rule: unknown, value: string, callback: (e?: Error) => void) => {
  if (!value) {
    callback(new Error('请再次输入密码'))
  } else if (value !== form.password) {
    callback(new Error('两次输入的密码不一致'))
  } else {
    callback()
  }
}

const rules: FormRules = {
  username: [
    { required: true, message: '请输入账号', trigger: 'blur' },
    { min: 3, max: 50, message: '账号长度应为 3-50 个字符', trigger: 'blur' },
    {
      pattern: /^[a-zA-Z0-9_]+$/,
      message: '账号只能包含字母、数字和下划线',
      trigger: 'blur',
    },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 8, max: 72, message: '密码长度应为 8-72 个字符', trigger: 'blur' },
  ],
  confirmPassword: [{ required: true, validator: validateConfirmPassword, trigger: 'blur' }],
  nickname: [{ max: 50, message: '昵称不能超过 50 个字符', trigger: 'blur' }],
  captchaCode: [{ required: true, message: '请输入验证码', trigger: 'blur' }],
}

/**
 * 拉取验证码。
 *
 * <p>每次调用都会生成新的 key，旧的自动作废（Redis 里留着但前端已丢弃）。</p>
 */
async function refreshCaptcha() {
  captchaLoading.value = true
  try {
    const data = await getCaptcha()
    captchaKey.value = data.captchaKey
    captchaImage.value = data.imageBase64
    // 换图后清空输入，避免用户以为输的还是上一张
    form.captchaCode = ''
  } catch {
    ElMessage.error('验证码获取失败，请重试')
  } finally {
    captchaLoading.value = false
  }
}

/**
 * 提交注册。
 *
 * <p>成功后跳登录页。失败时刷新验证码——因为后端已经把它删了。</p>
 */
async function handleSubmit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    await register({
      username: form.username,
      password: form.password,
      nickname: form.nickname || undefined,
      captchaKey: captchaKey.value,
      captchaCode: form.captchaCode,
    })

    ElMessage.success('注册成功，请登录')
    await router.push('/login')
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '注册失败')
    // 验证码已被后端消费，必须换一张
    await refreshCaptcha()
  } finally {
    loading.value = false
  }
}

onMounted(refreshCaptcha)
</script>

<template>
  <div class="register-page">
    <el-card class="register-card">
      <template #header>
        <div class="register-header">
          <h2>注册账号</h2>
          <p>CertiLearn 职业资格考试在线培训平台</p>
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
            placeholder="字母、数字、下划线，3-50 字符"
            autocomplete="username"
            :disabled="loading"
          />
        </el-form-item>

        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="8-72 字符"
            show-password
            autocomplete="new-password"
            :disabled="loading"
          />
        </el-form-item>

        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input
            v-model="form.confirmPassword"
            type="password"
            placeholder="请再次输入密码"
            show-password
            autocomplete="new-password"
            :disabled="loading"
          />
        </el-form-item>

        <el-form-item label="昵称" prop="nickname">
          <el-input
            v-model="form.nickname"
            placeholder="可选，不填则使用账号"
            :disabled="loading"
          />
        </el-form-item>

        <el-form-item label="验证码" prop="captchaCode">
          <div class="captcha-row">
            <el-input
              v-model="form.captchaCode"
              placeholder="请输入图中字符"
              maxlength="10"
              :disabled="loading"
              @keyup.enter="handleSubmit"
            />
            <!--
              点击图片换一张。用 v-loading 让用户知道正在请求，
              否则点了没反应会重复点。
            -->
            <div v-loading="captchaLoading" class="captcha-image" @click="refreshCaptcha">
              <img
                v-if="captchaImage"
                :src="`data:image/png;base64,${captchaImage}`"
                alt="验证码"
              />
              <span v-else class="captcha-placeholder">点击获取</span>
            </div>
          </div>
        </el-form-item>

        <el-form-item>
          <el-button
            type="primary"
            class="register-button"
            :loading="loading"
            @click="handleSubmit"
          >
            注册
          </el-button>
        </el-form-item>

        <div class="register-footer">
          已有账号？
          <el-link type="primary" @click="router.push('/login')">去登录</el-link>
        </div>
      </el-form>
    </el-card>
  </div>
</template>

<style scoped>
.register-page {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  padding: 24px 0;
  background: linear-gradient(135deg, #f5f7fa 0%, #e4e9f2 100%);
}

.register-card {
  width: 420px;
}

.register-header {
  text-align: center;
}

.register-header h2 {
  margin: 0 0 4px;
  font-size: 22px;
  color: var(--el-text-color-primary);
}

.register-header p {
  margin: 0;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

/* 输入框和验证码图并排：输入框占满剩余空间，图片固定宽度 */
.captcha-row {
  display: flex;
  gap: 8px;
  width: 100%;
}

.captcha-row .el-input {
  flex: 1;
}

.captcha-image {
  width: 120px;
  height: 40px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--el-border-color);
  border-radius: var(--el-border-radius-base);
  cursor: pointer;
  overflow: hidden;
  background-color: #f5f7fa;
}

.captcha-image img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.captcha-placeholder {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.register-button {
  width: 100%;
}

.register-footer {
  text-align: center;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
</style>
