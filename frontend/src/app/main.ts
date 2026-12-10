import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { useAuthStore } from '@/entities/user'

import App from './App.vue'
import { router } from './router'
import './styles/main.css'

const app = createApp(App)
const pinia = createPinia()

app.use(pinia)
app.use(router)

void useAuthStore(pinia).checkAuth()

app.mount('#app')
