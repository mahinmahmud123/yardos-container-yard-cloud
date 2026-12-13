import fs from 'node:fs'
import path from 'node:path'
import { frontendDir, repoRoot } from './_paths.mjs'

const root = path.join(frontendDir, 'src')
const allowPath = path.join(repoRoot, 'scripts', 'i18n-allowlist.json')
const allow = fs.existsSync(allowPath)
  ? JSON.parse(fs.readFileSync(allowPath, 'utf8'))
  : { rawTextPatterns: [], rawTextExact: [] }

const exact = new Set((allow.rawTextExact || []).map((value) => value.toLowerCase()))
const patterns = (allow.rawTextPatterns || []).map((value) => new RegExp(value, 'u'))

const files = []
function walk(dir) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name)
    if (entry.isDirectory()) {
      if (entry.name === 'locales') continue
      walk(full)
    } else if (entry.name.endsWith('.vue') || entry.name.endsWith('.js')) {
      files.push(full)
    }
  }
}
walk(root)

function lineOf(text, index) {
  return text.slice(0, index).split('\n').length
}

function allowed(text) {
  const clean = text.replace(/\s+/g, ' ').trim()
  if (!clean) return true
  if (exact.has(clean.toLowerCase())) return true
  return patterns.some((pattern) => pattern.test(clean))
}

function looksLikeCode(text) {
  const clean = text.trim()
  if (clean.length < 3) return true
  if (!/[A-Za-z]/.test(clean)) return true
  if (/^(https?:|\/|\.|#|@|--|var\(|rgba?\(|hsla?\()/.test(clean)) return true
  if (/^(true|false|null|undefined|function|return|const|let|var|import|export|new|await|async)$/.test(clean)) return true
  if (/^[a-z0-9_-]+$/i.test(clean) && !/\s/.test(clean)) return true
  if (/^[A-Z][A-Z0-9_]+$/.test(clean)) return true
  if (/^[a-z]+([A-Z][a-z0-9]*)+$/.test(clean)) return true
  if (/^[a-z0-9]+([._-][a-z0-9]+)+$/i.test(clean)) return true
  if (/^\d+(\.\d+)?(px|ms|s|%|em|rem|vh|vw)?$/i.test(clean)) return true
  if (/^[a-z-]+(\s+[a-z-]+)+$/i.test(clean) && clean.split(/\s+/).length > 6) return false
  return false
}

const findings = []

for (const file of files) {
  const text = fs.readFileSync(file, 'utf8')

  const templateMatch = text.match(/<template>([\s\S]*?)<\/template>/)
  if (templateMatch) {
    const template = templateMatch[1]
    const offset = templateMatch.index + '<template>'.length

    // Remove comments and mustaches so their contents are not reported twice.
    const scrubbed = template
      .replace(/<!--[\s\S]*?-->/g, (value) => value.replace(/[^\n]/g, ' '))
      .replace(/\{\{[\s\S]*?\}\}/g, (value) => value.replace(/[^\n]/g, ' '))

    const textNode = />([^<>]+)</g
    let match
    while ((match = textNode.exec(scrubbed)) !== null) {
      const value = match[1].replace(/\s+/g, ' ').trim()
      if (!value || allowed(value) || looksLikeCode(value)) continue
      findings.push({ file, line: lineOf(text, offset + match.index), kind: 'template-text', text: value })
    }

    const attribute = /(?<!:)\b(placeholder|title|aria-label|alt)="([^"]+)"/g
    while ((match = attribute.exec(scrubbed)) !== null) {
      const value = match[2].replace(/\s+/g, ' ').trim()
      if (!value || allowed(value) || looksLikeCode(value)) continue
      findings.push({ file, line: lineOf(text, offset + match.index), kind: `attr-${match[1]}`, text: value })
    }
  }

  const scriptMatch = text.match(/<script[^>]*>([\s\S]*?)<\/script>/)
  if (!scriptMatch) continue
  const script = scriptMatch[1]
  const offset = scriptMatch.index + scriptMatch[0].indexOf('>') + 1
  const scriptLines = script.split('\n')
  let scriptLineStart = 0
  for (const line of scriptLines) {
    const lineOffset = offset + scriptLineStart
    scriptLineStart += line.length + 1
    if (/^\s*(import|export\s+\{|from)\b/.test(line)) continue
    const stringLiteral = /(['"])((?:\\.|(?!\1)[^\\\n]){2,}?)\1/g
    let match
    while ((match = stringLiteral.exec(line)) !== null) {
      const value = match[2]
      const clean = value.replace(/\s+/g, ' ').trim()
      if (!clean || allowed(clean) || looksLikeCode(clean)) continue
      const words = clean.split(/\s+/)
      if (words.length < 2 && !/[.!?]$/.test(clean)) continue
      if (words.length < 3 && !/[.!?]$/.test(clean)) {
        if (!/[a-z]{3,}\s+[a-z]{3,}/i.test(clean)) continue
      }
      const before = line.slice(0, match.index).trimEnd()
      const after = line.slice(match.index + match[0].length).trimStart()
      if ((before.endsWith('{') || before.endsWith(',')) && after.startsWith(':')) continue
      if (/^[A-Z_]+$/.test(clean)) continue
      findings.push({ file, line: lineOf(text, lineOffset + match.index), kind: 'script-string', text: clean })
    }
  }
}

findings.sort((a, b) => a.file.localeCompare(b.file) || a.line - b.line)
const json = process.argv.includes('--json')
if (json) {
  console.log(JSON.stringify(findings, null, 2))
} else {
  for (const finding of findings) {
    console.log(`${finding.file}:${finding.line} [${finding.kind}] ${finding.text}`)
  }
  console.log(`\n${findings.length} raw-text candidate(s) in ${files.length} files.`)
}
if (findings.length > 0 && !process.argv.includes('--report')) process.exitCode = 1
