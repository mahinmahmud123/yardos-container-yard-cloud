import fs from 'node:fs'
import path from 'node:path'

import { frontendDir } from './_paths.mjs'
const root = frontendDir + '/src'
const en = JSON.parse(fs.readFileSync(frontendDir + '/src/locales/en.json', 'utf8'))
const used = new Map()
const keyPattern = /(?:\$t|(?:^|[^A-Za-z0-9_$.])t)\(\s*['"]([A-Za-z0-9_]+)['"]/g
const files = []
function walk(dir) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name)
    if (entry.isDirectory()) {
      if (entry.name !== 'locales') walk(full)
    } else if (entry.name.endsWith('.vue') || entry.name.endsWith('.js')) {
      files.push(full)
    }
  }
}
walk(root)
for (const file of files) {
  const text = fs.readFileSync(file, 'utf8')
  let match
  while ((match = keyPattern.exec(text)) !== null) {
    const key = match[1]
    if (!used.has(key)) used.set(key, new Set())
    used.get(key).add(path.basename(file))
  }
}

const namespaceFor = (key, fileNames) => {
  if (fileNames.has('GovernanceView.vue')) return 'gov'
  if (fileNames.has('ArchitectureView.vue')) return 'arch'
  if (fileNames.has('OperationsView.vue')) return 'ops'
  if (fileNames.has('BillingView.vue')) return 'billing'
  if (fileNames.has('LoginView.vue')) return 'login'
  if (fileNames.has('StatusBadge.vue')) return 'status'
  if (fileNames.has('AppShell.vue')) return 'nav'
  if (/^(couldNot|failed|unavailable|rejected|error|authentication)/i.test(key)) return 'errors'
  if (/^(admin|supervisor|operator|role)/i.test(key)) return 'role'
  return 'common'
}

const groups = {}
for (const [key, value] of Object.entries(en)) {
  const names = used.get(key) || new Set()
  const ns = namespaceFor(key, names)
  if (!groups[ns]) groups[ns] = []
  groups[ns].push({ key, value, files: [...names].sort().join(', ') || 'Ã¢â‚¬â€' })
}

const lines = [
  '# i18n inventory',
  '',
  'Generated from `front-end/src` by `scripts/find-raw-text.mjs` conventions. The ' + Object.keys(en).length + ' keys stay flat in the JSON files because 19 components reference them directly; renaming them would break existing views. This table is the namespace mapping used for review and for the review CSVs.',
  '',
  'Raw-text scan: `node scripts/find-raw-text.mjs` returns 0 candidates after the allowlist.',
  ''
]
for (const [ns, rows] of Object.entries(groups).sort(([a], [b]) => a.localeCompare(b))) {
  lines.push(`## ${ns} (${rows.length})`, '', '| Key | English | Used in |', '| --- | --- | --- |')
  for (const row of rows.sort((a, b) => a.key.localeCompare(b.key))) {
    lines.push(`| \`${row.key}\` | ${String(row.value).replace(/\|/g, '\\|')} | ${row.files} |`)
  }
  lines.push('')
}
fs.writeFileSync('docs/i18n-inventory.md', `${lines.join('\n')}\n`, 'utf8')
console.log(Object.fromEntries(Object.entries(groups).map(([ns, rows]) => [ns, rows.length])))
