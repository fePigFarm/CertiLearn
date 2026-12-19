import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'

import 'element-plus/dist/index.css'
import '@/styles/index.css'

import App from './App.vue'
import router from './router'
import { PERMISSION_DIRECTIVE_NAME, permissionDirective } from '@/directives/permission'

const app = createApp(App)

app.use(createPinia())
app.use(router)
// 骨架阶段全量引入 Element Plus；后续可换 unplugin-vue-components 按需引入
app.use(ElementPlus, { locale: zhCn })

/**
 * 注册按钮级权限指令。
 *
 * <p>必须在 {@code app.mount} 之前注册，否则首屏渲染时指令还不存在。
 * 注意 {@code app.use(createPinia())} 也要在之前——指令内部会用到 store。</p>
 */
app.directive(PERMISSION_DIRECTIVE_NAME, permissionDirective)

app.mount('#app')
