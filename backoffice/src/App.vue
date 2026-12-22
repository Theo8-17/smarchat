<script setup>
import { computed, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import ConversationPanel from './ConversationPanel.vue'
import { ArrowUpRight, ChevronRight, ClipboardList, ContactRound, LayoutDashboard, Layers2, Menu, MessageSquareText, Pencil, Plus, RefreshCw, Search, Settings2, UserRound, X } from '@lucide/vue'

const API = import.meta.env.VITE_API_URL || 'http://localhost:8080'
const token = ref(localStorage.getItem('smartchat-admin-token') || '')
const admin = ref('')
const view = ref('dashboard')
const loading = ref(false)
const error = ref('')
const toast = ref('')
const search = ref('')
const filter = ref('Tous')
const clients = ref([])
const subscriptions = ref([])
const messages = ref([])
const offers = ref([])
const bankClients = ref([])
const stats = ref({ clients: 0, souscriptionsActives: 0, messages: 0, offres: 0 })
const dialog = ref('')
const menuOpen = ref(false)
const modalError = ref('')
const submitting = ref(false)
const resetClient = ref(null)
const resetPin = ref('')
const accounts = ref([])
const accountsError = ref('')
const passwordAccount = ref(null)
const passwordForm = reactive({ password: '', confirmation: '' })
const loginNotice = ref('')
const editing = ref(null)
const login = reactive({ username: '', password: '' })
const clientForm = reactive({ coreBankingId: '', nom: '', prenom: '', telephone: '', serviceActif: true, paysIso: 'CI', codePostal: '', smsBienvenueAutorise: false })
const offerForm = reactive({ nom: '', description: '', prix: 0, dureeJours: 30 })
const subscriptionForm = reactive({ clientId: '', offreId: '', dateDebut: new Date().toISOString().slice(0, 10) })
const subscriptionBankId = ref('')
const enrollment = reactive({ telephone: '', paysIso: 'CI', codePostal: '', smsBienvenueAutorise: false, pin: '' })
const selectedBank = computed(() => bankClients.value.find(c => c.coreBankingId === subscriptionBankId.value))
const selectedLocal = computed(() => clients.value.find(c => c.coreBankingId === subscriptionBankId.value))
let toastTimer
let sessionCheck = null
watch(dialog, value => {
  if (!value) { passwordForm.password = ''; passwordForm.confirmation = ''; resetPin.value = '' }
})

const nav = [
  { id: 'dashboard', label: 'Tableau de bord', icon: LayoutDashboard },
  { id: 'clients', label: 'Clients', icon: ContactRound },
  { id: 'subscriptions', label: 'Souscriptions', icon: ClipboardList },
  { id: 'messages', label: 'Messages', icon: MessageSquareText },
  { id: 'settings', label: 'Paramètres', icon: Settings2 },
]
const title = computed(() => nav.find(item => item.id === view.value)?.label || '')
const filteredClients = computed(() => clients.value.filter(c => {
  const query = search.value.trim().toLocaleLowerCase('fr')
  return !query || `${c.prenom} ${c.nom} ${c.telephone} ${c.coreBankingId}`.toLocaleLowerCase('fr').includes(query)
}))
const filteredSubscriptions = computed(() => subscriptions.value.filter(s => {
  const query = search.value.trim().toLocaleLowerCase('fr')
  const matchesText = !query || `${s.client} ${s.telephone} ${s.offre}`.toLocaleLowerCase('fr').includes(query)
  const statuses = { Active: 'ACTIVE', Suspendue: 'SUSPENDUE', 'Terminée': 'TERMINEE' }
  return matchesText && (filter.value === 'Tous' || s.statut === statuses[filter.value])
}))
const recentSubscriptions = computed(() => [...subscriptions.value].sort((a, b) => new Date(b.dateDebut) - new Date(a.dateDebut)).slice(0, 5))
const activeOffers = computed(() => offers.value.filter(o => o.statut === 'ACTIVE').length)

function flash(message) {
  toast.value = message
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => toast.value = '', 8000)
}
async function isSessionExpired(requestToken) {
  if (!requestToken || token.value !== requestToken) return false
  if (!sessionCheck || sessionCheck.token !== requestToken) {
    const promise = fetch(`${API}/api/admin/me`, { headers: { Authorization: `Bearer ${requestToken}` } })
      .then(response => response.status === 401)
      .catch(() => false)
    sessionCheck = { token: requestToken, promise }
  }
  const check = sessionCheck
  try { return await check.promise }
  finally { if (sessionCheck === check) sessionCheck = null }
}
async function request(path, options = {}) {
  const requestToken = token.value
  const headers = { 'Content-Type': 'application/json', ...(requestToken ? { Authorization: `Bearer ${requestToken}` } : {}), ...options.headers }
  let response
  try { response = await fetch(`${API}${path}`, { ...options, headers }) }
  catch { throw new Error('Backend inaccessible. Vérifiez que le serveur est démarré sur le port 8080.') }
  if (response.status === 401) {
    if (await isSessionExpired(requestToken)) {
      if (token.value === requestToken) signOut()
      throw new Error('Session expirée. Reconnectez-vous.')
    }
    throw new Error('Cette opération a été refusée. Votre session est conservée.')
  }
  if (response.status === 403) throw new Error('Accès refusé à cette opération.')
  if (!response.ok) {
    let message = `Erreur ${response.status}`
    try { const data = await response.json(); message = data.detail || data.message || data.error || message } catch {}
    throw new Error(message)
  }
  if (response.status === 204) return null
  const text = await response.text()
  return text ? JSON.parse(text) : null
}
async function signIn() {
  error.value = ''
  loading.value = true
  try {
    const response = await fetch(`${API}/login`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(login) })
    if (!response.ok) throw new Error(response.status === 401 ? 'Identifiant ou mot de passe incorrect.' : 'Connexion impossible. Vérifiez le serveur backend.')
    const authorization = response.headers.get('Authorization')
    if (!authorization) throw new Error('Le backend n’a pas renvoyé de jeton de connexion.')
    token.value = authorization.replace(/^Bearer\s+/i, '')
    loginNotice.value = ''
    localStorage.setItem('smartchat-admin-token', token.value)
    await loadData()
  } catch (e) { error.value = e.message; token.value = ''; localStorage.removeItem('smartchat-admin-token') }
  finally { loading.value = false }
}
function signOut() { token.value = ''; admin.value = ''; accounts.value = []; localStorage.removeItem('smartchat-admin-token') }
async function loadAccounts() {
  accountsError.value = ''
  try { accounts.value = await request('/api/admin/utilisateurs') }
  catch (e) { accounts.value = []; accountsError.value = e.message }
}
function openPasswordReset(account) {
  passwordAccount.value = account
  passwordForm.password = ''; passwordForm.confirmation = ''
  modalError.value = ''; dialog.value = 'password'
}
async function savePasswordReset() {
  if (submitting.value) return
  if (passwordForm.password !== passwordForm.confirmation) { modalError.value = 'Les mots de passe ne correspondent pas.'; return }
  submitting.value = true
  try {
    const account = passwordAccount.value
    await request(`/api/admin/utilisateurs/${account.id}/mot-de-passe`, { method: 'PATCH', body: JSON.stringify({ motDePasse: passwordForm.password }) })
    passwordForm.password = ''; passwordForm.confirmation = ''; dialog.value = ''
    if (account.login === admin.value) {
      signOut(); loginNotice.value = 'Mot de passe modifié. Reconnectez-vous avec le nouveau mot de passe.'
    } else flash('Mot de passe réinitialisé pour ' + account.login + '.')
  } catch (e) { modalError.value = e.message }
  finally { submitting.value = false }
}
async function loadData() {
  if (!token.value) return
  loading.value = true
  error.value = ''
  try {
    const [me, dashboard, clientData, subscriptionData, messageData, offerData, bankData] = await Promise.all([
      request('/api/admin/me'), request('/api/admin/dashboard'), request('/api/admin/clients'),
      request('/api/admin/souscriptions'), request('/api/admin/messages'), request('/api/admin/offres'), request('/api/admin/core-banking/clients'),
    ])
    admin.value = me.login
    stats.value = dashboard
    clients.value = clientData
    subscriptions.value = subscriptionData
    messages.value = messageData
    offers.value = offerData
    bankClients.value = bankData
    if (view.value === 'settings') await loadAccounts()
  } catch (e) { error.value = e.message }
  finally { loading.value = false }
}
function openClient(client = null) {
  modalError.value = ''
  editing.value = client
  delete clientForm.pin
  Object.assign(clientForm, client ? { coreBankingId: client.coreBankingId, nom: client.nom, prenom: client.prenom, telephone: client.telephone, serviceActif: client.serviceActif, paysIso: client.paysIso || 'CI', codePostal: client.codePostal || '', smsBienvenueAutorise: !!client.smsBienvenueAutorise } : { coreBankingId: '', nom: '', prenom: '', telephone: '', serviceActif: true, paysIso: 'CI', codePostal: '', smsBienvenueAutorise: false })
  dialog.value = 'client'
}
async function saveClient() {
  try {
    const path = editing.value ? `/api/admin/clients/${editing.value.idClient}` : '/api/admin/clients'
    const saved = await request(path, { method: editing.value ? 'PUT' : 'POST', body: JSON.stringify(clientForm) })
    dialog.value = ''; flash(editing.value ? 'Fiche client mise à jour.' : `Client ajouté · Contact ${saved.twilioContactStatut || 'en attente'} · SMS ${saved.welcomeSmsStatut || 'en attente'}`); await loadData()
  } catch (e) { modalError.value = e.message }
}
function selectBankClient() {
  const bank = bankClients.value.find(c => c.coreBankingId === clientForm.coreBankingId)
  if (bank) { clientForm.nom = bank.nom; clientForm.prenom = bank.prenom }
}
async function syncClient(client) {
  try {
    const result = await request(`/api/admin/clients/${client.idClient}/synchroniser`, { method: 'POST' })
    flash(`Contact ${result.twilioContactStatut} · SMS ${result.welcomeSmsStatut}`); await loadData()
  } catch (e) { error.value = e.message }
}
function openReset(client) {
  resetClient.value = client
  resetPin.value = ''
  modalError.value = ''
  dialog.value = 'reset'
}
async function resetAuthentication() {
  if (submitting.value) return
  submitting.value = true
  try {
    await request(`/api/admin/clients/${resetClient.value.idClient}/reinitialiser-authentification`, {
      method: 'POST', body: JSON.stringify({ pin: resetPin.value }),
    })
    resetPin.value = ''; dialog.value = ''
    flash('Authentification réinitialisée. Le client peut reprendre avec MENU.')
    await loadData()
  } catch (e) { modalError.value = e.message }
  finally { submitting.value = false }
}
function contactLabel(value) {
  if (!value) return 'À synchroniser'
  if (value === 'OPTIONNEL_DESACTIVE') return 'Facultatif désactivé'
  if (value === 'A_SYNCHRONISER') return 'À synchroniser'
  if (value === 'ERREUR_TWILIO_404' || value === 'CONTACT_API_INDISPONIBLE_404' || value === 'ACCES_PILOTE_REQUIS') return 'API Contacts indisponible'
  if (value === 'SYNCHRONISE') return 'Synchronisé'
  if (value === 'PAYS_REQUIS') return 'Pays requis'
  return value
}
function smsLabel(value) {
  return ({ DELIVERED: 'Livré', QUEUED: 'En file', EN_FILE: 'En file', SENT: 'Envoyé',
    FAILED: 'Échec', UNDELIVERED: 'Non livré', NON_AUTORISE: 'Sans accord', ACCORD_REQUIS: 'Accord requis',
    ERREUR_ENVOI: 'Erreur d’envoi' })[value] || value || 'Aucun envoi enregistré'
}
async function syncMessages() {
  try {
    await request('/api/admin/messages/synchroniser', { method: 'POST' })
    await loadData()
  } catch (e) { await loadData(); error.value = e.message }
}
async function toggleService(client) {
  try {
    await request(`/api/admin/clients/${client.idClient}/service`, { method: 'PATCH', body: JSON.stringify({ active: !client.serviceActif }) })
    flash(client.serviceActif ? 'Service désactivé.' : 'Service activé.'); await loadData()
  } catch (e) { error.value = e.message }
}
function openOffer(offer = null) {
  modalError.value = ''
  editing.value = offer
  Object.assign(offerForm, offer ? { nom: offer.nom, description: offer.description, prix: offer.prix, dureeJours: offer.dureeJours } : { nom: '', description: '', prix: 0, dureeJours: 30 })
  dialog.value = 'offer'
}
async function saveOffer() {
  try {
    const path = editing.value ? `/api/admin/offres/${editing.value.idOffre}` : '/api/admin/offres'
    await request(path, { method: editing.value ? 'PUT' : 'POST', body: JSON.stringify(offerForm) })
    dialog.value = ''; flash(editing.value ? 'Offre mise à jour.' : 'Offre créée.'); await loadData()
  } catch (e) { modalError.value = e.message }
}
async function toggleOffer(offer) {
  try {
    const statut = offer.statut === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE'
    await request(`/api/admin/offres/${offer.idOffre}/statut`, { method: 'PATCH', body: JSON.stringify({ statut }) })
    flash(statut === 'ACTIVE' ? 'Offre activée.' : 'Offre désactivée.'); await loadData()
  } catch (e) { error.value = e.message }
}
function openSubscription(client = null) {
  modalError.value = ''
  subscriptionForm.clientId = client?.idClient || ''
  subscriptionBankId.value = client?.coreBankingId || ''
  Object.assign(enrollment, { telephone: '', paysIso: 'CI', codePostal: '', smsBienvenueAutorise: false, pin: '' })
  subscriptionForm.offreId = ''
  subscriptionForm.dateDebut = new Date().toISOString().slice(0, 10)
  dialog.value = 'subscription'
}
async function saveSubscription() {
  if (submitting.value) return
  submitting.value = true
  modalError.value = ''
  try {
    if (!selectedLocal.value && selectedBank.value) {
      const bank = selectedBank.value
      const created = await request('/api/admin/clients', { method: 'POST', body: JSON.stringify({ ...bank, ...enrollment, serviceActif: true }) })
      clients.value.push(created)
      subscriptionForm.clientId = created.idClient
    } else if (selectedLocal.value) subscriptionForm.clientId = selectedLocal.value.idClient
    if (!subscriptionForm.clientId) throw new Error('Choisissez un client bancaire.')
    const saved = await request('/api/admin/souscriptions', { method: 'POST', body: JSON.stringify({ ...subscriptionForm, clientId: Number(subscriptionForm.clientId), offreId: Number(subscriptionForm.offreId), dateDebut: `${subscriptionForm.dateDebut}T00:00:00.000Z` }) })
    dialog.value = ''; flash(`Souscription confirmée : ${saved.offre} pour ${saved.client}.`); await loadData()
  } catch (e) { modalError.value = e.message }
  finally { submitting.value = false }
}
async function setSubscriptionStatus(subscription, statut) {
  try {
    await request(`/api/admin/souscriptions/${subscription.idSouscription}/statut`, { method: 'PATCH', body: JSON.stringify({ statut }) })
    flash(`Souscription ${statut === 'SUSPENDUE' ? 'suspendue' : statut === 'ACTIVE' ? 'réactivée' : 'terminée'}.`); await loadData()
  } catch (e) { error.value = e.message }
}
function date(value) { return value ? new Intl.DateTimeFormat('fr-FR', { dateStyle: 'medium' }).format(new Date(value)) : '—' }
function money(value) { return new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 0 }).format(value || 0) }
function initials(person) { return (person || 'SC').trim().split(/\s+/).slice(0, 2).map(part => part[0]).join('').toUpperCase() }
let syncTimer
function onSimulationUpdate(event) {
  if (event.key === 'smartchat-simulation-updated' && view.value === 'messages' && token.value) loadData()
}
watch(view, value => {
  search.value = ''
  filter.value = 'Tous'
  error.value = ''
  menuOpen.value = false
  if (!token.value) return
  if (value === 'messages') syncMessages()
  else loadData()
})
onMounted(async () => {
  window.addEventListener('storage', onSimulationUpdate)
  if (token.value) await loadData()
  syncTimer = setInterval(() => { if (view.value === 'messages' && token.value) syncMessages() }, 60000)
})
onUnmounted(() => { clearInterval(syncTimer); window.removeEventListener('storage', onSimulationUpdate) })
</script>

