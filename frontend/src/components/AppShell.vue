<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { authState, clearSession, initials } from '../stores/auth'
import { formatDate, formatTime, languages, setLocale } from '../i18n'
import { roleLabel } from '../specs'
import { api } from '../api/client'
import BackendBanner from './BackendBanner.vue'

const { t, locale } = useI18n()
const route = useRoute()
const router = useRouter()
const navOpen = ref(false)
const userOpen = ref(false)
const notifications = ref([])
const unreadCount = ref(0)
const notificationOpen = ref(false)
const notificationsLoading = ref(false)
const notificationsError = ref(false)
const notifRole = computed(() => authState.user?.role || 'OPERATOR')
const now = ref(new Date())
let timer
let notifTimer

const nav = [
  { name: 'operations', label: 'navOperations', icon: 'yard' },
  { name: 'governance', label: 'navGovernance', icon: 'pulse' },
  { name: 'billing', label: 'navBilling', icon: 'wallet' },
  { name: 'ai', label: 'navAi', icon: 'ai' },
  { name: 'architecture', label: 'navArchitecture', icon: 'network' }
]

const icons = {
  yard: 'M3 20h18M5 20V9l7-4 7 4v11M9 20v-5h6v5M8 11h.01M16 11h.01',
  pulse: 'M3 12h4l2-6 4 12 2-6h6',
  wallet: 'M4 7h15v12H4zM4 7V5h13v2m-2 7h3',
  ai: 'M12 3l2.2 5.8L20 11l-5.8 2.2L12 19l-2.2-5.8L4 11l5.8-2.2Z',
  network: 'M12 4v4m0 8v4M4 12h4m8 0h4M8 8l8 8M16 8l-8 8M8 8a2 2 0 1 0-4 0 2 2 0 0 0 4 0Zm12 0a2 2 0 1 0-4 0 2 2 0 0 0 4 0ZM8 16a2 2 0 1 0-4 0 2 2 0 0 0 4 0Zm12 0a2 2 0 1 0-4 0 2 2 0 0 0 4 0Z'
}

const clock = computed(() => formatTime(now.value))
const dateLine = computed(() => formatDate(now.value))
const title = computed(() => (route.meta.titleKey ? t(route.meta.titleKey) : route.meta.title))

function changeLocale(event) {
  setLocale(event.target.value)
}

function logout() {
  try {
    clearSession()
  } finally {
    userOpen.value = false
    notificationOpen.value = false
    router.replace({ name: 'login' })
  }
}

watch(() => route.fullPath, () => {
  navOpen.value = false
  userOpen.value = false
  notificationOpen.value = false
})

watch(locale, () => {
  if (notificationOpen.value) loadNotifications()
})

async function loadNotifications() {
  notificationsLoading.value = true
  try {
    notifications.value = await api.notifications({ role: notifRole.value, limit: 12 })
    notificationsError.value = false
  } catch {
    notificationsError.value = true
  } finally {
    notificationsLoading.value = false
  }
}

async function loadUnread() {
  try {
    const result = await api.notificationUnread(notifRole.value)
    unreadCount.value = result.unread || 0
  } catch {
    /* the bell simply keeps its last count */
  }
}

function toggleNotifications() {
  notificationOpen.value = !notificationOpen.value
  if (notificationOpen.value) {
    loadNotifications()
    loadUnread()
  }
}

async function readNotification(item) {
  if (item.read) return
  try {
    await api.markNotificationRead(item.id)
    item.read = true
    unreadCount.value = Math.max(0, unreadCount.value - 1)
  } catch {
    /* keep the unread state */
  }
}

async function readAllNotifications() {
  try {
    await api.markAllNotificationsRead(notifRole.value)
    notifications.value.forEach((item) => { item.read = true })
    unreadCount.value = 0
  } catch {
    /* keep the unread state */
  }
}

onMounted(() => {
  timer = window.setInterval(() => { now.value = new Date() }, 1000)
  loadUnread()
  notifTimer = window.setInterval(loadUnread, 30000)
})
onUnmounted(() => {
  window.clearInterval(timer)
  window.clearInterval(notifTimer)
})
</script>

