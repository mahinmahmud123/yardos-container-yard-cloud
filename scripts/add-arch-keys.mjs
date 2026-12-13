import { frontendDir } from './_paths.mjs'
import fs from 'node:fs'

const values = {
  en: {
    declaredVsLive: '{declared} declared, {stopped} stopped',
    allDeclaredLive: 'All {count} declared services live'
  },
  'zh-CN': {
    declaredVsLive: 'å£°æ˜Ž {declared} ä¸ªï¼Œåœæ­¢ {stopped} ä¸ª',
    allDeclaredLive: 'å£°æ˜Žçš„ {count} ä¸ªæœåŠ¡å…¨éƒ¨åœ¨çº¿'
  },
  bn: {
    declaredVsLive: '{declared}à¦Ÿà¦¿ à¦˜à§‹à¦·à¦¿à¦¤, {stopped}à¦Ÿà¦¿ à¦¬à¦¨à§à¦§',
    allDeclaredLive: '{count}à¦Ÿà¦¿ à¦˜à§‹à¦·à¦¿à¦¤ à¦ªà¦°à¦¿à¦·à§‡à¦¬à¦¾ à¦¸à¦¬à¦‡ à¦¸à¦•à§à¦°à¦¿à¦¯à¦¼'
  },
  nl: {
    declaredVsLive: '{declared} gedeclareerd, {stopped} gestopt',
    allDeclaredLive: 'Alle {count} gedeclareerde services actief'
  },
  de: {
    declaredVsLive: '{declared} deklariert, {stopped} gestoppt',
    allDeclaredLive: 'Alle {count} deklarierten Dienste aktiv'
  },
  fr: {
    declaredVsLive: '{declared} dÃ©clarÃ©s, {stopped} arrÃªtÃ©s',
    allDeclaredLive: 'Les {count} services dÃ©clarÃ©s sont actifs'
  },
  es: {
    declaredVsLive: '{declared} declarados, {stopped} detenidos',
    allDeclaredLive: 'Los {count} servicios declarados estÃ¡n activos'
  },
  pt: {
    declaredVsLive: '{declared} declarados, {stopped} parados',
    allDeclaredLive: 'Todos os {count} serviÃ§os declarados estÃ£o ativos'
  }
}

for (const [locale, entries] of Object.entries(values)) {
  const file = frontendDir + '/src/locales/' + locale + '.json'
  const json = JSON.parse(fs.readFileSync(file, 'utf8'))
  Object.assign(json, entries)
  fs.writeFileSync(file, JSON.stringify(json, null, 2) + '\n', 'utf8')
  console.log(locale, Object.keys(json).length)
}
