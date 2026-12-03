import { defineStore } from 'pinia'
import { ref } from 'vue'

/**
 * 应用级状态。
 * 各业务模块的 store 后续按模块拆到 stores/ 下，例如 stores/user.ts、stores/exam.ts。
 */
export const useAppStore = defineStore('app', () => {
  const appTitle = ref(import.meta.env.VITE_APP_TITLE || 'CertiLearn')

  return { appTitle }
})