<template>
  <div class="shell">
    <header class="topbar">
      <RouterLink :to="{ name: 'operations' }" class="brand" :aria-label="$t('controlTower')">
        <span class="brand__plate" aria-hidden="true">Y</span>
        <span class="brand__copy">
          <strong>YARDOS</strong>
          <small>{{ $t('controlTower') }}</small>
        </span>
      </RouterLink>

      <nav class="topnav" :aria-label="$t('console')">
        <RouterLink
          v-for="item in nav"
          :key="item.name"
          :to="{ name: item.name }"
          class="topnav__link"
          :class="{ 'topnav__link--active': route.name === item.name }"
        >
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <path :d="icons[item.icon]" />
          </svg>
          <span>{{ $t(item.label) }}</span>
        </RouterLink>
      </nav>

      <div class="topbar__tools">
        <label class="lang-switch">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="9" /><path d="M3.5 9h17M3.5 15h17M12 3a15 15 0 0 1 0 18M12 3a15 15 0 0 0 0 18" /></svg>
          <select :value="locale" :aria-label="$t('language')" @change="changeLocale">
            <option v-for="item in languages" :key="item.code" :value="item.code">{{ item.label }}</option>
          </select>
        </label>

        <div class="notif">
          <button type="button" class="icon-btn bell" :aria-label="$t('notifications')" :title="$t('notifications')" :aria-expanded="notificationOpen" @click="toggleNotifications">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path d="M6 9a6 6 0 0 1 12 0c0 4 1.5 5.5 2 6H4c.5-.5 2-2 2-6Z" />
              <path d="M10 19a2 2 0 0 0 4 0" />
            </svg>
            <i v-if="unreadCount > 0" class="bell__count">{{ unreadCount > 9 ? '9+' : unreadCount }}</i>
            <i v-else class="bell__dot" aria-hidden="true"></i>
          </button>
          <Transition name="pop">
            <div v-if="notificationOpen" class="notif-pop">
              <div class="notif-pop__head">
                <strong>{{ $t('notifications') }}</strong>
                <span v-if="unreadCount > 0">{{ $t('notificationUnread', { count: unreadCount }) }}</span>
                <span v-else>{{ $t('notificationAllRead') }}</span>
              </div>
              <div v-if="notificationsError" class="notif-empty">{{ $t('notificationsUnavailable') }}</div>
              <div v-else-if="notificationsLoading" class="notif-empty">{{ $t('loading') }}</div>
              <ul v-else-if="notifications.length" class="notif-list">
                <li v-for="item in notifications" :key="item.id" :class="{ 'is-unread': !item.read }" @click="readNotification(item)">
                  <span class="notif-item__dot" aria-hidden="true"></span>
                  <div>
                    <p>{{ item.message }}</p>
                    <small><span class="mono">{{ item.code }}</span> · {{ formatTime(item.createdAt) }}</small>
                  </div>
                </li>
              </ul>
              <div v-else class="notif-empty">{{ $t('noNotifications') }}</div>
              <button v-if="notifications.length" type="button" class="btn btn--ghost btn--sm btn--full" @click="readAllNotifications">{{ $t('markAllRead') }}</button>
            </div>
          </Transition>
        </div>

        <div class="clock">
          <span>{{ clock }}</span>
          <small>{{ dateLine }}</small>
        </div>

        <RouterLink :to="{ name: 'architecture' }" class="status-pill">
          <i class="dot" aria-hidden="true"></i>
          <span>{{ $t('gateway8081') }}</span>
        </RouterLink>

        <div class="user">
          <button type="button" class="user__button" @click="userOpen = !userOpen" :aria-expanded="userOpen">
            <span class="avatar">{{ initials() }}</span>
            <span class="user__copy">
              <strong>{{ authState.user?.displayName || $t('operatorFallback') }}</strong>
              <small>{{ roleLabel(authState.user?.role) }} · {{ authState.user?.depot || $t('yardFallback') }}</small>
            </span>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" aria-hidden="true"><path d="m6 9 6 6 6-6" /></svg>
          </button>
          <Transition name="pop">
            <div v-if="userOpen" class="user-pop">
              <div class="user-pop__head">
                <span class="avatar avatar--lg">{{ initials() }}</span>
                <div>
                  <strong>{{ authState.user?.displayName }}</strong>
                  <p>{{ authState.user?.username }} · {{ authState.user?.depot }}</p>
                </div>
              </div>
              <div class="user-pop__row"><span>{{ $t('role') }}</span><b>{{ roleLabel(authState.user?.role) }}</b></div>
              <div class="user-pop__row"><span>{{ $t('session') }}</span><b>JWT · HS256</b></div>
              <button type="button" class="btn btn--ghost btn--full" @click="logout">{{ $t('signOut') }}</button>
            </div>
          </Transition>
        </div>

        <button type="button" class="icon-btn topbar__menu" :aria-label="$t('openNavigation')" :aria-expanded="navOpen" @click="navOpen = !navOpen">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" aria-hidden="true"><path d="M4 7h16M4 12h16M4 17h16" /></svg>
        </button>
      </div>
    </header>

    <Transition name="drawer">
      <nav v-if="navOpen" class="drawer" :aria-label="$t('mobileNavigation')">
        <RouterLink
          v-for="item in nav"
          :key="item.name"
          :to="{ name: item.name }"
          class="drawer__link"
          :class="{ 'drawer__link--active': route.name === item.name }"
        >
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <path :d="icons[item.icon]" />
          </svg>
          <span>{{ $t(item.label) }}</span>
        </RouterLink>
      </nav>
    </Transition>
    <div v-if="navOpen" class="nav-scrim" @click="navOpen = false"></div>

    <BackendBanner />

    <main class="content">
      <slot />
    </main>

    <div v-if="userOpen" class="menu-scrim" @click="userOpen = false"></div>
  </div>
