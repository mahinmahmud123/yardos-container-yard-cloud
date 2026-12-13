import { frontendDir } from './_paths.mjs'
import fs from 'node:fs'

const values = {
  en: {
    llmCardTitle: 'LLM provider',
    llmCardSubtitle: 'Test the dispatcher OpenAI-compatible provider; only the mode and model are shown',
    llmTag: 'AI',
    llmTestButton: 'Test provider',
    llmModeLlm: 'LLM mode',
    llmModeRule: 'Rule-based mode',
    llmKeySet: 'API key configured',
    llmNoKey: 'No API key - rule-based',
    llmProviderHint: 'The key is read from YARD_LLM_API_KEY at runtime and is never returned by the API.',
    llmNeverKey: 'The API key is never exposed'
  },
  'zh-CN': {
    llmCardTitle: 'LLM æä¾›å•†',
    llmCardSubtitle: 'æµ‹è¯•è°ƒåº¦å™¨çš„ OpenAI å…¼å®¹æä¾›å•†ï¼Œä»…æ˜¾ç¤ºæ¨¡å¼å’Œæ¨¡åž‹',
    llmTag: 'AI',
    llmTestButton: 'æµ‹è¯•æä¾›å•†',
    llmModeLlm: 'LLM æ¨¡å¼',
    llmModeRule: 'è§„åˆ™æ¨¡å¼',
    llmKeySet: 'å·²é…ç½® API å¯†é’¥',
    llmNoKey: 'æœªé…ç½® API å¯†é’¥ - è§„åˆ™æ¨¡å¼',
    llmProviderHint: 'å¯†é’¥åœ¨è¿è¡Œæ—¶ä»Ž YARD_LLM_API_KEY è¯»å–ï¼ŒæŽ¥å£ç»ä¸è¿”å›žå¯†é’¥ã€‚',
    llmNeverKey: 'API å¯†é’¥ç»ä¸å¤–æ³„'
  },
  bn: {
    llmCardTitle: 'LLM à¦¸à¦°à¦¬à¦°à¦¾à¦¹à¦•à¦¾à¦°à§€',
    llmCardSubtitle: 'à¦¡à¦¿à¦¸à¦ªà§à¦¯à¦¾à¦šà¦¾à¦°à§‡à¦° OpenAI-à¦¸à¦¾à¦®à¦žà§à¦œà¦¸à§à¦¯à¦ªà§‚à¦°à§à¦£ à¦¸à¦°à¦¬à¦°à¦¾à¦¹à¦•à¦¾à¦°à§€ à¦ªà¦°à§€à¦•à§à¦·à¦¾ à¦•à¦°à§à¦¨; à¦¶à§à¦§à§ à¦®à§‹à¦¡ à¦“ à¦®à¦¡à§‡à¦² à¦¦à§‡à¦–à¦¾à¦¨à§‹ à¦¹à¦¯à¦¼',
    llmTag: 'AI',
    llmTestButton: 'à¦¸à¦°à¦¬à¦°à¦¾à¦¹à¦•à¦¾à¦°à§€ à¦ªà¦°à§€à¦•à§à¦·à¦¾ à¦•à¦°à§à¦¨',
    llmModeLlm: 'LLM à¦®à§‹à¦¡',
    llmModeRule: 'à¦¨à¦¿à¦¯à¦¼à¦®à¦­à¦¿à¦¤à§à¦¤à¦¿à¦• à¦®à§‹à¦¡',
    llmKeySet: 'API à¦•à§€ à¦•à¦¨à¦«à¦¿à¦—à¦¾à¦° à¦•à¦°à¦¾ à¦†à¦›à§‡',
    llmNoKey: 'API à¦•à§€ à¦¨à§‡à¦‡ - à¦¨à¦¿à¦¯à¦¼à¦®à¦­à¦¿à¦¤à§à¦¤à¦¿à¦•',
    llmProviderHint: 'à¦•à§€à¦Ÿà¦¿ à¦°à¦¾à¦¨à¦Ÿà¦¾à¦‡à¦®à§‡ YARD_LLM_API_KEY à¦¥à§‡à¦•à§‡ à¦ªà¦¡à¦¼à¦¾ à¦¹à¦¯à¦¼ à¦à¦¬à¦‚ API à¦•à¦–à¦¨à§‹ à¦¤à¦¾ à¦«à§‡à¦°à¦¤ à¦¦à§‡à¦¯à¦¼ à¦¨à¦¾à¥¤',
    llmNeverKey: 'API à¦•à§€ à¦•à¦–à¦¨à§‹ à¦ªà§à¦°à¦•à¦¾à¦¶ à¦•à¦°à¦¾ à¦¹à¦¯à¦¼ à¦¨à¦¾'
  },
  nl: {
    llmCardTitle: 'LLM-provider',
    llmCardSubtitle: 'Test de OpenAI-compatibele provider van de dispatcher; alleen modus en model worden getoond',
    llmTag: 'AI',
    llmTestButton: 'Provider testen',
    llmModeLlm: 'LLM-modus',
    llmModeRule: 'Regelgebaseerde modus',
    llmKeySet: 'API-sleutel ingesteld',
    llmNoKey: 'Geen API-sleutel - regelgebaseerd',
    llmProviderHint: 'De sleutel wordt tijdens runtime uit YARD_LLM_API_KEY gelezen en nooit door de API teruggegeven.',
    llmNeverKey: 'De API-sleutel wordt nooit getoond'
  },
  de: {
    llmCardTitle: 'LLM-Anbieter',
    llmCardSubtitle: 'Den OpenAI-kompatiblen Anbieter des Dispatchers testen; nur Modus und Modell werden angezeigt',
    llmTag: 'KI',
    llmTestButton: 'Anbieter testen',
    llmModeLlm: 'LLM-Modus',
    llmModeRule: 'Regelbasierter Modus',
    llmKeySet: 'API-SchlÃ¼ssel konfiguriert',
    llmNoKey: 'Kein API-SchlÃ¼ssel - regelbasiert',
    llmProviderHint: 'Der SchlÃ¼ssel wird zur Laufzeit aus YARD_LLM_API_KEY gelesen und nie von der API zurÃ¼ckgegeben.',
    llmNeverKey: 'Der API-SchlÃ¼ssel wird nie offengelegt'
  },
  fr: {
    llmCardTitle: 'Fournisseur LLM',
    llmCardSubtitle: "Tester le fournisseur compatible OpenAI du dispatcher ; seuls le mode et le modÃ¨le sont affichÃ©s",
    llmTag: 'IA',
    llmTestButton: 'Tester le fournisseur',
    llmModeLlm: 'Mode LLM',
    llmModeRule: 'Mode Ã  rÃ¨gles',
    llmKeySet: 'ClÃ© API configurÃ©e',
    llmNoKey: 'Pas de clÃ© API - mode Ã  rÃ¨gles',
    llmProviderHint: "La clÃ© est lue dans YARD_LLM_API_KEY Ã  l'exÃ©cution et n'est jamais renvoyÃ©e par l'API.",
    llmNeverKey: "La clÃ© API n'est jamais exposÃ©e"
  },
  es: {
    llmCardTitle: 'Proveedor LLM',
    llmCardSubtitle: 'Prueba el proveedor compatible con OpenAI del despachador; solo se muestran el modo y el modelo',
    llmTag: 'IA',
    llmTestButton: 'Probar proveedor',
    llmModeLlm: 'Modo LLM',
    llmModeRule: 'Modo basado en reglas',
    llmKeySet: 'Clave API configurada',
    llmNoKey: 'Sin clave API - basado en reglas',
    llmProviderHint: 'La clave se lee de YARD_LLM_API_KEY en tiempo de ejecuciÃ³n y la API nunca la devuelve.',
    llmNeverKey: 'La clave API nunca se expone'
  },
  pt: {
    llmCardTitle: 'Provedor LLM',
    llmCardSubtitle: 'Teste o provedor compatÃ­vel com OpenAI do despachante; apenas o modo e o modelo sÃ£o exibidos',
    llmTag: 'IA',
    llmTestButton: 'Testar provedor',
    llmModeLlm: 'Modo LLM',
    llmModeRule: 'Modo baseado em regras',
    llmKeySet: 'Chave de API configurada',
    llmNoKey: 'Sem chave de API - baseado em regras',
    llmProviderHint: 'A chave Ã© lida de YARD_LLM_API_KEY em tempo de execuÃ§Ã£o e a API nunca a retorna.',
    llmNeverKey: 'A chave de API nunca Ã© exposta'
  }
}

for (const [locale, entries] of Object.entries(values)) {
  const file = frontendDir + '/src/locales/' + locale + '.json'
  const json = JSON.parse(fs.readFileSync(file, 'utf8'))
  Object.assign(json, entries)
  fs.writeFileSync(file, JSON.stringify(json, null, 2) + '\n', 'utf8')
  console.log(locale, Object.keys(json).length)
}
