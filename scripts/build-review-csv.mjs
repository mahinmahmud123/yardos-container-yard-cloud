import { frontendDir } from './_paths.mjs'
import fs from 'node:fs'

function csvCell(value) {
  const text = String(value ?? '')
  if (/[",\n]/.test(text)) {
    return `"${text.replace(/"/g, '""')}"`
  }
  return text
}

const en = JSON.parse(fs.readFileSync(frontendDir + '/src/locales/en.json', 'utf8'))
const targets = { bn: 'bn', 'zh-CN': 'zh' }

for (const [locale, suffix] of Object.entries(targets)) {
  const dict = JSON.parse(fs.readFileSync(frontendDir + '/src/locales/' + locale + '.json', 'utf8'))
  const keys = Object.keys(en).sort((a, b) => a.localeCompare(b))
  const lines = ['key,English,translation']
  for (const key of keys) {
    lines.push([csvCell(key), csvCell(en[key]), csvCell(dict[key])].join(','))
  }
  const out = `docs/review-${suffix}.csv`
  fs.writeFileSync(out, lines.join('\n') + '\n', 'utf8')
  console.log(`${out}: ${keys.length} keys`)
}
