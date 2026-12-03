import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'

import 'element-plus/dist/index.css'
import '@/styles/index.css'

import App from './App.vue'
import router from './router'

const app = createApp(App)

app.use(createPinia())
app.use(router)
// 骨架阶段全量引入 Element Plus；后续可换 unplugin-vue-components 按需引入
app.use(ElementPlus, { locale: zhCn })

app.mount('#app')