<template>
  <main v-if="!token" class="login-shell">
    <section class="login-brand">
      <a class="brand-lockup" href="#"><span class="brand-mark">S</span><span>SmartChat <small>BANKING</small></span></a>
      <div class="brand-message"><h1>Le service client,<br>en un seul endroit.</h1><p>Suivez les clients, les souscriptions et les échanges du service SmartChat.</p></div>
      <div class="login-foot"><span class="signal-dot"></span> Administration sécurisée <span class="foot-sep">·</span> Côte d’Ivoire</div>
      
    </section>
    <section class="login-panel">
      <form class="login-form" @submit.prevent="signIn">
        <h2>Connexion administrateur</h2><p class="login-lead">Connectez-vous avec votre compte administrateur SmartChat.</p>
        <p v-if="loginNotice" class="form-hint" role="status">{{ loginNotice }}</p>
        <label>Identifiant<input v-model="login.username" autocomplete="username" placeholder="Votre identifiant" required></label>
        <label>Mot de passe<input v-model="login.password" type="password" autocomplete="current-password" placeholder="Votre mot de passe" required></label>
        <p v-if="error" class="form-error">{{ error }}</p>
        <button class="button primary full" :disabled="loading">{{ loading ? 'Connexion…' : 'Se connecter' }} <span><ArrowUpRight :size="15" :stroke-width="1.8" /></span></button>
        <p class="login-note">L’accès est réservé aux comptes administrateurs déjà créés dans SmartChat.</p>
      </form>
      <p class="login-copyright">© {{ new Date().getFullYear() }} SmartChat Banking</p>
    </section>
  </main>

  <div v-else class="app-shell">
    <aside class="sidebar" :class="{ 'sidebar-open': menuOpen }">
      <a class="brand-lockup" href="#" @click.prevent="view = 'dashboard'; search = ''; error = ''; menuOpen = false"><span class="brand-mark">S</span><span>SmartChat <small>BANKING</small></span></a>
      <p class="nav-label">GESTION</p>
      <nav aria-label="Navigation principale">
      <button v-for="item in nav" :key="item.id" :class="['nav-link', { active: view === item.id }]" @click="view = item.id; search = ''; error = ''; menuOpen = false"><LayoutDashboard v-if="item.id === 'dashboard'" class="nav-icon" :size="17" /><ContactRound v-else-if="item.id === 'clients'" class="nav-icon" :size="17" /><ClipboardList v-else-if="item.id === 'subscriptions'" class="nav-icon" :size="17" /><MessageSquareText v-else-if="item.id === 'messages'" class="nav-icon" :size="17" /><Settings2 v-else class="nav-icon" :size="17" />{{ item.label }}<span v-if="item.id === 'subscriptions' && stats.souscriptionsActives" class="nav-count">{{ stats.souscriptionsActives }}</span></button>
      </nav>
      <div class="sidebar-bottom"><div class="workspace-status"><span class="signal-dot"></span><span><b>Backend connecté</b><small>API SmartChat · port 8080</small></span></div><button class="profile" @click="signOut"><span class="avatar avatar-purple">{{ initials(admin) }}</span><span><b>{{ admin || 'Administrateur' }}</b><small>Administrateur</small></span><span class="logout"><ArrowUpRight :size="15" :stroke-width="1.8" /></span></button></div>
    </aside>
    <section class="main-area">
      <header class="topbar"><button class="mobile-menu" @click="menuOpen = !menuOpen"><Menu :size="17" :stroke-width="1.8" /></button><div class="breadcrumbs">SmartChat <span>/</span> <b>{{ title }}</b></div><div class="topbar-right"><span class="today">{{ new Intl.DateTimeFormat('fr-FR', { dateStyle: 'full' }).format(new Date()) }}</span><span class="status-pill"><i></i> Service opérationnel</span></div></header>
      <main class="content">
        <div v-if="error" class="alert-error"><span>{{ error }}</span><button @click="error = ''" aria-label="Fermer"><X :size="16" :stroke-width="1.8" /></button></div>
        <div v-if="loading" class="loading-line"><span></span> Chargement des données…</div>

        <template v-if="view === 'dashboard'">
          <div class="page-heading"><div><h1>Bonjour, {{ admin || 'administrateur' }}.</h1><p>Voici l’activité du service SmartChat.</p></div><button class="button primary" @click="openSubscription()">Nouvelle souscription <span><Plus :size="15" :stroke-width="1.8" /></span></button></div>
          <section class="metric-grid">
            <article class="metric-card"><div class="metric-top"><span>Clients enregistrés</span><ContactRound class="metric-icon green-icon" :size="18" /></div><strong>{{ stats.clients }}</strong><small>Dans la base SmartChat</small></article>
            <article class="metric-card"><div class="metric-top"><span>Souscriptions actives</span><ClipboardList class="metric-icon orange-icon" :size="18" /></div><strong>{{ stats.souscriptionsActives }}</strong><small>Service en cours</small></article>
            <article class="metric-card"><div class="metric-top"><span>Messages traités</span><MessageSquareText class="metric-icon purple-icon" :size="18" /></div><strong>{{ stats.messages }}</strong><small>Historique des échanges</small></article>
            <article class="metric-card"><div class="metric-top"><span>Offres disponibles</span><Layers2 class="metric-icon green-icon" :size="18" /></div><strong>{{ activeOffers }}</strong><small>{{ offers.length }} offre(s) au total</small></article>
          </section>
          <section class="dashboard-grid">
            <article class="panel recent-panel"><div class="panel-heading"><div><h2>Souscriptions récentes</h2><p>Les dernières offres attribuées aux clients</p></div><button class="text-action" @click="view = 'subscriptions'">Tout voir <span><ChevronRight :size="15" :stroke-width="1.8" /></span></button></div>
              <div v-if="recentSubscriptions.length" class="table-wrap"><table><thead><tr><th>CLIENT</th><th>OFFRE</th><th>DATE DE DÉBUT</th><th>STATUT</th></tr></thead><tbody><tr v-for="s in recentSubscriptions" :key="s.idSouscription"><td><div class="person"><span class="avatar">{{ initials(s.client) }}</span><span><b>{{ s.client }}</b><small>{{ s.telephone }}</small></span></div></td><td>{{ s.offre }}</td><td>{{ date(s.dateDebut) }}</td><td><span :class="['status', s.statut.toLowerCase()]">{{ s.statut === 'ACTIVE' ? 'Active' : s.statut === 'SUSPENDUE' ? 'Suspendue' : 'Terminée' }}</span></td></tr></tbody></table></div>
              <div v-else class="empty-state"><span class="empty-symbol"><ArrowUpRight :size="15" :stroke-width="1.8" /></span><b>Pas encore de souscription</b><p>Attribuez une offre à un client pour la voir apparaître ici.</p><button class="button secondary" @click="openSubscription()">Créer une souscription</button></div>
            </article>
            <aside class="panel shortcuts"><div class="panel-heading"><div><h2>Accès rapides</h2><p>Les opérations courantes</p></div></div><button class="shortcut" @click="openClient()"><span class="shortcut-mark green-icon"><Plus :size="15" :stroke-width="1.8" /></span><span><b>Ajouter un client</b><small>Créer une fiche client</small></span><span class="shortcut-arrow"><ChevronRight :size="15" :stroke-width="1.8" /></span></button><button class="shortcut" @click="openSubscription()"><span class="shortcut-mark orange-icon"><ArrowUpRight :size="15" :stroke-width="1.8" /></span><span><b>Créer une souscription</b><small>Associer un client à une offre</small></span><span class="shortcut-arrow"><ChevronRight :size="15" :stroke-width="1.8" /></span></button><button class="shortcut" @click="view = 'settings'"><span class="shortcut-mark purple-icon"><Layers2 :size="18" :stroke-width="1.8" /></span><span><b>Gérer les offres</b><small>{{ activeOffers }} offre(s) active(s)</small></span><span class="shortcut-arrow"><ChevronRight :size="15" :stroke-width="1.8" /></span></button><div class="info-note"><span class="note-bar"></span><p>Les paiements sont suivis directement par l’administration. SmartChat gère ici les offres et les souscriptions.</p></div></aside>
          </section>
        </template>

        <template v-else-if="view === 'clients'">
          <div class="page-heading"><div><h1>Clients</h1><p>Consultez et gérez les clients inscrits au service.</p></div><button class="button primary" @click="openClient()"><span><Plus :size="15" :stroke-width="1.8" /></span> Ajouter un client</button></div>
          <section class="panel list-panel"><div class="toolbar"><label class="searchbox"><span><Search :size="17" :stroke-width="1.8" /></span><input v-model="search" placeholder="Rechercher un nom, numéro ou identifiant…"></label><span class="result-count">{{ filteredClients.length }} client(s)</span></div>
            <div v-if="filteredClients.length" class="table-wrap"><table><thead><tr><th>CLIENT</th><th>TÉLÉPHONE</th><th>IDENTIFIANT BANCAIRE</th><th>SERVICE</th><th>SOUSCRIPTION</th><th>ACTIONS</th></tr></thead><tbody><tr v-for="client in filteredClients" :key="client.idClient"><td><div class="person"><span class="avatar" :class="client.serviceActif ? '' : 'avatar-muted'">{{ initials(`${client.prenom} ${client.nom}`) }}</span><span><b>{{ client.prenom }} {{ client.nom }}</b><small>Client depuis {{ date(client.dateActivation) }}</small></span></div></td><td class="strong-cell">{{ client.telephone }}</td><td class="mono">{{ client.coreBankingId }}<small class="subline">Twilio {{ contactLabel(client.twilioContactStatut) }}</small><small class="subline">SMS {{ smsLabel(client.welcomeSmsStatut) }}</small></td><td><button :class="['status-toggle', client.serviceActif ? 'enabled' : 'disabled']" @click="toggleService(client)"><i></i>{{ client.serviceActif ? 'Activé' : 'Désactivé' }}</button></td><td>{{ subscriptions.find(s => s.clientId === client.idClient && s.statut === 'ACTIVE')?.offre || '—' }}</td><td><div class="row-actions"><button class="icon-button" title="Réinitialiser l’authentification" aria-label="Réinitialiser l’authentification" @click="openReset(client)"><UserRound :size="15" /></button><button class="icon-button" title="Souscrire à une offre" @click="openSubscription(client)"><ArrowUpRight :size="15" :stroke-width="1.8" /></button><button class="icon-button" title="Synchroniser avec Twilio" @click="syncClient(client)"><RefreshCw :size="15" /></button><button class="icon-button" title="Modifier la fiche" @click="openClient(client)"><Pencil :size="15" :stroke-width="1.8" /></button></div></td></tr></tbody></table></div>
            <div v-else class="empty-state"><span class="empty-symbol"><ContactRound :size="18" :stroke-width="1.8" /></span><b>Aucun client trouvé</b><p>Essayez une autre recherche ou ajoutez une nouvelle fiche.</p><button class="button secondary" @click="openClient()">Ajouter un client</button></div>
          </section>
        </template>

        <template v-else-if="view === 'subscriptions'">
          <div class="page-heading"><div><h1>Souscriptions</h1><p>Attribuez une offre à un client et suivez son statut.</p></div><button class="button primary" @click="openSubscription()"><span><Plus :size="15" :stroke-width="1.8" /></span> Nouvelle souscription</button></div>
          <section class="panel list-panel"><div class="toolbar"><label class="searchbox"><span><Search :size="17" :stroke-width="1.8" /></span><input v-model="search" placeholder="Rechercher un client ou une offre…"></label><div class="toolbar-right"><select v-model="filter" aria-label="Filtrer par statut"><option>Tous</option><option>Active</option><option>Suspendue</option><option>Terminée</option></select><span class="result-count">{{ filteredSubscriptions.length }} résultat(s)</span></div></div>
            <div v-if="filteredSubscriptions.length" class="table-wrap"><table><thead><tr><th>CLIENT</th><th>OFFRE</th><th>DÉBUT</th><th>FIN PRÉVUE</th><th>STATUT</th><th>ACTIONS</th></tr></thead><tbody><tr v-for="s in filteredSubscriptions" :key="s.idSouscription"><td><div class="person"><span class="avatar">{{ initials(s.client) }}</span><span><b>{{ s.client }}</b><small>{{ s.telephone }}</small></span></div></td><td><b>{{ s.offre }}</b><small class="subline">{{ s.dureeJours }} jours · {{ money(s.prix) }} XOF</small></td><td>{{ date(s.dateDebut) }}</td><td>{{ date(s.dateFin) }}</td><td><span :class="['status', s.statut.toLowerCase()]">{{ s.statut === 'ACTIVE' ? 'Active' : s.statut === 'SUSPENDUE' ? 'Suspendue' : 'Terminée' }}</span></td><td><div class="row-actions"><button v-if="s.statut === 'ACTIVE'" class="text-action small-action" @click="setSubscriptionStatus(s, 'SUSPENDUE')">Suspendre</button><button v-else-if="s.statut === 'SUSPENDUE'" class="text-action small-action" @click="setSubscriptionStatus(s, 'ACTIVE')">Réactiver</button><button v-if="s.statut !== 'TERMINEE'" class="icon-button danger-icon" title="Terminer" @click="setSubscriptionStatus(s, 'TERMINEE')"><X :size="16" :stroke-width="1.8" /></button></div></td></tr></tbody></table></div>
            <div v-else class="empty-state"><span class="empty-symbol"><ArrowUpRight :size="15" :stroke-width="1.8" /></span><b>Aucune souscription</b><p>Une souscription associe un client à une offre disponible.</p><button class="button secondary" @click="openSubscription()">Créer une souscription</button></div>
          </section>
          <div class="info-note wide-note"><span class="note-bar"></span><p>Aucun paiement n’est encaissé dans cet espace. Les paiements et encaissements restent gérés directement par l’administration.</p></div>
        </template>

        <template v-else-if="view === 'messages'">
          <div class="page-heading"><div><h1>Messages</h1><p>Historique des échanges, regroupé par client et canal.</p></div><div class="message-actions"><a class="button primary" href="/simulateur" target="_blank" rel="noopener">Ouvrir le simulateur <ArrowUpRight :size="15" /></a><button class="button secondary" @click="syncMessages"><RefreshCw :size="15" /> Actualiser</button></div></div>
          <ConversationPanel :messages="messages" />
        </template>

        <template v-else-if="view === 'settings'">
          <div class="page-heading"><div><h1>Paramètres</h1><p>Créez les offres qui pourront être attribuées aux clients.</p></div><button class="button primary" @click="openOffer()"><span><Plus :size="15" :stroke-width="1.8" /></span> Créer une offre</button></div>
          <section class="panel account-panel">
            <div class="panel-heading"><div><h2>Comptes administrateurs</h2><p>Réinitialisez le mot de passe d’un compte autorisé.</p></div></div>
            <p v-if="accountsError" class="form-error" role="alert">{{ accountsError }}</p>
            <div v-else-if="accounts.length" class="account-list">
              <div v-for="account in accounts" :key="account.id" class="account-row">
                <span><b>{{ account.prenom || '' }} {{ account.nom || account.login }}</b><small>{{ account.login }} · {{ account.role }}</small></span>
                <button class="button secondary" @click="openPasswordReset(account)">Réinitialiser le mot de passe</button>
              </div>
            </div>
            <p v-else class="form-hint">Aucun compte administrateur à afficher.</p>
          </section>
          <section class="settings-intro"><div><span class="intro-symbol"><Layers2 :size="18" :stroke-width="1.8" /></span><div><b>Offres de souscription</b><p>Définissez un nom, un tarif indicatif et une durée. L’encaissement n’est pas géré ici.</p></div></div><span class="intro-count">{{ activeOffers }} active(s)</span></section>
          <section v-if="offers.length" class="offer-grid"><article v-for="offer in offers" :key="offer.idOffre" class="offer-card"><div class="offer-head"><span class="offer-code">OFFRE · {{ String(offer.idOffre).padStart(3, '0') }}</span><button class="icon-button" title="Modifier l’offre" @click="openOffer(offer)"><Pencil :size="15" :stroke-width="1.8" /></button></div><h2>{{ offer.nom }}</h2><p class="offer-description">{{ offer.description || 'Offre SmartChat' }}</p><div class="offer-price"><strong>{{ money(offer.prix) }}</strong><span>XOF <i>/ {{ offer.dureeJours }} jours</i></span></div><div class="offer-footer"><span :class="['status', offer.statut === 'ACTIVE' ? 'active' : 'inactive']">{{ offer.statut === 'ACTIVE' ? 'Disponible' : 'Désactivée' }}</span><button class="text-action small-action" @click="toggleOffer(offer)">{{ offer.statut === 'ACTIVE' ? 'Désactiver' : 'Activer' }} <span><ChevronRight :size="15" :stroke-width="1.8" /></span></button></div></article><button class="offer-add" @click="openOffer()"><span><Plus :size="15" :stroke-width="1.8" /></span><b>Créer une nouvelle offre</b><small>Les offres disponibles pourront être souscrites aux clients.</small></button></section>
          <div v-else class="empty-state panel"><span class="empty-symbol"><Layers2 :size="18" :stroke-width="1.8" /></span><b>Aucune offre créée</b><p>Créez une première offre pour pouvoir démarrer les souscriptions.</p><button class="button primary" @click="openOffer()">Créer une offre</button></div>
        </template>
      </main>
    </section>

    <div v-if="dialog" class="modal-backdrop" @click.self="dialog = ''" @keydown.esc="dialog = ''"><section class="modal" role="dialog" aria-modal="true">
      <div class="modal-heading"><div><h2>{{ dialog === 'password' ? 'Réinitialiser le mot de passe' : dialog === 'reset' ? 'Réinitialiser l’authentification' : dialog === 'client' ? (editing ? 'Modifier le client' : 'Ajouter un client') : dialog === 'offer' ? (editing ? 'Modifier l’offre' : 'Créer une offre') : 'Nouvelle souscription' }}</h2></div><button class="icon-button close-button" @click="dialog = ''; passwordForm.password = ''; passwordForm.confirmation = ''; resetPin = ''" aria-label="Fermer"><X :size="16" :stroke-width="1.8" /></button></div>
      <p v-if="modalError" class="form-error">{{ modalError }}</p>
      <form v-if="dialog === 'client'" class="modal-form" @submit.prevent="saveClient">
        <label>Client bancaire (mock)
          <select v-model="clientForm.coreBankingId" @change="selectBankClient" required>
            <option value="" disabled>Choisir un client bancaire</option>
            <option v-for="bank in bankClients" :key="bank.coreBankingId" :value="bank.coreBankingId">{{ bank.prenom }} {{ bank.nom }} · {{ bank.coreBankingId }}</option>
          </select>
        </label>
        <div class="field-row"><label>Prénom<input v-model="clientForm.prenom" required></label><label>Nom<input v-model="clientForm.nom" required></label></div>
        <label v-if="!editing">PIN initial (4 à 6 chiffres)<input v-model="clientForm.pin" type="password" inputmode="numeric" pattern="[0-9]{4,6}" minlength="4" maxlength="6" autocomplete="new-password" required></label>
        <label>Téléphone international<input v-model="clientForm.telephone" type="tel" placeholder="+2250153863592" required></label>
        <div class="field-row"><label>Pays (ISO)<input v-model="clientForm.paysIso" maxlength="2" required></label><label>Code postal<input v-model="clientForm.codePostal" placeholder="Pour Contact API"></label></div>
        <label class="checkbox-row"><input v-model="clientForm.serviceActif" type="checkbox"><span>Activer le service SmartChat</span></label>
        <label class="checkbox-row"><input v-model="clientForm.smsBienvenueAutorise" type="checkbox"><span>Le client a accepté le SMS de bienvenue</span></label>
        <p class="form-hint">Le contact est synchronisé si le pilote Twilio et les données postales sont disponibles. Le SMS part à la création avec accord du client.</p>
        <div v-if="editing" class="form-hint">Contact {{ editing.twilioContactStatut || 'non synchronisé' }} · SMS {{ editing.welcomeSmsStatut || 'non envoyé' }}</div>
        <div class="modal-actions"><button type="button" class="button secondary" @click="dialog = ''">Annuler</button><button class="button primary">{{ editing ? 'Enregistrer' : 'Ajouter le client' }}</button></div>
      </form>
      <form v-else-if="dialog === 'offer'" class="modal-form" @submit.prevent="saveOffer"><label>Nom de l’offre<input v-model="offerForm.nom" placeholder="Ex. Essentiel" required></label><label>Description<textarea v-model="offerForm.description" rows="3" placeholder="Décrivez ce que comprend l’offre"></textarea></label><div class="field-row"><label>Tarif indicatif (XOF)<input v-model.number="offerForm.prix" type="number" min="0" step="1" required></label><label>Durée (jours)<input v-model.number="offerForm.dureeJours" type="number" min="1" required></label></div><p class="form-hint">Ce tarif est informatif. Le paiement est géré en dehors de cet espace.</p><div class="modal-actions"><button type="button" class="button secondary" @click="dialog = ''">Annuler</button><button class="button primary">{{ editing ? 'Enregistrer' : 'Créer l’offre' }}</button></div></form>
      <form v-else-if="dialog === 'password'" class="modal-form" @submit.prevent="savePasswordReset">
        <p class="form-hint">Compte · {{ passwordAccount.login }}</p>
        <label>Nouveau mot de passe<input v-model="passwordForm.password" type="password" autocomplete="new-password" minlength="8" required></label>
        <label>Confirmer le mot de passe<input v-model="passwordForm.confirmation" type="password" autocomplete="new-password" minlength="8" required></label>
        <p class="form-hint">Les sessions de ce compte seront invalidées.</p>
        <div class="modal-actions"><button type="button" class="button secondary" @click="passwordForm.password = ''; passwordForm.confirmation = ''; dialog = ''">Annuler</button><button class="button primary" :disabled="submitting">Réinitialiser</button></div>
      </form>
      <form v-else-if="dialog === 'reset'" class="modal-form" @submit.prevent="resetAuthentication">
        <p class="form-hint">{{ resetClient.prenom }} {{ resetClient.nom }} · {{ resetClient.telephone }}</p>
        <label>Nouveau PIN (4 à 6 chiffres)<input v-model="resetPin" type="password" inputmode="numeric" pattern="[0-9]{4,6}" minlength="4" maxlength="6" autocomplete="new-password" required></label>
        <p class="form-hint">Les sessions et codes OTP en cours seront invalidés. Le client pourra recommencer avec MENU. La fiche et les souscriptions seront conservées.</p>
        <div class="modal-actions"><button type="button" class="button secondary" @click="resetPin = ''; dialog = ''">Annuler</button><button class="button primary" :disabled="submitting">Réinitialiser</button></div>
      </form>
      <form v-else class="modal-form" @submit.prevent="saveSubscription">
        <label>Client bancaire
          <select v-model="subscriptionBankId" required>
            <option value="" disabled>Choisir un client bancaire</option>
            <option v-for="bank in bankClients" :key="bank.coreBankingId" :value="bank.coreBankingId">{{ bank.prenom }} {{ bank.nom }} · {{ bank.coreBankingId }}</option>
          </select>
        </label>
        <template v-if="selectedBank && !selectedLocal">
          <p class="form-hint">Ce client bancaire sera ajouté à SmartChat avant la souscription.</p>
          <label>PIN initial (4 à 6 chiffres)<input v-model="enrollment.pin" type="password" inputmode="numeric" pattern="[0-9]{4,6}" minlength="4" maxlength="6" autocomplete="new-password" required></label>
          <label>Téléphone international<input v-model="enrollment.telephone" type="tel" placeholder="+2250153863592" required></label>
          <div class="field-row"><label>Pays (ISO)<input v-model="enrollment.paysIso" maxlength="2" required></label><label>Code postal<input v-model="enrollment.codePostal" placeholder="Pour Contact API"></label></div>
          <label class="checkbox-row"><input v-model="enrollment.smsBienvenueAutorise" type="checkbox"><span>Le client a accepté le SMS de bienvenue</span></label>
        </template>
        <label>Offre<select v-model="subscriptionForm.offreId" required><option value="" disabled>Choisir une offre</option><option v-for="offer in offers.filter(o => o.statut === 'ACTIVE')" :key="offer.idOffre" :value="offer.idOffre">{{ offer.nom }} · {{ money(offer.prix) }} XOF / {{ offer.dureeJours }} jours</option></select></label>
        <label>Date de début<input v-model="subscriptionForm.dateDebut" type="date" required></label>
        <div v-if="!activeOffers" class="form-warning">Créez une offre active dans Paramètres.</div>
        <p class="form-hint">La date de fin est calculée selon la durée de l’offre.</p>
        <div class="modal-actions"><button type="button" class="button secondary" :disabled="submitting" @click="dialog = ''">Annuler</button><button class="button primary" :disabled="submitting || !bankClients.length || !activeOffers">{{ submitting ? 'Enregistrement…' : 'Confirmer la souscription' }}</button></div>
      </form>
    </section></div>
    <Transition><div v-if="toast" class="toast" role="status" aria-live="polite"><span>✓</span>{{ toast }}<button class="toast-close" aria-label="Fermer la confirmation" @click="toast = ''">×</button></div></Transition>
  </div>
</template>
