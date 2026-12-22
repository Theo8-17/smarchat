<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { ArrowLeft, MessageSquareText, Search } from '@lucide/vue'

const props = defineProps({ messages: { type: Array, default: () => [] } })
const query = ref('')
const selected = ref('')
const mobileThread = ref(false)
const thread = ref(null)

function timestamp(message) {
  const value = new Date(message.dateEnvoi || 0).getTime()
  return Number.isFinite(value) ? value : 0
}
const conversations = computed(() => {
  const groups = new Map()
  for (const message of props.messages) {
    const phone = message.telephone || `inconnu-${message.idMessage}`
    const channel = (message.canal || 'SMS').toUpperCase()
    const key = `${phone}|${channel}`
    if (!groups.has(key)) groups.set(key, { key, phone: message.telephone, name: message.client || 'Contact externe', channel, messages: [] })
    groups.get(key).messages.push(message)
  }
  return [...groups.values()].map(group => {
    group.messages.sort((a, b) => timestamp(a) - timestamp(b) || a.idMessage - b.idMessage)
    group.last = group.messages[group.messages.length - 1]
    return group
  }).sort((a, b) => timestamp(b.last) - timestamp(a.last))
})
const visible = computed(() => {
  const q = query.value.trim().toLocaleLowerCase('fr')
  return conversations.value.filter(c => !q || [c.name, c.phone, c.channel, ...c.messages.map(m => m.contenu)]
    .some(value => (value || '').toLocaleLowerCase('fr').includes(q)))
})
const current = computed(() => visible.value.find(c => c.key === selected.value) || visible.value[0] || null)
function choose(conversation) { selected.value = conversation.key; mobileThread.value = true }
function initials(name) { return (name || 'SC').trim().split(/\s+/).slice(0, 2).map(s => s[0]).join('').toUpperCase() }
function dateLabel(value) {
  if (!value || !Number.isFinite(new Date(value).getTime())) return 'Date inconnue'
  return new Intl.DateTimeFormat('fr-FR', { dateStyle: 'medium' }).format(new Date(value))
}
function timeLabel(value) {
  if (!value || !Number.isFinite(new Date(value).getTime())) return '—'
  return new Intl.DateTimeFormat('fr-FR', { hour: '2-digit', minute: '2-digit' }).format(new Date(value))
}
function inbound(message) { return (message.typeMessage || '').toUpperCase() === 'ENTRANT' }
function statusLabel(status) {
  return ({ DELIVERED: 'Livré', SENT: 'Envoyé', QUEUED: 'En file', EN_FILE: 'En file', RECEIVED: 'Reçu',
    READ: 'Lu', FAILED: 'Échec', UNDELIVERED: 'Non livré', ENVOYE: 'Envoyé' })[(status || '').toUpperCase()] || status || '—'
}
watch(() => [current.value?.key, current.value?.messages.length], async () => {
  await nextTick()
  if (thread.value) thread.value.scrollTop = thread.value.scrollHeight
}, { immediate: true })
</script>

<template>
  <section class="conversation-panel" :class="{ 'show-thread': mobileThread && current }">
    <aside class="conversation-list" aria-label="Conversations">
      <div class="conversation-tools">
        <label class="conversation-search"><Search :size="17" /><input v-model="query" placeholder="Rechercher une conversation…" aria-label="Rechercher une conversation"></label>
        <small>{{ visible.length }} conversation(s)</small>
      </div>
      <button v-for="c in visible" :key="c.key" class="conversation-item" :class="{ selected: current?.key === c.key }"
        :aria-pressed="current?.key === c.key" @click="choose(c)">
        <span class="avatar avatar-purple">{{ initials(c.name) }}</span>
        <span class="conversation-summary"><b>{{ c.name }}</b><small>{{ c.phone || 'Numéro inconnu' }} · {{ c.channel }}</small>
          <span class="preview">{{ c.last.contenu || 'Message sans contenu' }}</span></span>
        <time>{{ timeLabel(c.last.dateEnvoi) }}</time>
      </button>
      <p v-if="!visible.length" class="conversation-empty">Aucune conversation trouvée.</p>
    </aside>
    <section class="conversation-detail" aria-label="Fil de conversation">
      <template v-if="current">
        <header class="thread-header">
          <button class="thread-back" aria-label="Retour aux conversations" @click="mobileThread = false"><ArrowLeft :size="18" /></button>
          <span class="avatar avatar-purple">{{ initials(current.name) }}</span>
          <div><b>{{ current.name }}</b><small>{{ current.phone || 'Numéro inconnu' }} · {{ current.channel }}</small></div>
        </header>
        <div ref="thread" class="thread-messages" aria-live="polite">
          <template v-for="(m, index) in current.messages" :key="m.idMessage">
            <div v-if="index === 0 || dateLabel(m.dateEnvoi) !== dateLabel(current.messages[index - 1].dateEnvoi)" class="thread-date">{{ dateLabel(m.dateEnvoi) }}</div>
            <div class="bubble-row" :class="inbound(m) ? 'incoming' : 'outgoing'">
              <div class="bubble"><span class="bubble-direction">{{ inbound(m) ? 'Client' : 'SmartChat' }}</span>
                <p>{{ m.contenu || 'Message sans contenu' }}</p>
                <small>{{ timeLabel(m.dateEnvoi) }} · {{ statusLabel(m.statut) }}</small>
              </div>
            </div>
          </template>
        </div>
      </template>
      <div v-else class="conversation-empty thread-placeholder"><MessageSquareText :size="25" /><b>Aucune conversation</b><span>Les échanges synchronisés apparaîtront ici.</span></div>
    </section>
  </section>