</template>

<style scoped>
.shell {
  min-height: 100vh;
  background: var(--yard-paper);
}

/* Top bar: one 64px white surface with a bottom rule. */
.topbar {
  position: sticky;
  top: 0;
  z-index: 40;
  display: flex;
  align-items: stretch;
  gap: var(--space-4);
  height: var(--shell-bar);
  padding: 0 clamp(14px, 2.4vw, 28px);
  border-bottom: 1px solid var(--yard-line);
  background: var(--yard-surface);
}
.brand {
  display: flex;
  align-items: center;
  gap: 9px;
  text-decoration: none;
  color: var(--yard-ink);
  white-space: nowrap;
}
.brand__plate {
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  border: 2px solid var(--yard-ink);
  border-radius: var(--radius);
  background: var(--yard-yellow);
  font-family: var(--font-display);
  font-size: 18px;
  font-weight: 700;
  line-height: 1;
}
.brand__copy strong {
  display: block;
  font-family: var(--font-display);
  font-size: 19px;
  font-weight: 700;
  line-height: 1;
  letter-spacing: 0.06em;
}
.brand__copy small {
  display: block;
  margin-top: 3px;
  font-size: 9px;
  letter-spacing: 0.12em;
  text-transform: uppercase;
  color: var(--yard-muted);
}

.topnav {
  display: flex;
  align-items: stretch;
  gap: 2px;
  min-width: 0;
}
.topnav__link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 0 11px;
  border-bottom: 2px solid transparent;
  color: var(--yard-muted);
  text-decoration: none;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.05em;
  text-transform: uppercase;
  white-space: nowrap;
  transition: color var(--motion-fast), background var(--motion-fast);
}
.topnav__link svg { width: 15px; height: 15px; }
.topnav__link:hover { color: var(--yard-ink); background: var(--yard-surface-alt); }
.topnav__link--active {
  color: var(--yard-ink);
  border-bottom-color: var(--yard-ink);
  background: var(--yard-surface-alt);
}

