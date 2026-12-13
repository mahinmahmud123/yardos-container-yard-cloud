import { createRouter, createWebHashHistory } from 'vue-router'
import { isAuthenticated } from './stores/auth'
import { i18n } from './i18n'

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('./views/LoginView.vue'),
    meta: { title: 'Operator Sign-in', titleKey: 'pageSignIn', public: true }
  },
  {
    path: '/operations',
    name: 'operations',
    component: () => import('./views/OperationsView.vue'),
    meta: { title: 'Live Operations', titleKey: 'pageOperations', requiresAuth: true }
  },
  {
    path: '/governance',
    name: 'governance',
    component: () => import('./views/GovernanceView.vue'),
    meta: { title: 'Governance Lab', titleKey: 'pageGovernance', requiresAuth: true }
  },
  {
    path: '/billing',
    name: 'billing',
    component: () => import('./views/BillingView.vue'),
    meta: { title: 'Billing Ledger', titleKey: 'pageBilling', requiresAuth: true }
  },
  {
    path: '/ai',
    name: 'ai',
    component: () => import('./views/AiDispatcherView.vue'),
    meta: { title: 'AI Dispatcher', titleKey: 'pageAi', requiresAuth: true }
  },
  {
    path: '/architecture',
    name: 'architecture',
    component: () => import('./views/ArchitectureView.vue'),
    meta: { title: 'Architecture Map', titleKey: 'pageArchitecture', requiresAuth: true }
  },
  { path: '/', redirect: '/operations' },
  { path: '/:pathMatch(.*)*', redirect: '/operations' }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes,
  scrollBehavior() {
    return { top: 0 }
  }
})

window.addEventListener('yard:locale', () => {
  const current = router.currentRoute.value
  const key = current.meta?.titleKey
  document.title = `${key ? i18n.global.t(key) : (current.meta?.title || 'Control Tower')} · YARDOS`
})

router.beforeEach((to) => {
  if (to.meta.requiresAuth && !isAuthenticated()) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (to.name === 'login' && isAuthenticated()) {
    return { name: 'operations' }
  }
  document.title = `${to.meta.titleKey ? i18n.global.t(to.meta.titleKey) : (to.meta.title || 'Control Tower')} · YARDOS`
  return true
})

export default router