</template>

<style scoped>
.conversation-panel{display:grid;grid-template-columns:minmax(230px,32%) minmax(0,1fr);min-height:480px;height:min(68vh,720px);border:1px solid #dfe5df;background:#fff;overflow:hidden}
.conversation-list{overflow:auto;border-right:1px solid #dfe5df;background:#fff}
.conversation-tools{padding:16px;border-bottom:1px solid #e5eae5;display:grid;gap:9px}.conversation-tools small,.thread-header small,.conversation-summary small{color:#59675e;font-size:12px}
.conversation-search{display:flex;align-items:center;gap:9px;border:1px solid #ccd5ce;padding:9px 10px;color:#526159}.conversation-search input{border:0;outline:0;min-width:0;width:100%;font:inherit;font-size:13px;background:#fff;color:#203328}.conversation-search:focus-within{outline:2px solid #466d58}
.conversation-item{width:100%;display:flex;align-items:flex-start;gap:10px;text-align:left;padding:15px 12px;border:0;border-bottom:1px solid #e8ece8;background:#fff;color:#203328;cursor:pointer}.conversation-item:hover,.conversation-item.selected{background:#edf5ef}.conversation-item.selected{box-shadow:inset 3px 0 #35714b}.conversation-summary{display:grid;gap:4px;min-width:0;flex:1}.conversation-summary b,.preview{overflow:hidden;text-overflow:ellipsis;white-space:nowrap}.preview{font-size:12px;color:#526159}.conversation-item time{font-size:10px;color:#59675e;white-space:nowrap}
.conversation-detail{min-width:0;min-height:0;display:flex;flex-direction:column;background:#f5f7f4}.thread-header{display:flex;align-items:center;gap:12px;padding:14px 18px;border-bottom:1px solid #dfe5df;background:#fff;color:#203328}.thread-header div{display:grid;gap:3px}.thread-back{display:none;border:0;background:transparent;color:#203328;cursor:pointer}
.thread-messages{overflow:auto;flex:1;padding:16px 20px}.thread-date{text-align:center;color:#59675e;font-size:11px;margin:12px 0}.bubble-row{display:flex;margin:7px 0}.outgoing{justify-content:flex-end}.incoming{justify-content:flex-start}.bubble{max-width:min(82%,480px);padding:11px 14px;background:#fff;border:1px solid #dfe5df;color:#203328}.outgoing .bubble{background:#e0eee3;border-color:#c6ddcb}.bubble p{white-space:pre-wrap;overflow-wrap:anywhere;margin:4px 0 7px;font-size:14px;line-height:1.45}.bubble small,.bubble-direction{font-size:11px;color:#43584a}.bubble-direction{font-weight:700}.conversation-empty{padding:20px;color:#59675e;font-size:13px}.thread-placeholder{margin:auto;display:grid;justify-items:center;gap:8px;text-align:center}
@media(max-width:850px){.conversation-panel{grid-template-columns:1fr;height:65vh;min-height:360px}.conversation-list{border-right:0}.conversation-detail{display:none}.show-thread .conversation-list{display:none}.show-thread .conversation-detail{display:flex}.thread-back{display:block}.thread-messages{padding:12px}.bubble{max-width:90%}}
</style>
