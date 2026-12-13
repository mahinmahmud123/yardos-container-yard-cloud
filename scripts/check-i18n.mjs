import fs from 'node:fs'
import path from 'node:path'
import { frontendDir, repoRoot } from './_paths.mjs'

const allow = JSON.parse(fs.readFileSync(path.join(repoRoot, 'scripts', 'i18n-allowlist.json'), 'utf8'))
const englishAllowed = new Set((allow.englishAllowed || []).map((value) => value.toLowerCase()))
const englishAllowedKeys = new Set(allow.englishAllowedKeys || [])
const localesDir = path.join(frontendDir, 'src', 'locales')
const codes = ['zh-CN', 'bn', 'nl', 'de', 'fr', 'es', 'pt']
const load = (code) => JSON.parse(fs.readFileSync(`${localesDir}/${code}.json`, 'utf8'))
const en = load('en')
const enKeys = Object.keys(en)
const placeholders = (value) => [...String(value).matchAll(/\{([A-Za-z0-9_]+)\}/g)].map((match) => match[1]).sort()
const failures = []
const stats = {}

const technicalPattern = /^[\s\d.,:;%/ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Â·+\-ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬ÃƒÂ¢Ã¢â€šÂ¬Ã…â€œÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬ÃƒÂ¢Ã¢â€šÂ¬Ã‚Â()\[\]{}<>|=*]*$|^[A-Z][A-Z0-9_]*$|^HTTP \d{3}$|^(yard|\/api\/|lb:\/\/)|^[a-z]+([A-Z][a-z0-9]*)+$|^[a-z0-9]+([._-][a-z0-9]+)+$/i
const allowedValue = (key, value) => {
  const clean = String(value).trim()
  if (englishAllowedKeys.has(key)) return true
  if (englishAllowed.has(clean.toLowerCase())) return true
  if (!/[A-Za-z]/.test(clean)) return true
  if (technicalPattern.test(clean)) return true
  return false
}

for (const code of codes) {
  const data = load(code)
  let same = 0
  let empty = 0
  let han = 0
  let bengali = 0
  const keys = Object.keys(data)
  const missing = enKeys.filter((key) => !(key in data))
  const extra = keys.filter((key) => !(key in en))
  if (missing.length) failures.push(`${code}: missing ${missing.length} keys (${missing.slice(0, 5).join(', ')})`)
  if (extra.length) failures.push(`${code}: ${extra.length} extra keys (${extra.slice(0, 5).join(', ')})`)

  for (const key of enKeys) {
    if (!(key in data)) continue
    const value = data[key]
    if (typeof value !== 'string' || value.trim() === '') {
      empty += 1
      failures.push(`${code}.${key}: empty value`)
      continue
    }
    const expected = placeholders(en[key])
    const actual = placeholders(value)
    if (expected.join('|') !== actual.join('|')) {
      failures.push(`${code}.${key}: placeholders ${expected.join(',') || 'none'} != ${actual.join(',') || 'none'}`)
    }
    if (/[\u4e00-\u9fff]/.test(value)) han += 1
    if (/[\u0980-\u09ff]/.test(value)) bengali += 1
    if (value === en[key]) {
      same += 1
      if (!allowedValue(key, value)) failures.push(`${code}.${key}: identical to English (${value})`)
    }
    if (code === 'bn' && !bengali && !allowedValue(key, value)) {
      failures.push(`${code}.${key}: no Bengali character (${value})`)
    }
    if (code === 'zh-CN' && !han && !allowedValue(key, value)) {
      failures.push(`${code}.${key}: no Han character (${value})`)
    }
  }

  stats[code] = { keys: keys.length, sameAsEnglish: same, empty, hanValues: han, bengaliValues: bengali }
}

const usedKeys = new Map()
const scanSources = (dir) => {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = `${dir}/${entry.name}`
    if (entry.isDirectory()) {
      if (entry.name !== 'locales') scanSources(full)
      continue
    }
    if (!/\.(vue|js)$/.test(entry.name)) continue
    const text = fs.readFileSync(full, 'utf8')
    const literalKey = /(?:\$t|\bt)\(\s*['"]([A-Za-z0-9_.]+)['"]/g
    let match
    while ((match = literalKey.exec(text)) !== null) {
      const key = match[1]
      if (!usedKeys.has(key)) usedKeys.set(key, [])
      usedKeys.get(key).push(path.relative(frontendDir, full))
    }
  }
}
scanSources(path.join(frontendDir, 'src'))
for (const [key, files] of usedKeys) {
  if (!(key in en)) failures.push(`source missing key ${key} (${files.slice(0, 3).join(', ')})`)
}

const uniqueFailures = [...new Set(failures)]
console.log(`en keys: ${enKeys.length}`)
console.log('locale stats:', JSON.stringify(stats, null, 2))
if (uniqueFailures.length) {
  console.log(`\nFAIL - ${uniqueFailures.length} issue(s)`)
  for (const failure of uniqueFailures.slice(0, 300)) console.log(`  - ${failure}`)
  if (uniqueFailures.length > 300) console.log(`  ... ${uniqueFailures.length - 300} more`)
  process.exitCode = 1
} else {
  console.log('\nPASS - all locales have full key parity, placeholders, non-empty values and translated text')
}
