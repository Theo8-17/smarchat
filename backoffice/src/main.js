import { createApp } from 'vue'
import App from './App.vue'
import SimulatorApp from './SimulatorApp.vue'
import './style.css'
import '@fontsource-variable/dm-sans'
import '@fontsource-variable/manrope'

createApp(window.location.pathname === '/simulateur' ? SimulatorApp : App).mount('#app')
