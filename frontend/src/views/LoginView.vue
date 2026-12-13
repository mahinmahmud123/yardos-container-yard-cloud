<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { api } from '../api/client'
import { saveSession } from '../stores/auth'
import { pushToast } from '../composables/useToast'
import { roleLabel } from '../specs'
import BackendBanner from '../components/BackendBanner.vue'

const { t } = useI18n()
const router = useRouter()
const route = useRoute()
const username = ref('operator')
const password = ref('yard123')
const showPassword = ref(false)
const loading = ref(false)
const error = ref('')

const accounts = [
  { username: 'operator', password: 'yard123', labelKey: 'demoDutyOperator', role: 'OPERATIONS' },
  { username: 'supervisor', password: 'yard123', labelKey: 'demoYardSupervisor', role: 'SUPERVISOR' },
  { username: 'admin', password: 'admin123', labelKey: 'demoAdministrator', role: 'ADMIN' }
]

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 12) return t('goodMorning')
  if (hour < 18) return t('goodAfternoon')
  return t('goodEvening')
})

function useAccount(account) {
  username.value = account.username
  password.value = account.password
  error.value = ''
}

async function submit() {
  if (loading.value) return
  error.value = ''
  loading.value = true
  try {
    const session = await api.login(username.value.trim(), password.value)
    saveSession(session)
    pushToast({
      type: 'success',
      title: t('welcomeAboard', { name: session.user.displayName }),
      message: t('welcomeMessage', { issuer: session.issuedBy })
    })
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/operations'
    router.replace(redirect)
  } catch (ex) {
    error.value = ex.message || t('signInFailed')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login">
    <BackendBanner />
    <section class="hero">
      <header class="hero__brand">
        <span class="brand-mark" aria-hidden="true"><i></i><i></i><i></i></span>
        <div>
          <strong>YARDOS</strong>
          <small>{{ $t('containerYardControlTower') }}</small>
        </div>
        <span class="hero__env">{{ $t('productionDemo') }}</span>
      </header>

      <div class="hero__body">
        <p class="eyebrow">{{ $t('portLogisticsOperationsPlatform') }}</p>
        <h1>{{ $t('commandEveryBox') }}<br /><span>{{ $t('moveEveryTruck') }}</span></h1>
        <p class="hero__lede">
          {{ $t('oneClosedLoopWorkspaceForYardInventoryDriver') }}
        </p>

        <div class="feature-row">
          <article>
            <span class="feature-icon">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"><path d="M4 8.5 12 4l8 4.5v7L12 20l-8-4.5v-7Zm0 0L12 13m8-4.5L12 13m0 7v-7" /></svg>
            </span>
            <div><strong>{{ $t('closedLoopDispatch') }}</strong><small>{{ $t('containerDriverOrderStateInOneRequest') }}</small></div>
          </article>
          <article>
            <span class="feature-icon feature-icon--blue">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"><path d="M3 12h4l2-6 4 12 2-6h6" /></svg>
            </span>
            <div><strong>{{ $t('observableGovernance') }}</strong><small>{{ $t('sentinelNacosCacheAndLoadBalancerProbes') }}</small></div>
          </article>
          <article>
            <span class="feature-icon feature-icon--orange">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"><path d="M4 7h10v9H4zM14 10h4l3 3v3h-7zM8 19a2 2 0 1 0 0-4 2 2 0 0 0 0 4Zm10 0a2 2 0 1 0 0-4 2 2 0 0 0 0 4Z" /></svg>
            </span>
            <div><strong>{{ $t('liveYardState') }}</strong><small>{{ $t('realH2PersistenceWithAutomaticSeedData') }}</small></div>
          </article>
        </div>

        <div class="plate" aria-hidden="true">
          <span class="plate__label"><i class="live-dot"></i> {{ $t('liveYardFeed') }}</span>
          <strong>MSKU1234567</strong>
          <span class="plate__status">{{ $t('inYard') }} · A-04-02</span>
          <span class="plate__rule"></span>
          <span class="plate__meta">40 FT · {{ $t('specDry') }} · 32.4 t</span>
        </div>
      </div>

      <footer class="hero__stats">
        <div><b>06</b><span>{{ $t('microservices') }}</span></div>
        <div><b>02</b><span>{{ $t('containerInstances') }}</span></div>
        <div><b>08</b><span>{{ $t('governanceCapabilities') }}</span></div>
        <div><b>01</b><span>{{ $t('unifiedGateway') }}</span></div>
      </footer>
    </section>

    <section class="auth">
      <div class="auth__inner">
        <div class="auth__mobile-brand">
          <span class="brand-mark" aria-hidden="true"><i></i><i></i><i></i></span>
          <strong>YARDOS</strong>
        </div>

        <div class="auth__head">
          <span class="auth__badge"><i class="live-dot"></i> {{ $t('secureOperatorChannel') }}</span>
          <h2>{{ $t('greetingOperator', { greeting }) }}</h2>
          <p>{{ $t('signInToTheControlTowerYourJwt') }} <code class="code-inline">yard-auth-service</code> {{ $t('andValidatedAtTheGateway') }}</p>
        </div>

        <form class="auth__form" @submit.prevent="submit" novalidate>
          <div class="field">
            <label for="username">{{ $t('operatorId') }}</label>
            <input
              id="username"
              v-model="username"
              class="input"
              type="text"
              autocomplete="username"
              :placeholder="$t('operator')"
              :disabled="loading"
              required
            />
          </div>
          <div class="field">
            <label for="password">{{ $t('password') }} <em>{{ $t('demoCredentialsBelow') }}</em></label>
            <div class="input-group">
              <input
                id="password"
                v-model="password"
                class="input"
                :type="showPassword ? 'text' : 'password'"
                autocomplete="current-password"
                placeholder="••••••••"
                :disabled="loading"
                required
              />
              <button type="button" class="icon-btn" :aria-label="showPassword ? $t('hidePassword') : $t('showPassword')" @click="showPassword = !showPassword">
                <svg v-if="!showPassword" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round"><path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12Z" /><circle cx="12" cy="12" r="3" /></svg>
                <svg v-else viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round"><path d="m4 4 16 16M9.5 9.6A3 3 0 0 0 12 15c.9 0 1.7-.4 2.2-1M6.2 6.5C3.8 8.1 2.5 12 2.5 12s3.5 6.5 9.5 6.5c1.6 0 3-.4 4.2-1.1M10 5.8c.6-.2 1.3-.3 2-.3 6 0 9.5 6.5 9.5 6.5s-.8 1.5-2.2 3" /></svg>
              </button>
            </div>
          </div>

          <Transition name="page">
            <div v-if="error" class="error-banner" role="alert">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><path d="M12 8v5m0 3h.01M10.3 3.9 2.6 17.2A2 2 0 0 0 4.3 20h15.4a2 2 0 0 0 1.7-2.8L13.7 3.9a2 2 0 0 0-3.4 0Z" /></svg>
              <div><strong>{{ $t('authenticationRejected') }}</strong><p>{{ error }}</p></div>
            </div>
          </Transition>

          <button class="btn btn--primary btn--full auth__submit" type="submit" :class="{ 'is-loading': loading }" :disabled="loading">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M11 16l-4-4 4-4m-4 4h10" /><path d="M4 4h12v16H4z" /></svg>
            {{ $t('enterControlTower') }}
          </button>
        </form>

        <div class="demo-accounts">
          <div class="demo-accounts__head"><span>{{ $t('demoOperators') }}</span><small>{{ $t('tapToFill') }}</small></div>
          <div class="demo-accounts__list">
            <button v-for="account in accounts" :key="account.username" type="button" class="account-chip" :class="{ active: username === account.username }" @click="useAccount(account)">
              <span class="account-chip__avatar">{{ $t(account.labelKey).split(' ').map((p) => p[0]).join('').slice(0, 2) }}</span>
              <span><b>{{ $t(account.labelKey) }}</b><small>{{ account.username }} / {{ account.password }}</small></span>
              <i>{{ roleLabel(account.role) }}</i>
            </button>
          </div>
        </div>

        <div class="auth__foot">
          <div><i class="dot dot--green"></i> {{ $t('nacos8848') }}</div>
          <div><i class="dot dot--blue"></i> {{ $t('gateway8081') }}</div>
          <div><i class="dot dot--orange"></i> {{ $t('h2Mysql') }}</div>
        </div>
        <p class="auth__note">{{ $t('allFrontEndCallsPassThrough') }} <span class="mono">http://127.0.0.1:8081</span>{{ $t('corsPreflightAndJwtValidationAreEnforcedBy') }}</p>
      </div>
    </section>
  </div>
</template>

<style scoped>
.login {
  display: grid;
  grid-template-columns: minmax(0, 1.08fr) minmax(420px, 0.92fr);
  min-height: 100vh;
  background: var(--yard-paper);
}
.hero {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
  padding: clamp(24px, 3.6vw, 44px) clamp(26px, 4.6vw, 64px) 24px;
  border-right: 1px solid var(--yard-line);
}
.hero__brand { display: flex; align-items: center; gap: 10px; }
.brand-mark {
  display: grid;
  gap: 3px;
  width: 34px;
  height: 34px;
  padding: 8px 7px;
  border: 2px solid var(--yard-ink);
  border-radius: var(--radius);
  background: var(--yard-yellow);
}
.brand-mark i { display: block; height: 3px; border-radius: 0; background: var(--yard-ink); opacity: 0.9; }
.brand-mark i:nth-child(2) { width: 72%; opacity: 0.65; }
.brand-mark i:nth-child(3) { width: 86%; opacity: 0.45; }
.hero__brand strong { display: block; font-family: var(--font-display); font-size: 19px; font-weight: 700; line-height: 1; letter-spacing: 0.06em; }
.hero__brand small { display: block; margin-top: 3px; font-size: 9px; letter-spacing: 0.12em; text-transform: uppercase; color: var(--yard-muted); }
.hero__env {
  margin-left: auto;
  padding: 4px 7px;
  border: var(--border-strong);
  border-radius: var(--radius);
  font-family: var(--font-mono);
  font-size: 9px;
  letter-spacing: 0.1em;
  text-transform: uppercase;
  color: var(--yard-ink-soft);
  background: var(--yard-surface);
}
.hero__body { flex: 1; max-width: 760px; padding-top: clamp(36px, 7vh, 76px); }
.hero h1 {
  margin: 0;
  font-family: var(--font-display);
  font-size: clamp(2.9rem, 5vw, 4.5rem);
  line-height: 0.94;
  letter-spacing: 0.01em;
  font-weight: 700;
  text-transform: uppercase;
}
.hero h1 span { display: block; color: var(--yard-ink-soft); }
.hero__lede {
  max-width: 540px;
  margin: 18px 0 0;
  color: var(--yard-muted);
  font-size: 15px;
  line-height: var(--leading-body);
}
.feature-row {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  margin-top: 28px;
  border: var(--border);
  border-radius: var(--radius);
  background: var(--yard-surface);
  overflow: hidden;
}
.feature-row article {
  display: flex;
  gap: 8px;
  padding: 12px;
  border-right: 1px solid var(--yard-line);
}
.feature-row article:last-child { border-right: 0; }
.feature-icon {
  display: grid;
  place-items: center;
  flex: 0 0 auto;
  width: 28px;
  height: 28px;
  border-radius: var(--radius);
  color: var(--yard-green);
  background: var(--yard-green-soft);
}
.feature-icon svg { width: 14px; height: 14px; }
.feature-icon--blue { color: var(--yard-blue); background: var(--yard-blue-soft); }
.feature-icon--orange { color: var(--yard-orange); background: var(--yard-orange-soft); }
.feature-row strong { display: block; font-size: 12px; line-height: 1.25; }
.feature-row small { display: block; margin-top: 3px; font-size: 10px; line-height: 1.4; color: var(--yard-muted); }

.plate {
  position: relative;
  display: grid;
  gap: 2px;
  width: min(360px, 100%);
  margin-top: 28px;
  padding: 14px 16px 13px;
  border: 2px solid var(--yard-ink);
  border-radius: var(--radius);
  background: var(--yard-surface);
}
.plate::before {
  content: "";
  position: absolute;
  inset: 5px;
  pointer-events: none;
  background:
    radial-gradient(circle at 0 0, var(--yard-ink) 0 2px, transparent 2px),
    radial-gradient(circle at 100% 0, var(--yard-ink) 0 2px, transparent 2px),
    radial-gradient(circle at 0 100%, var(--yard-ink) 0 2px, transparent 2px),
    radial-gradient(circle at 100% 100%, var(--yard-ink) 0 2px, transparent 2px);
}
.plate__label { display: flex; align-items: center; gap: 5px; font-family: var(--font-mono); font-size: 9px; letter-spacing: 0.1em; text-transform: uppercase; color: var(--yard-muted); }
.plate strong { font-family: var(--font-mono); font-size: 20px; font-weight: 600; letter-spacing: 0.04em; }
.plate__status { font-family: var(--font-mono); font-size: 11px; color: var(--yard-orange); letter-spacing: 0.04em; }
.plate__rule { height: 1px; margin: 7px 0 5px; background: var(--yard-line); }
.plate__meta { font-family: var(--font-mono); font-size: 10px; color: var(--yard-muted); }

.hero__stats { display: grid; grid-template-columns: repeat(4, 1fr); gap: 1px; margin-top: 28px; border-top: 1px solid var(--yard-line); padding-top: 16px; }
.hero__stats div { display: grid; gap: 2px; }
.hero__stats b { font-family: var(--font-mono); font-size: 19px; font-weight: 600; letter-spacing: -0.01em; color: var(--yard-ink); }
.hero__stats span { font-size: 9px; letter-spacing: 0.1em; text-transform: uppercase; color: var(--yard-muted); }

.auth {
  display: grid;
  place-items: center;
  padding: 32px clamp(20px, 3.6vw, 48px);
  background: var(--yard-surface);
}
.auth__inner { width: min(400px, 100%); }
.auth__mobile-brand { display: none; }
.auth__badge {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 8px;
  border: 1px solid var(--yard-green);
  border-radius: var(--radius);
  color: var(--yard-green);
  background: var(--yard-green-soft);
  font-family: var(--font-mono);
  font-size: 9px;
  font-weight: 500;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}
.auth__head { margin: 16px 0 24px; }
.auth__head h2 {
  margin: 0;
  font-family: var(--font-display);
  font-size: clamp(1.7rem, 2.4vw, 2.1rem);
  font-weight: 600;
  letter-spacing: var(--tracking-display);
  line-height: 1.08;
  text-transform: uppercase;
}
.auth__head p { margin: 9px 0 0; color: var(--yard-muted); font-size: 13px; line-height: 1.55; }
.auth__form { display: grid; gap: 13px; }
.auth__submit { min-height: 44px; margin-top: 2px; }
.auth__submit svg { width: 16px; height: 16px; }
.demo-accounts { margin-top: 22px; padding-top: 16px; border-top: var(--border); }
.demo-accounts__head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; }
.demo-accounts__head span { font-size: 10px; letter-spacing: 0.08em; text-transform: uppercase; color: var(--yard-muted); font-weight: 600; }
.demo-accounts__head small { font-size: 10px; color: var(--yard-muted); }
.demo-accounts__list { display: grid; gap: 5px; }
.account-chip {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 7px 8px;
  border: var(--border);
  border-radius: var(--radius);
  background: var(--yard-surface);
  color: var(--yard-ink);
  text-align: left;
  cursor: pointer;
  transition: background var(--motion-fast), border-color var(--motion-fast);
}
.account-chip:hover { border-color: var(--yard-line-strong); background: var(--yard-surface-alt); }
.account-chip.active { border-color: var(--yard-ink); background: var(--yard-yellow-soft); }
.account-chip__avatar {
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  border-radius: var(--radius);
  background: var(--yard-surface-alt);
  border: var(--border);
  color: var(--yard-ink-soft);
  font-family: var(--font-mono);
  font-size: 9px;
  font-weight: 600;
}
.account-chip b { display: block; font-size: 12px; }
.account-chip small { display: block; margin-top: 1px; color: var(--yard-muted); font-family: var(--font-mono); font-size: 10px; }
.account-chip i { margin-left: auto; font-style: normal; color: var(--yard-muted); font-family: var(--font-mono); font-size: 9px; letter-spacing: 0.04em; }
.auth__foot { display: flex; gap: 12px; flex-wrap: wrap; margin-top: 20px; padding-top: 14px; border-top: var(--border); }
.auth__foot div { display: flex; align-items: center; gap: 5px; font-family: var(--font-mono); font-size: 9px; color: var(--yard-muted); }
.dot { width: 5px; height: 5px; border-radius: 1px; display: inline-block; }
.dot--green { background: var(--yard-green); }
.dot--blue { background: var(--yard-blue); }
.dot--orange { background: var(--yard-orange); }
.auth__note { margin: 10px 0 0; color: var(--yard-muted); font-size: 10px; line-height: 1.5; }

@media (max-width: 1080px) {
  .login { grid-template-columns: 1fr; }
  .hero { display: none; }
  .auth { min-height: 100vh; background: var(--yard-paper); }
  .auth__inner { width: min(420px, 100%); padding: 26px 22px; border: var(--border); border-radius: var(--radius); background: var(--yard-surface); }
  .auth__mobile-brand { display: flex; align-items: center; gap: 9px; margin-bottom: 24px; }
  .auth__mobile-brand strong { font-family: var(--font-display); font-size: 19px; letter-spacing: 0.06em; }
}
@media (max-width: 480px) {
  .auth { padding: 16px 12px; }
  .auth__inner { padding: 20px 16px; }
  .account-chip i { display: none; }
}
</style>
