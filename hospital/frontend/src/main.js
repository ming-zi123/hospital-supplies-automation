import { createApp } from 'vue'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'
import App from './App.vue'
import router from './router'

// 将根组件、路由与中文界面组件一起挂载到页面入口。
createApp(App).use(router).use(ElementPlus, { locale: zhCn }).mount('#app')