.topbar__tools {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin-left: auto;
  min-width: 0;
}
.lang-switch {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 34px;
  padding: 0 6px;
  border: var(--border-strong);
  border-radius: var(--radius);
  background: var(--yard-surface);
  color: var(--yard-ink-soft);
}
.lang-switch svg { width: 14px; height: 14px; flex: 0 0 auto; }
.lang-switch select {
  max-width: 104px;
  border: 0;
  background: transparent;
  color: var(--yard-ink);
  font-size: 11px;
  outline: none;
  cursor: pointer;
}
.lang-switch option { color: var(--yard-ink); }

.bell { position: relative; }
.bell__dot {
  position: absolute;
  top: 6px;
  right: 6px;
  width: 6px;
  height: 6px;
  border: 1px solid var(--yard-ink);
  border-radius: 1px;
  background: var(--yard-yellow);
}
.bell__count {
  position: absolute;
  top: 2px;
  right: 2px;
  min-width: 15px;
  height: 15px;
  padding: 0 3px;
  border: 1px solid var(--yard-ink);
  border-radius: 1px;
  background: var(--yard-yellow);
  color: var(--yard-ink);
  font-family: var(--font-mono);
  font-size: 9px;
  font-style: normal;
  line-height: 13px;
  text-align: center;
}
.notif { position: relative; }
.notif-pop {
  position: absolute;
  top: calc(100% + 8px);
  right: 0;
  z-index: 60;
  width: 310px;
  padding: 10px;
  border: var(--border-strong);
  border-radius: var(--radius);
  background: var(--yard-surface);
  box-shadow: var(--shadow-toast);
}
.notif-pop__head { display: flex; align-items: baseline; justify-content: space-between; gap: 8px; padding: 2px 2px 8px; border-bottom: var(--border); }
.notif-pop__head strong { font-size: 13px; }
.notif-pop__head span { font-size: 10px; color: var(--yard-muted); }
.notif-list { display: grid; gap: 1px; max-height: 320px; margin: 6px 0; padding: 0; overflow: auto; list-style: none; }
.notif-list li { display: flex; gap: 8px; padding: 8px 6px; border-bottom: var(--border); cursor: pointer; }
.notif-list li:hover { background: var(--yard-surface-alt); }
.notif-item__dot { flex: 0 0 auto; width: 5px; height: 5px; margin-top: 6px; border-radius: 50%; background: var(--yard-line); }
.notif-list li.is-unread .notif-item__dot { background: var(--yard-coral); }
.notif-list li.is-unread p { font-weight: 600; }
.notif-list p { margin: 0; font-size: 12px; line-height: 1.35; }
.notif-list small { display: block; margin-top: 3px; font-size: 9px; color: var(--yard-muted); }
.notif-empty { padding: 16px 6px; color: var(--yard-muted); font-size: 12px; text-align: center; }

.clock { text-align: right; line-height: 1.1; }
.clock span { display: block; font-family: var(--font-mono); font-size: 13px; color: var(--yard-ink); letter-spacing: 0.02em; font-variant-numeric: tabular-nums; }
.clock small { display: block; margin-top: 2px; font-size: 9px; letter-spacing: 0.06em; text-transform: uppercase; color: var(--yard-muted); }

.status-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 34px;
  padding: 0 9px;
  border: 1px solid var(--yard-green);
  border-radius: var(--radius);
  background: var(--yard-green-soft);
  color: var(--yard-green);
  text-decoration: none;
  font-family: var(--font-mono);
  font-size: 10px;
  font-weight: 500;
  letter-spacing: 0;
  white-space: nowrap;
}
.dot { display: inline-block; width: 5px; height: 5px; border-radius: 1px; background: var(--yard-green); }

