import { createPinia } from 'pinia'
import { createApp, h } from 'vue'

import { ElConfigProvider } from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
// 消息与确认框由脚本调用，不在模板组件解析范围内。
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'

import App from './App.vue'
import router from './router'
import './styles/main.css'
import './styles/stage2.css'
import './styles/stage3.css'
import './styles/stage4.css'
import './styles/stage5.css'
import './styles/market.css'

const app = createApp({
  render: () => h(ElConfigProvider, { locale: zhCn }, () => h(App)),
})
const pinia = createPinia()

app.use(pinia)
app.use(router)
app.mount('#app')
