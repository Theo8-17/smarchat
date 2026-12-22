<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { ArrowLeft, BatteryFull, MessageSquareText, Send, Signal, Wifi } from '@lucide/vue'

const api = import.meta.env.VITE_API_URL || 'http://localhost:8080'
const token = ref(localStorage.getItem('smartchat-admin-token') || '')
const login = ref('')
const password = ref('')
const clients = ref([])
const selected = ref('')
const messages = ref([])
const draft = ref('')
const error = ref('')
const busy = ref(false)
const loading = ref(false)
const secretNext = ref(false)
const thread = ref(null)
const composer = ref(null)
const now = ref(new Date())
const clock = computed(() => time(now.value))
const client = computed(() => clients.value.find(c => String(c.idClient) === String(selected.value)))

function time(date) {
  const d = new Date(date || Date.now())
  return Number.isFinite(d.getTime()) ? new Intl.DateTimeFormat('fr-FR', { hour: '2-digit', minute: '2-digit' }).format(d) : '—'
}
async function scrollBottom() { await nextTick(); if (thread.value) thread.value.scrollTop = thread.value.scrollHeight }
async function request(path, options = {}) {
  const response = await fetch(api + path, { ...options, headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token.value}` } })
  if (response.status === 401) { token.value = ''; localStorage.removeItem('smartchat-admin-token'); throw new Error('Reconnectez-vous pour utiliser le simulateur.') }
  if (!response.ok) throw new Error('La demande a échoué. Vérifiez le backend et réessayez.')
  return response.status === 204 ? null : response.json()
}
async function loadClients() {
  loading.value = true; error.value = ''
  try {
    clients.value = await request('/api/admin/clients')
    const requested = new URLSearchParams(location.search).get('client')
    selected.value = clients.value.some(c => String(c.idClient) === requested) ? requested : String(clients.value[0]?.idClient || '')
  } catch (e) { error.value = e.message }
  finally { loading.value = false }
}
async function loadHistory() {
  messages.value = []; secretNext.value = false; draft.value = ''
  if (!selected.value || !token.value) return
  const id = selected.value
  loading.value = true; error.value = ''
  try {
    const history = await request(`/api/admin/simulation/clients/${id}/messages`)
    if (selected.value !== id) return
    messages.value = history.messages
    secretNext.value = history.attendCode
    await scrollBottom()
  } catch (e) { error.value = e.message }
  finally { loading.value = false }
}
watch(selected, loadHistory)
async function signIn() {
  busy.value = true; error.value = ''
  try {
    const r = await fetch(api + '/login', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ username: login.value, password: password.value }) })
    const auth = r.headers.get('Authorization')
    if (!r.ok || !auth) throw new Error('Identifiant ou mot de passe incorrect.')
    token.value = auth.replace(/^Bearer\s+/i, ''); localStorage.setItem('smartchat-admin-token', token.value)
    password.value = ''; await loadClients()
  } catch (e) { error.value = e.message }
  finally { busy.value = false }
}
async function send() {
  const text = draft.value.trim()
  if (!text || !selected.value || busy.value || loading.value) return
  busy.value = true; error.value = ''
  const id = selected.value, wasSecret = secretNext.value
  try {
    const result = await request(`/api/admin/simulation/clients/${id}/messages`, { method: 'POST', body: JSON.stringify({ contenu: text }) })
    localStorage.setItem('smartchat-simulation-updated', `${Date.now()}-${id}`)
    messages.value.push({ ...result.entrant, contenu: wasSecret ? '[Code masqué]' : result.entrant.contenu }, result.sortant)
    if (result.codeSimulation) messages.value.push({ idMessage: `otp-${Date.now()}`, typeMessage: 'SORTANT', contenu: `Code de simulation : ${result.codeSimulation}`, dateEnvoi: new Date(), special: true })
    draft.value = ''
    secretNext.value = result.attendCode
    await scrollBottom(); composer.value?.focus()
  } catch (e) { error.value = e.message }
  finally { busy.value = false }
}
function quickMenu() { draft.value = 'MENU'; send() }
onMounted(async () => { if (token.value) await loadClients() })
</script>

<template>
  <main class="sim-shell">
    <header class="sim-top"><a href="/" class="sim-brand"><span>S</span> SmartChat <small>BANKING</small></a><a href="/" class="back-link"><ArrowLeft :size="16" /> Backoffice</a></header>
    <div v-if="!token" class="sim-login">
      <h1>Connexion au simulateur</h1><p>Utilisez votre compte administrateur SmartChat.</p>
      <form @submit.prevent="signIn"><label>Identifiant<input v-model="login" autocomplete="username" required></label><label>Mot de passe<input v-model="password" type="password" autocomplete="current-password" required></label><button class="button primary" :disabled="busy">Se connecter</button></form>
      <p v-if="error" class="form-error" role="alert">{{ error }}</p>
    </div>
    <div v-else class="sim-layout">
      <aside class="sim-controls"><span class="sim-tag"><MessageSquareText :size="15" /> Simulation</span><h1>Messagerie de test</h1>
        <p>Écrivez comme un client pour tester les parcours SmartChat. Les échanges apparaissent dans le backoffice avec le canal Simulation.</p>
        <label>Client simulé<select v-model="selected" :disabled="busy || loading"><option value="" disabled>Choisir un client</option><option v-for="c in clients" :key="c.idClient" :value="String(c.idClient)">{{ c.prenom }} {{ c.nom }} · {{ c.telephone }}</option></select></label>
        <button class="sim-action" :disabled="!selected || busy || loading" @click="quickMenu">Envoyer MENU</button>
        <p class="sim-note">Aucun SMS réel n’est envoyé. Les codes de test sont visibles ici et masqués dans le backoffice.</p>
        <p v-if="error" class="form-error" role="alert">{{ error }}</p>
      </aside>
      <section class="phone" aria-label="Conversation de simulation">
        <div class="phone-status"><b>{{ clock }}</b><span><Signal :size="15" /><Wifi :size="15" /><BatteryFull :size="20" /></span></div>
        <header class="phone-header"><span class="phone-avatar">S</span><div><b>SmartChat Bank</b><small>SMS simulé</small></div></header>
        <div ref="thread" class="phone-thread" aria-live="polite">
          <div class="phone-day">{{ new Intl.DateTimeFormat('fr-FR', { dateStyle: 'long' }).format(now) }}</div>
          <p v-if="loading" class="phone-placeholder">Chargement…</p>
          <p v-else-if="!messages.length" class="phone-placeholder">{{ client ? 'Envoyez MENU pour commencer la conversation.' : 'Sélectionnez un client.' }}</p>
          <div v-for="m in messages" :key="m.idMessage" class="phone-row" :class="m.typeMessage === 'ENTRANT' ? 'sent' : 'received'">
            <div class="phone-bubble"><p>{{ m.contenu }}</p><small>{{ time(m.dateEnvoi) }}{{ m.special ? ' · Test' : '' }}</small></div>
          </div>
        </div>
        <form class="phone-compose" @submit.prevent="send"><input ref="composer" v-model="draft" :type="secretNext ? 'password' : 'text'" :placeholder="secretNext ? 'Saisir le code…' : 'Message texte · Simulation'" maxlength="500" autocomplete="off" :disabled="!selected || busy || loading" aria-label="Message à envoyer"><button :disabled="!draft.trim() || busy || loading || !selected" aria-label="Envoyer le message"><Send :size="17" /></button></form>
      </section>
    </div>
  </main>
</template>

<style scoped>
.sim-shell{min-height:100vh;background:#eef2ed;color:#203328}.sim-top{height:64px;padding:0 5%;display:flex;align-items:center;justify-content:space-between;background:#fff;border-bottom:1px solid #dce4dc}.sim-brand,.back-link{display:flex;align-items:center;gap:9px;text-decoration:none;color:#203328;font-weight:700}.sim-brand span{background:#244f36;color:white;width:34px;height:34px;display:grid;place-items:center}.sim-brand small{font-size:10px;color:#526159;letter-spacing:1px}.back-link{font-size:13px}.sim-layout{max-width:920px;margin:auto;display:grid;grid-template-columns:minmax(230px,1fr) minmax(320px,410px);gap:55px;align-items:center;padding:32px 24px}.sim-controls h1,.sim-login h1{font:700 30px 'Manrope Variable',sans-serif;letter-spacing:-1px;margin:13px 0}.sim-controls p,.sim-login p{font-size:14px;line-height:1.55;color:#526159}.sim-tag{display:inline-flex;align-items:center;gap:7px;background:#e2dced;color:#49365f;padding:6px 10px;font-size:12px;font-weight:700}.sim-controls label,.sim-login label{display:grid;gap:7px;margin:20px 0 12px;font-size:13px;font-weight:700}.sim-controls select,.sim-login input{min-width:0;width:100%;padding:11px;border:1px solid #bfcac1;background:#fff;color:#203328;font:inherit}.sim-action{border:1px solid #315d41;background:#fff;color:#244f36;padding:9px 13px;font-weight:700;cursor:pointer}.sim-action:disabled{opacity:.5}.sim-note{font-size:12px!important;border-left:3px solid #df8940;padding-left:12px}.phone{height:min(760px,calc(100vh - 105px));min-height:420px;display:flex;flex-direction:column;background:#101112;color:#f5f5f7;border:7px solid #292b2d;border-radius:30px;overflow:hidden;box-shadow:0 18px 45px #1d30242b}.phone-status{display:flex;justify-content:space-between;align-items:center;padding:12px 22px 5px;font-size:13px}.phone-status span{display:flex;align-items:center;gap:4px}.phone-header{display:flex;align-items:center;justify-content:center;gap:10px;padding:10px 15px 14px;border-bottom:1px solid #303134;background:#191a1b}.phone-avatar{width:38px;height:38px;border-radius:50%;display:grid;place-items:center;background:#514668;color:#fff;font-weight:700;font-size:19px}.phone-header div{display:grid;gap:2px}.phone-header b{font-size:15px}.phone-header small,.phone-day,.phone-placeholder{font-size:11px;color:#a6a7ad}.phone-thread{flex:1;overflow:auto;padding:10px 13px;min-height:0}.phone-day,.phone-placeholder{text-align:center;margin:12px 0}.phone-row{display:flex;margin:8px 0}.phone-row.sent{justify-content:flex-end}.phone-row.received{justify-content:flex-start}.phone-bubble{max-width:86%;padding:9px 12px;border-radius:15px;background:#303133;color:#fff}.sent .phone-bubble{background:#2878eb}.phone-bubble p{white-space:pre-wrap;overflow-wrap:anywhere;font-size:14px;line-height:1.4;margin:0}.phone-bubble small{display:block;font-size:9px;color:#d0d5dd;text-align:right;margin-top:4px}.phone-compose{display:flex;gap:8px;align-items:center;padding:12px;background:#191a1b;border-top:1px solid #303134}.phone-compose input{flex:1;min-width:0;background:#252628;border:1px solid #44464a;color:#fff;border-radius:18px;padding:10px 12px;font:inherit;font-size:13px}.phone-compose button{border:0;border-radius:50%;width:34px;height:34px;display:grid;place-items:center;background:#2878eb;color:#fff;cursor:pointer}.phone-compose button:disabled{opacity:.5}.sim-login{max-width:390px;margin:60px auto;padding:24px;background:#fff;border:1px solid #dce4dc}.sim-login form{display:grid}.sim-login label{margin:8px 0}.sim-login button{margin-top:14px}
@media(max-width:700px){.sim-top{height:50px;padding:0 14px}.sim-layout{display:flex;flex-direction:column;gap:12px;padding:14px}.sim-controls{width:100%}.sim-controls h1{font-size:21px;margin:6px 0}.sim-controls p:not(.form-error){display:none}.sim-controls label{margin:6px 0}.sim-action{font-size:12px;padding:6px 10px}.phone{width:100%;height:65vh;min-height:340px;border-width:4px;border-radius:20px}.sim-login{margin:20px 14px}}
</style>
