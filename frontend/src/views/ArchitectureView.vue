<script setup>
import { computed, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import AppShell from '../components/AppShell.vue'
import EmptyState from '../components/EmptyState.vue'
import KpiCard from '../components/KpiCard.vue'
import StatusBadge from '../components/StatusBadge.vue'
import { api } from '../api/client'
import { pushToast } from '../composables/useToast'
import { formatTime, i18n, intlLocale, NUMBER_DIGITS } from '../i18n'

const { t } = useI18n()
const system = ref(null)
const mysql = ref(null)
const loading = ref(true)
const error = ref('')
const refreshedAt = ref(null)

const services = computed(() => system.value?.services || [])
const expectedServices = computed(() => system.value?.expectedServices || [])
const expectedKnown = computed(() => expectedServices.value.length > 0)
const expectedSet = computed(() => new Set(expectedServices.value))
const routes = computed(() => system.value?.routes || [])
const schemas = computed(() => mysql.value?.schemas || [])

const serviceMeta = {
  'yard-gate-service': { roleKey: 'edgeGateway', techKey: 'techSpringCloudGateway', port: '8081', schema: '—', tone: 'teal', icon: 'gate' },
  'yard-auth-service': { roleKey: 'identityProvider', techKey: 'techJwtBcrypt', port: '8085', schema: 'yard_auth', tone: 'violet', icon: 'shield' },
  'yard-container-service': { roleKey: 'yardInventory', techKey: 'techMybatisCaffeine', port: '8080 / 8082', schema: 'yard_container', tone: 'blue', icon: 'box' },
  'yard-driver-service': { roleKey: 'driverReadiness', techKey: 'techMybatisCaffeine', port: '8084', schema: 'yard_driver', tone: 'amber', icon: 'truck' },
  'yard-dispatch-service': { roleKey: 'closedLoopOrchestrator', techKey: 'techOpenfeignSentinel', port: '8083', schema: 'yard_dispatch', tone: 'coral', icon: 'route' },
  'yard-billing-service': { roleKey: 'billingLedgerRole', techKey: 'techOpenfeignMysql', port: '8087', schema: 'yard_billing', tone: 'teal', icon: 'wallet' },
  'yard-customs-service': { roleKey: 'customsGateRole', techKey: 'techCustomsGate', port: '8086', schema: 'yard_customs', tone: 'amber', icon: 'shield' },
  'yard-ai-agent-service': { roleKey: 'aiAgentRole', techKey: 'techAgent', port: '8089', schema: 'yard_agent', tone: 'violet', icon: 'spark' },
  'yard-audit-service': { roleKey: 'auditServiceRole', techKey: 'techAuditTrail', port: '8088', schema: 'yard_audit', tone: 'teal', icon: 'shield' },
  'yard-i18n-service': { roleKey: 'i18nServiceRole', techKey: 'techI18n', port: '8090', schema: 'yard_i18n', tone: 'blue', icon: 'config' },
  'yard-notification-service': { roleKey: 'notificationServiceRole', techKey: 'techNotification', port: '8091', schema: 'yard_notification', tone: 'amber', icon: 'bell' }
}

const dependencies = {
  'yard-gate-service': ['yard-auth-service', 'yard-container-service', 'yard-driver-service', 'yard-dispatch-service', 'yard-billing-service', 'yard-customs-service', 'yard-ai-agent-service', 'yard-audit-service', 'yard-i18n-service', 'yard-notification-service'],
  'yard-dispatch-service': ['yard-container-service', 'yard-driver-service', 'yard-billing-service', 'yard-customs-service', 'yard-audit-service'],
  'yard-ai-agent-service': ['yard-container-service', 'yard-driver-service', 'yard-customs-service', 'yard-billing-service', 'yard-dispatch-service', 'yard-audit-service'],
  'yard-audit-service': [],
  'yard-i18n-service': ['yard-audit-service'],
  'yard-notification-service': ['yard-i18n-service', 'yard-audit-service'],
  'yard-customs-service': ['yard-container-service', 'yard-audit-service'],
  'yard-billing-service': ['yard-audit-service'],
  'yard-container-service': [],
  'yard-driver-service': [],
  'yard-auth-service': []
}

const schemaOwner = {
  yard_auth: 'yard-auth-service',
  yard_container: 'yard-container-service',
  yard_driver: 'yard-driver-service',
  yard_dispatch: 'yard-dispatch-service',
  yard_billing: 'yard-billing-service',
  yard_customs: 'yard-customs-service',
  yard_audit: 'yard-audit-service',
  yard_agent: 'yard-ai-agent-service',
  yard_i18n: 'yard-i18n-service',
  yard_notification: 'yard-notification-service'
}
const deployedSchemas = new Set(['yard_auth', 'yard_container', 'yard_driver', 'yard_dispatch', 'yard_billing', 'yard_customs', 'yard_audit', 'yard_agent', 'yard_i18n', 'yard_notification'])

const liveRows = computed(() => Object.keys(serviceMeta).map((name) => {
  const live = services.value.find((service) => service.name === name)
  return {
    name,
    ...serviceMeta[name],
    instanceCount: live?.instanceCount || 0,
    instances: live?.instances || [],
    expected: expectedKnown.value ? expectedSet.value.has(name) : null
  }
}))

const databaseRows = computed(() => {
  const live = new Map(schemas.value.map((row) => [row.schema, row]))
  return Object.entries(schemaOwner).map(([schema, owner]) => {
    const row = live.get(schema)
    return {
      schema,
      owner,
      deployed: deployedSchemas.has(schema),
      tables: row ? Number(row.tables || 0) : 0,
      rows: row ? Number(row.rows || 0) : 0,
      bytes: row ? Number(row.dataBytes || 0) + Number(row.indexBytes || 0) : 0
    }
  })
})

const totalInstances = computed(() => services.value.reduce((sum, service) => sum + service.instanceCount, 0))
const declaredServices = computed(() => Object.keys(serviceMeta).length)
const stoppedServices = computed(() => liveRows.value.filter((row) => !row.instanceCount && row.expected !== true).length)
const totalUnits = computed(() => declaredServices.value)
const totalTables = computed(() => schemas.value.reduce((sum, row) => sum + Number(row.tables || 0), 0))

const dependencyEdges = [
  { from: 'browser', fromKey: 'browser', to: 'yard-gate-service', protocolKey: 'protocolHttps' },
  { from: 'yard-gate-service', to: 'yard-auth-service', protocolKey: 'protocolHttp' },
  { from: 'yard-gate-service', to: 'yard-container-service', protocolKey: 'protocolHttp' },
  { from: 'yard-gate-service', to: 'yard-driver-service', protocolKey: 'protocolHttp' },
  { from: 'yard-gate-service', to: 'yard-dispatch-service', protocolKey: 'protocolHttp' },
  { from: 'yard-gate-service', to: 'yard-billing-service', protocolKey: 'protocolHttp' },
  { from: 'yard-gate-service', to: 'yard-customs-service', protocolKey: 'protocolHttp' },
  { from: 'yard-gate-service', to: 'yard-ai-agent-service', protocolKey: 'protocolHttp' },
  { from: 'yard-dispatch-service', to: 'yard-container-service', protocolKey: 'protocolFeign' },
  { from: 'yard-dispatch-service', to: 'yard-driver-service', protocolKey: 'protocolFeign' },
  { from: 'yard-dispatch-service', to: 'yard-billing-service', protocolKey: 'protocolFeign' },
  { from: 'yard-dispatch-service', to: 'yard-customs-service', protocolKey: 'protocolFeign' },
  { from: 'yard-ai-agent-service', to: 'yard-container-service', protocolKey: 'protocolFeign' },
  { from: 'yard-ai-agent-service', to: 'yard-driver-service', protocolKey: 'protocolFeign' },
  { from: 'yard-ai-agent-service', to: 'yard-customs-service', protocolKey: 'protocolFeign' },
  { from: 'yard-ai-agent-service', to: 'yard-billing-service', protocolKey: 'protocolFeign' },
  { from: 'yard-ai-agent-service', to: 'yard-dispatch-service', protocolKey: 'protocolFeign' },
  { from: 'yard-container-service', to: 'yard_container', protocolKey: 'protocolJdbc' },
  { from: 'yard-driver-service', to: 'yard_driver', protocolKey: 'protocolJdbc' },
  { from: 'yard-dispatch-service', to: 'yard_dispatch', protocolKey: 'protocolJdbc' },
  { from: 'yard-billing-service', to: 'yard_billing', protocolKey: 'protocolJdbc' },
  { from: 'yard-customs-service', to: 'yard_customs', protocolKey: 'protocolJdbc' },
  { from: 'yard-ai-agent-service', to: 'yard_agent', protocolKey: 'protocolJdbc' },
  { from: 'yard-auth-service', to: 'yard_auth', protocolKey: 'protocolJdbc' },
  { from: 'yard-gate-service', to: 'nacos', protocolKey: 'protocolDiscovery' },
  { from: 'yard-dispatch-service', to: 'sentinel', protocolKey: 'protocolSentinel' }
]

const flow = [
  { step: '01', titleKey: 'browserCallsGateway', detailKey: 'vue3SpaSendsAuthorizationBearerJwtDetail', tagKey: 'tagGateway' },
  { step: '02', titleKey: 'jwtValidatedAtTheEdge', detailKey: 'statelessHs256VerificationIdentityForwardedAsXDetail', tagKey: 'tagSecurity' },
  { step: '03', titleKey: 'openfeignClaimsDriver', detailKey: 'dispatchChecksQualificationExpiryAndLoadCapacityDetail', tagKey: 'tagFeign' },
  { step: '04', titleKey: 'containerRulesEnforced', detailKey: 'statusMaxWeightAndClearanceAreValidatedDetail', tagKey: 'tagBusiness' },
  { step: '05', titleKey: 'stateTransitionsCommit', detailKey: 'containerDispatchedDriverOnTripOrderPersistedDetail', tagKey: 'tagMysql' },
  { step: '06', titleKey: 'aggregatedResponseReturns', detailKey: 'theResultCarriesTheServingPortsOfDetail', tagKey: 'tagObservability' }
]

const decisions = [
  { titleKey: 'reactiveEdgeServletCore', bodyKey: 'springCloudGatewayRunsOnWebfluxAndBody', tag: 'ADR-01' },
  { titleKey: 'twoContainerInstancesOneDatabase', bodyKey: 'mysql8RunsOneSchemaPerServiceBody', tag: 'ADR-02' },
  { titleKey: 'compensationOverDistributedTransactions', bodyKey: 'theDispatchOrchestratorClaimsDriverCapacityFirstBody', tag: 'ADR-03' },
  { titleKey: 'governanceIsAFirstClassApi', bodyKey: 'sentinelRulesChaosInjectionCacheStatisticsAndBody', tag: 'ADR-04' }
]

const capabilityMatrix = [
  { capabilityKey: 'serviceDiscovery', implKey: 'nacos8848RegistryHeartbeatImpl', proofKey: 'liveInstanceListAboveProof', tone: 'teal' },
  { capabilityKey: 'loadBalancing', implKey: 'springCloudLoadbalancerLbRoutesImpl', proofKey: 'containerserviceportAlternates80808082Proof', tone: 'blue' },
  { capabilityKey: 'apiGateway', implKey: 'springCloudGatewayJwtGlobalfilterImpl', proofKey: '401WithoutTokenOptionsPassesProof', tone: 'teal' },
  { capabilityKey: 'declarativeRpc', implKey: 'openfeignResultUnwrappingImpl', proofKey: 'oneDispatchTouchesTwoServicesProof', tone: 'violet' },
  { capabilityKey: 'flowControl', implKey: 'sentinelSentinelresourceQpsRuleImpl', proofKey: 'burstProbeReturns429Proof', tone: 'amber' },
  { capabilityKey: 'degradation', implKey: 'sentinelFallbackChaosToggleImpl', proofKey: 'armedOutageReturns503Proof', tone: 'coral' },
  { capabilityKey: 'caching', implKey: 'springCacheCaffeineImpl', proofKey: 'coldVsWarmReadTimingsProof', tone: 'blue' },
  { capabilityKey: 'configRefresh', implKey: 'nacosConfigRefreshscopeImpl', proofKey: 'publishAndWatchMessageChangeProof', tone: 'teal' }
]

function formatNumber(value) {
  return new Intl.NumberFormat(intlLocale(), { numberingSystem: NUMBER_DIGITS }).format(Number(value || 0))
}
function formatBytes(value) {
  const number = Number(value || 0)
  if (number < 1024) return `${formatNumber(number)} B`
  if (number < 1024 * 1024) return `${formatNumber(number / 1024)} KB`
  return `${formatNumber(number / (1024 * 1024))} MB`
}
function routeLabel(route) {
  if (route.kind !== 'route') return route.id
  return `${route.id.replace(/^yard-/, '').replace(/-service$/, '')} ${i18n.global.t('routeSuffix')}`
}
function dependsOn(name) {
  return (dependencies[name] || []).map((service) => service.replace(/^yard-/, '').replace(/-service$/, ''))
}

async function load() {
  loading.value = true
  try {
    const [systemResult, mysqlResult] = await Promise.all([api.systemOverview(), api.mysqlStats()])
    system.value = systemResult
    mysql.value = mysqlResult
    error.value = ''
    refreshedAt.value = new Date()
  } catch (ex) {
    error.value = ex.message
    pushToast({ type: 'error', title: t('registryViewUnavailable'), message: ex.message })
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <AppShell>
    <div class="page arch">
      <section class="page-head">
        <div class="page-head__copy">
          <p class="eyebrow">{{ $t('systemDesignC4Inspired') }}</p>
          <h2>{{ $t('architectureMap') }}</h2>
          <p>{{ $t('archLead', { units: totalUnits }) }}</p>
        </div>
        <div class="page-head__actions">
          <span v-if="refreshedAt" class="tiny muted">{{ $t('probedAt', { time: formatTime(refreshedAt) }) }}</span>
          <button class="btn btn--ghost" type="button" :class="{ 'is-loading': loading }" @click="load">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M20 11a8 8 0 1 0-2.3 5.7M20 5v6h-6" /></svg>
            {{ $t('probeRegistry') }}
          </button>
        </div>
      </section>

      <div v-if="error" class="error-banner">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><path d="M12 8v5m0 3h.01M10.3 3.9 2.6 17.2A2 2 0 0 0 4.3 20h15.4a2 2 0 0 0 1.7-2.8L13.7 3.9a2 2 0 0 0-3.4 0Z" /></svg>
        <div><strong>{{ $t('couldNotReadTheLiveTopology') }}</strong><p>{{ error }}</p></div>
      </div>

      <div v-if="loading && !system" class="panel">
        <div class="panel__body"><div v-for="n in 3" :key="n" class="skeleton-line"></div></div>
      </div>

      <EmptyState
        v-if="!loading && services.length === 0"
        :title="$t('noServicesRegistered')"
        :message="$t('theGatewayAnsweredButTheRegistryReturnedNo')"
      />

      <div class="kpi-grid arch-kpis">
        <KpiCard :label="$t('unitsCount', { count: totalUnits })" :value="formatNumber(totalUnits)" :hint="$t('deployableInventory')" tone="teal" icon="box" :loading="loading" />
        <KpiCard :label="$t('servicesLiveCount', { count: services.length })" :value="formatNumber(services.length)" :hint="stoppedServices ? $t('declaredVsLive', { declared: declaredServices, stopped: stoppedServices }) : $t('allDeclaredLive', { count: declaredServices })" tone="blue" icon="network" :loading="loading" />
        <KpiCard :label="$t('registeredInstances')" :value="formatNumber(totalInstances)" :hint="$t('nacos') + ' 8848'" tone="teal" icon="network" :loading="loading" />
        <KpiCard :label="$t('gatewayRoutes')" :value="formatNumber(routes.length)" :hint="$t('gatewayRoutingTable')" tone="amber" icon="route" :loading="loading" />
        <KpiCard :label="$t('mysqlTables')" :value="formatNumber(totalTables)" :hint="$t('databaseOwnership')" tone="coral" icon="database" :loading="loading" />
      </div>

      <section class="panel topology">
        <header class="panel__head">
          <div><h3>{{ $t('runtimeTopology') }}</h3><p>{{ $t('edgeOrchestrationDomainServicesInfrastructure') }}</p></div>
          <div class="panel__head-actions">
            <span class="tag">{{ $t('unitsCount', { count: totalUnits }) }}</span>
            <span class="tag tag--teal">{{ $t('servicesLiveCount', { count: services.length }) }}</span>
            <span class="tag">{{ $t('instancesCount', { count: totalInstances }) }}</span>
            <span class="tag tag--blue">{{ $t('routesCount', { count: routes.length }) }}</span>
          </div>
        </header>

        <div class="topo">
          <div class="topo-layer topo-layer--client">
            <article class="topo-card topo-card--client">
              <span class="topo-card__eyebrow">{{ $t('presentation') }}</span>
              <strong>{{ $t('yardosControlTower') }}</strong>
              <small>{{ $t('vue3ViteHashRouter') }}</small>
              <div class="topo-card__chips"><span>5173</span><span>{{ $t('jwtInMemoryLocalstorage') }}</span></div>
            </article>
          </div>

          <div class="topo-connector"><span>{{ $t('protocolHttps') }}</span><i></i></div>

          <div class="topo-layer topo-layer--edge">
            <article class="topo-card topo-card--gate">
              <span class="topo-card__eyebrow">{{ $t('edge') }}</span>
              <strong>yard-gate-service</strong>
              <small>{{ $t('springCloudGatewayWebflux') }}</small>
              <div class="topo-card__chips"><span>8081</span><span>{{ $t('jwtFilter') }}</span><span>CORS</span></div>
            </article>
          </div>

          <div class="topo-connector"><span>{{ $t('lbServiceDiscovery') }}</span><i></i></div>

          <div class="topo-layer topo-layer--services">
            <article v-for="row in liveRows.filter((item) => item.name !== 'yard-gate-service')" :key="row.name" class="topo-card" :class="[`topo-card--${row.tone}`, { 'topo-card--stopped': !row.instanceCount }]">
              <span class="topo-card__eyebrow">{{ $t(row.roleKey) }}</span>
              <strong class="mono">{{ row.name.replace(/^yard-/, '') }}</strong>
              <small>{{ row.schema === '—' ? $t('stateless') : row.schema }}</small>
              <div class="topo-card__chips">
                <span>{{ row.port }}</span>
                <span :class="{ 'chip--down': !row.instanceCount }">{{ $t('instancesUp', { count: row.instanceCount }) }}</span>
              </div>
            </article>
          </div>

          <div class="topo-connector topo-connector--dashed"><span>{{ $t('sharedInfrastructure') }}</span><i></i></div>

          <div class="topo-layer topo-layer--infra">
            <article class="infra-card"><b>{{ $t('infraNacos') }}</b><span>8848 / 9848</span><small>{{ $t('registryConfig') }}</small></article>
            <article class="infra-card"><b>{{ $t('infraSentinel') }}</b><span>8858 / 8719</span><small>{{ $t('flowFallback') }}</small></article>
            <article class="infra-card"><b>{{ $t('tagMysql') }}</b><span>3306</span><small>{{ $t('oneSchemaPerService') }}</small></article>
            <article class="infra-card"><b>{{ $t('infraCaffeine') }}</b><span>{{ $t('inProcess') }}</span><small>{{ $t('springCache') }}</small></article>
            <article class="infra-card"><b>{{ $t('infraLoadBalancer') }}</b><span>{{ $t('roundRobin') }}</span><small>{{ $t('clientSide') }}</small></article>
          </div>
        </div>
        <footer class="topology__foot">
          <span><i class="live-dot"></i> {{ $t('solidArrowsSynchronousCallDashedSharedDependency') }}</span>
          <span>{{ $t('yardCommonIsALibrary') }}</span>
        </footer>
      </section>

      <div class="arch-grid">
        <section class="panel services">
          <header class="panel__head">
            <div><h3>{{ $t('deployableInventory') }}</h3><p>{{ $t('liveNacosInstanceCountsMergedWithDeclaredPorts') }}</p></div>
          </header>
          <div class="table-wrap">
            <table class="data-table service-table">
              <thead>
                <tr>
                  <th>{{ $t('service') }}</th>
                  <th>{{ $t('port') }}</th>
                  <th>{{ $t('schema') }}</th>
                  <th>{{ $t('dependsOn') }}</th>
                  <th>{{ $t('state') }}</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="row in liveRows" :key="row.name">
                  <td>
                    <span class="cell-main mono">{{ row.name }}</span>
                    <span class="cell-sub">{{ $t(row.roleKey) }} · {{ $t(row.techKey) }}</span>
                  </td>
                  <td><span class="tag">{{ row.port }}</span></td>
                  <td><span class="mono cell-main">{{ row.schema }}</span></td>
                  <td class="dep-cell">
                    <span v-if="!dependsOn(row.name).length" class="tiny muted">—</span>
                    <span v-for="dep in dependsOn(row.name)" :key="dep" class="dep-chip mono">{{ dep }}</span>
                  </td>
                  <td>
                    <StatusBadge v-if="row.instanceCount > 0" status="UP" :label="$t('instancesUp', { count: row.instanceCount })" />
                    <StatusBadge v-else-if="row.expected === true" status="DOWN" :label="$t('statusDown')" />
                    <StatusBadge v-else status="STOPPED" :label="$t('statusStopped')" />
                  </td>
                </tr>
                <tr>
                  <td><span class="cell-main mono">yard-common</span><span class="cell-sub">{{ $t('sharedLibrary') }} · {{ $t('sharedLibraryResultJwtDtosExceptionHandler') }}</span></td>
                  <td><span class="tag">{{ $t('library') }}</span></td>
                  <td><span class="tiny muted">—</span></td>
                  <td><span class="tiny muted">—</span></td>
                  <td><span class="tiny muted">{{ $t('packagedIntoEveryServiceJar') }}</span></td>
                </tr>
              </tbody>
            </table>
          </div>
        </section>

        <section class="panel flow-panel">
          <header class="panel__head">
            <div><h3>{{ $t('dispatchRequestLifecycle') }}</h3><p>{{ $t('whatHappensAfterYouPressConfirmGateOut') }}</p></div>
          </header>
          <ol class="flow-list">
            <li v-for="item in flow" :key="item.step">
              <span class="flow-list__step">{{ item.step }}</span>
              <div>
                <strong>{{ $t(item.titleKey) }}</strong>
                <p>{{ $t(item.detailKey) }}</p>
              </div>
              <span class="flow-list__tag">{{ $t(item.tagKey) }}</span>
            </li>
          </ol>
        </section>
      </div>

      <section class="panel ownership">
        <header class="panel__head">
          <div><h3>{{ $t('databaseOwnership') }}</h3><p>{{ $t('databaseOwnershipHint') }}</p></div>
          <div class="panel__head-actions">
            <span class="tag tag--teal">{{ $t('mysqlVersion') }} {{ mysql?.version || '—' }}</span>
            <span class="tag">{{ $t('mysqlSchemas') }} {{ formatNumber(databaseRows.length) }}</span>
          </div>
        </header>
        <div class="table-wrap">
          <table class="data-table">
            <thead>
              <tr>
                <th>{{ $t('schema') }}</th>
                <th>{{ $t('ownerService') }}</th>
                <th class="num">{{ $t('mysqlTables') }}</th>
                <th class="num">{{ $t('mysqlRows') }}</th>
                <th class="num">{{ $t('mysqlDataSize') }}</th>
                <th>{{ $t('state') }}</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in databaseRows" :key="row.schema">
                <td><span class="cell-main mono">{{ row.schema }}</span></td>
                <td><span class="mono">{{ row.owner }}</span></td>
                <td class="num">{{ formatNumber(row.tables) }}</td>
                <td class="num">{{ formatNumber(row.rows) }}</td>
                <td class="num">{{ formatBytes(row.bytes) }}</td>
                <td><StatusBadge :status="row.deployed ? 'UP' : 'OFF_DUTY'" :label="row.deployed ? $t('registered') : $t('notDeployed')" /></td>
              </tr>
            </tbody>
          </table>
        </div>
        <footer class="panel__foot tiny muted">{{ $t('databaseOwnershipSource') }}</footer>
      </section>

      <section class="panel flows">
        <header class="panel__head">
          <div><h3>{{ $t('communicationFlows') }}</h3><p>{{ $t('communicationHint') }}</p></div>
          <div class="panel__head-actions"><span class="tag tag--blue">{{ $t('syncCall') }}</span></div>
        </header>
        <div class="flow-grid">
          <div class="flow-edge flow-edge--head">
            <span>{{ $t('caller') }}</span><span></span><span>{{ $t('callee') }}</span><span>{{ $t('protocol') }}</span>
          </div>
          <div v-for="edge in dependencyEdges" :key="edge.from + edge.to" class="flow-edge">
            <span class="mono">{{ edge.fromKey ? $t(edge.fromKey) : edge.from }}</span>
            <span class="flow-edge__arrow">â†’</span>
            <span class="mono">{{ edge.to }}</span>
            <span class="tag">{{ $t(edge.protocolKey) }}</span>
          </div>
        </div>
      </section>

      <section class="panel matrix">
        <header class="panel__head">
          <div><h3>{{ $t('governanceCapabilityMatrix') }}</h3><p>{{ $t('courseRubricCapabilitiesWhereTheyLiveAndHow') }}</p></div>
        </header>
        <div class="matrix-grid">
          <article v-for="row in capabilityMatrix" :key="row.capabilityKey" class="matrix-cell" :class="`matrix-cell--${row.tone}`">
            <span class="matrix-cell__cap">{{ $t(row.capabilityKey) }}</span>
            <strong>{{ $t(row.implKey) }}</strong>
            <p><i class="live-dot"></i>{{ $t(row.proofKey) }}</p>
          </article>
        </div>
      </section>

      <section class="decision-grid">
        <article v-for="decision in decisions" :key="decision.tag" class="decision">
          <span class="decision__tag">{{ decision.tag }}</span>
          <h3>{{ $t(decision.titleKey) }}</h3>
          <p>{{ $t(decision.bodyKey) }}</p>
        </article>
      </section>

      <section class="panel routes">
        <header class="panel__head">
          <div><h3>{{ $t('gatewayRoutingTable') }}</h3><p>{{ $t('everyFrontEndCallEntersThrough8081And') }} <span class="mono">lb://</span></p></div>
          <div class="panel__head-actions"><span class="tag tag--blue">{{ $t('techSpringCloudGateway') }}</span></div>
        </header>
        <div class="routes-grid">
          <article v-for="route in routes" :key="route.id" class="route-card">
            <div class="route-card__top">
              <strong>{{ routeLabel(route) }}</strong>
              <span class="tag" :class="route.kind === 'route' ? 'tag--amber' : 'tag--teal'">{{ $t(route.kind === 'route' ? 'route' : 'serviceKind') }}</span>
            </div>
            <p class="mono">{{ route.path || route.predicate }}</p>
            <p class="tiny muted">{{ route.uri }}</p>
          </article>
          <article v-if="routes.length === 0" class="route-card route-card--empty">
            <strong>{{ $t('noRouteDefinitionsRead') }}</strong>
            <p>{{ $t('theGatewayIsReachableButTheRouteLocator') }} <span class="mono">/actuator/gateway/routes</span>.</p>
          </article>
        </div>
      </section>
    </div>
  </AppShell>
</template>

<style scoped>
.arch { gap: 18px; }
.arch-kpis { grid-template-columns: repeat(5, minmax(0, 1fr)); }
.topology { overflow: hidden; }
.topo { display: grid; padding: 18px clamp(14px, 2.4vw, 30px) 6px; }
.topo-layer { display: flex; gap: 10px; justify-content: center; flex-wrap: wrap; }
.topo-layer--client { justify-content: flex-start; }
.topo-layer--services { display: grid; grid-template-columns: repeat(5, minmax(0, 1fr)); }
.topo-layer--infra { display: grid; grid-template-columns: repeat(5, minmax(0, 1fr)); }
.topo-card {
  display: grid;
  gap: 3px;
  padding: 11px 12px;
  border: 1px solid var(--yard-line-strong);
  border-left: 3px solid var(--card-tone, var(--yard-teal));
  border-radius: var(--radius);
  background: var(--yard-surface);
  min-width: 0;
}
.topo-card__eyebrow { font-size: 9px; letter-spacing: .12em; text-transform: uppercase; color: var(--card-tone, var(--yard-teal)); font-weight: 700; }
.topo-card strong { font-size: var(--text-sm); letter-spacing: -.01em; }
.topo-card small { color: var(--yard-muted); font-size: var(--text-xs); }
.topo-card__chips { display: flex; flex-wrap: wrap; gap: 3px; margin-top: 2px; }
.topo-card__chips span { padding: 1px 4px; border: 1px solid var(--yard-line); border-radius: 2px; font-family: var(--font-mono); font-size: 9px; color: var(--yard-ink-soft); }
.topo-card__chips .chip--down { color: var(--yard-red); border-color: var(--yard-red); }
.topo-card--client { --card-tone: var(--yard-teal); max-width: 330px; }
.topo-card--gate, .topo-card--teal { --card-tone: var(--yard-teal); min-width: 260px; }
.topo-card--violet { --card-tone: #5b4b8a; }
.topo-card--blue { --card-tone: var(--yard-blue); }
.topo-card--amber { --card-tone: var(--yard-orange); }
.topo-card--coral { --card-tone: var(--yard-red); }
.topo-card--stopped { opacity: .5; border-style: dashed; border-left-style: solid; background: var(--yard-surface-alt); }
.topo-card--stopped .topo-card__eyebrow { color: var(--yard-muted); }
.topo-connector { position: relative; display: flex; align-items: center; justify-content: center; padding: 6px 0; }
.topo-connector span { position: relative; z-index: 1; padding: 1px 7px; border: 1px solid var(--yard-line); background: var(--yard-surface); font-family: var(--font-mono); font-size: 9px; letter-spacing: .04em; color: var(--yard-muted); }
.topo-connector i { position: absolute; left: 50%; top: 0; bottom: 0; width: 1px; background: var(--yard-line-strong); }
.topo-connector--dashed i { background: repeating-linear-gradient(var(--yard-line-strong) 0 3px, transparent 3px 7px); }
.infra-card { display: grid; gap: 1px; padding: 8px 9px; border: 1px dashed var(--yard-line-strong); border-radius: var(--radius); background: var(--yard-surface-alt); min-width: 0; }
.infra-card b { font-size: var(--text-xs); }
.infra-card span { font-family: var(--font-mono); font-size: 10px; color: var(--yard-blue); }
.infra-card small { font-size: 9px; color: var(--yard-muted); }
.topology__foot { display: flex; justify-content: space-between; gap: 12px; flex-wrap: wrap; padding: 9px 20px; border-top: 1px solid var(--yard-line); background: var(--yard-surface-alt); font-size: 10px; color: var(--yard-muted); }
.topology__foot span:first-child { display: inline-flex; align-items: center; gap: 6px; }
.arch-grid { display: grid; grid-template-columns: minmax(0, 1.25fr) minmax(0, 0.75fr); gap: 16px; align-items: start; }
.service-table { table-layout: fixed; width: 100%; }
.service-table th, .service-table td { white-space: normal; vertical-align: top; }
.service-table th:nth-child(1), .service-table td:nth-child(1) { width: 29%; }
.service-table th:nth-child(2), .service-table td:nth-child(2) { width: 11%; }
.service-table th:nth-child(3), .service-table td:nth-child(3) { width: 13%; }
.service-table th:nth-child(4), .service-table td:nth-child(4) { width: 34%; }
.service-table th:nth-child(5), .service-table td:nth-child(5) { width: 13%; }
.service-table .cell-main { overflow-wrap: anywhere; }
.dep-cell { display: flex; flex-wrap: wrap; gap: 3px; }
.dep-chip { padding: 1px 4px; border: 1px solid var(--yard-line); background: var(--yard-surface-alt); font-size: 9px; color: var(--yard-ink-soft); }
.flow-list { margin: 0; padding: 4px 16px 12px; list-style: none; }
.flow-list li { display: flex; gap: 9px; padding: 9px 0; border-bottom: 1px solid var(--yard-line); }
.flow-list li:last-child { border-bottom: 0; }
.flow-list__step { display: grid; place-items: center; width: 23px; height: 20px; flex: 0 0 auto; border: 1px solid var(--yard-line-strong); background: var(--yard-surface-alt); font-family: var(--font-mono); font-size: 10px; color: var(--yard-ink); }
.flow-list strong { display: block; font-size: var(--text-xs); }
.flow-list p { margin: 2px 0 0; color: var(--yard-muted); font-size: 10px; line-height: 1.45; }
.flow-list__tag { margin-left: auto; align-self: flex-start; flex: 0 0 auto; padding: 1px 4px; border: 1px solid var(--yard-line); color: var(--yard-muted); font-size: 9px; letter-spacing: .05em; text-transform: uppercase; }
.ownership .data-table td { vertical-align: middle; }
.flow-grid { display: grid; }
.flow-edge { display: grid; grid-template-columns: minmax(130px, 1.1fr) 28px minmax(130px, 1.1fr) 120px; align-items: center; gap: 8px; padding: 7px 16px; border-bottom: 1px solid var(--yard-line); font-size: var(--text-xs); }
.flow-edge:last-child { border-bottom: 0; }
.flow-edge--head { background: var(--yard-surface-alt); font-size: 9px; font-weight: 600; letter-spacing: .06em; text-transform: uppercase; color: var(--yard-muted); }
.flow-edge__arrow { color: var(--yard-muted); text-align: center; }
.matrix-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 1px; background: var(--yard-line); }
.matrix-cell { display: grid; gap: 4px; padding: 13px 14px; background: var(--yard-surface); border-top: 2px solid var(--cell-tone, var(--yard-teal)); }
.matrix-cell__cap { font-size: 9px; letter-spacing: .1em; text-transform: uppercase; font-weight: 700; color: var(--cell-tone, var(--yard-teal)); }
.matrix-cell strong { font-size: var(--text-xs); line-height: 1.35; font-weight: 600; }
.matrix-cell p { display: flex; align-items: center; gap: 5px; margin: 1px 0 0; color: var(--yard-muted); font-size: 10px; line-height: 1.4; }
.matrix-cell p .live-dot { flex: 0 0 auto; width: 4px; height: 4px; }
.matrix-cell--teal { --cell-tone: var(--yard-teal); }
.matrix-cell--blue { --cell-tone: var(--yard-blue); }
.matrix-cell--amber { --cell-tone: var(--yard-orange); }
.matrix-cell--coral { --cell-tone: var(--yard-red); }
.matrix-cell--violet { --cell-tone: #5b4b8a; }
.decision-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 12px; }
.decision { padding: 13px 14px; border: 1px solid var(--yard-line); border-top: 3px solid var(--yard-ink); border-radius: var(--radius); background: var(--yard-surface); }
.decision__tag { font-family: var(--font-mono); font-size: 10px; letter-spacing: .08em; color: var(--yard-teal); }
.decision h3 { margin: 6px 0 5px; font-family: var(--font-display); font-size: 1.15rem; font-weight: 600; line-height: 1.2; text-transform: uppercase; }
.decision p { margin: 0; color: var(--yard-muted); font-size: var(--text-xs); line-height: 1.55; }
.routes-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 1px; background: var(--yard-line); }
.route-card { padding: 11px 13px; background: var(--yard-surface); }
.route-card__top { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.route-card__top strong { font-size: var(--text-xs); font-weight: 600; }
.route-card p { margin: 4px 0 0; font-size: 10px; line-height: 1.45; color: var(--yard-muted); word-break: break-all; }
.route-card--empty { grid-column: 1 / -1; }
@media (max-width: 1240px) {
  .arch-kpis { grid-template-columns: repeat(3, minmax(0, 1fr)); }
  .topo-layer--services { grid-template-columns: repeat(3, minmax(0, 1fr)); }
  .arch-grid { grid-template-columns: 1fr; }
  .matrix-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .decision-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .routes-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 760px) {
  .arch-kpis { grid-template-columns: 1fr 1fr; }
  .topo-layer--services, .topo-layer--infra { grid-template-columns: 1fr 1fr; }
  .matrix-grid, .decision-grid, .routes-grid { grid-template-columns: 1fr; }
  .flow-list__tag { display: none; }
  .flow-edge { grid-template-columns: minmax(90px, 1fr) 20px minmax(90px, 1fr); }
  .flow-edge > :last-child { grid-column: 1 / -1; justify-self: start; }
  .topology__foot { flex-direction: column; }
}
</style>