.user { position: relative; }
.user__button {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 40px;
  padding: 0 7px;
  border: var(--border-strong);
  border-radius: var(--radius);
  background: var(--yard-surface);
  color: var(--yard-ink);
  cursor: pointer;
}
.user__button > svg { width: 12px; height: 12px; color: var(--yard-muted); }
.avatar {
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  border: 1px solid var(--yard-ink);
  border-radius: var(--radius);
  background: var(--yard-yellow);
  color: var(--yard-ink);
  font-family: var(--font-mono);
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 0.02em;
}
.avatar--lg { width: 38px; height: 38px; font-size: 13px; }
.user__copy { display: block; text-align: left; line-height: 1.1; }
.user__copy strong { display: block; font-size: 12px; font-weight: 600; }
.user__copy small { display: block; margin-top: 3px; max-width: 142px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: 9px; color: var(--yard-muted); letter-spacing: 0.02em; }

.user-pop {
  position: absolute;
  top: calc(100% + 8px);
  right: 0;
  z-index: 60;
  width: 256px;
  padding: 12px;
  border: var(--border-strong);
  border-radius: var(--radius);
  background: var(--yard-surface);
  box-shadow: var(--shadow-toast);
}
.user-pop__head { display: flex; align-items: center; gap: 9px; padding-bottom: 10px; border-bottom: var(--border); }
.user-pop__head strong { display: block; font-size: 13px; }
.user-pop__head p { margin: 2px 0 0; font-size: 11px; color: var(--yard-muted); }
.user-pop__row { display: flex; justify-content: space-between; gap: 10px; padding: 8px 0; border-bottom: var(--border); font-size: 12px; }
.user-pop__row span { color: var(--yard-muted); }
.user-pop__row b { font-weight: 600; }
.user-pop .btn { margin-top: 10px; }

.topbar__menu { display: none; }
/* Below the 40 top-bar stacking context, or it swallows clicks on the user
   menu and Sign out. */
.menu-scrim { position: fixed; inset: var(--shell-bar) 0 0; z-index: 39; }
.nav-scrim { display: none; }

.content {
  padding: clamp(16px, 2.2vw, 28px) clamp(14px, 2.4vw, 28px) 48px;
  max-width: var(--content-max);
  margin: 0 auto;
  width: 100%;
}

.drawer {
  position: fixed;
  top: var(--shell-bar);
  left: 0;
  right: 0;
  z-index: 45;
  display: grid;
  padding: 6px 10px 10px;
  border-bottom: 1px solid var(--yard-line-strong);
  background: var(--yard-surface);
  box-shadow: var(--shadow-toast);
}
.drawer__link {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 11px 10px;
  border-bottom: 1px solid var(--yard-line);
  color: var(--yard-ink-soft);
  text-decoration: none;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.05em;
  text-transform: uppercase;
}
.drawer__link:last-child { border-bottom: 0; }
.drawer__link svg { width: 16px; height: 16px; }
.drawer__link--active { background: var(--yard-surface-alt); color: var(--yard-ink); }

.pop-enter-active, .pop-leave-active { transition: opacity var(--motion-base), transform var(--motion-base); }
.pop-enter-from, .pop-leave-to { opacity: 0; transform: translateY(-4px); }
.drawer-enter-active, .drawer-leave-active { transition: opacity var(--motion-base), transform var(--motion-base); }
.drawer-enter-from, .drawer-leave-to { opacity: 0; transform: translateY(-6px); }

@media (max-width: 1180px) {
  .clock { display: none; }
  .user__copy { display: none; }
  .user__button { padding: 0 5px; }
  .user__button > svg { display: none; }
}
@media (max-width: 1020px) {
  .topnav { display: none; }
  .topbar__menu { display: inline-grid; }
  .nav-scrim { display: block; position: fixed; inset: var(--shell-bar) 0 0; z-index: 44; background: rgba(22, 26, 29, 0.28); }
  .status-pill span { display: none; }
  .status-pill { padding: 0 9px; }
}
@media (max-width: 720px) {
  .topbar { gap: var(--space-2); padding: 0 12px; }
  .brand__copy small { display: none; }
  .lang-switch { display: none; }
  .content { padding: 14px 12px 40px; }
  .user-pop { position: fixed; top: calc(var(--shell-bar) + 6px); right: 12px; left: 12px; width: auto; }
  .notif-pop { position: fixed; top: calc(var(--shell-bar) + 6px); right: 12px; left: 12px; width: auto; }
}
</style>
