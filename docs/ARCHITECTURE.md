# Arquitetura

## Visão geral

O Vela é um app Android de módulo único (`:app`) com pacotes isolados por domínio. A injeção de dependências é manual (`core/AppGraph`), sem framework, para manter o APK pequeno e o fluxo explícito.

```
VelaApplication
  └── AppGraph
        ├── VelaDatabase (Room)
        ├── SettingsStore (DataStore)
        ├── EngineController (GeckoRuntime)
        │     ├── BridgeManager (WebExtension embutida)
        │     └── VelaSession (uma por aba)
        ├── WorkspaceManager
        ├── TabManager
        ├── DownloadManager / ReaderManager / TtsController
        ├── UserscriptManager / CosmeticRuleManager
        ├── PrivacyManager
        ├── ExtensionManager
        ├── WebAppManager
        ├── BackupManager
        └── AiManager
```

## Motor

`EngineController.ensureRuntime(settings)` cria o `GeckoRuntime` com `GeckoRuntimeSettings`:
- `ContentBlocking` (ETP, cookie behavior, cookie banner mode, fingerprinting)
- `globalPrivacyControlEnabled`
- TRR (DoH) com modo e URI configuráveis
- HTTPS-only
- `isolatedProcess(true)` (conteúdo das páginas fora do processo do app)
- delegate de prompts de extensão que auto-aprova apenas a bridge embutida (`vela-bridge@vela.app`) e recusa instalações de terceiros fora da tela de extensões

`applySettings(settings)` reaplica os valores em tempo real quando o usuário muda ajustes; `updateSiteRules(rules)` alimenta o `SiteRule` em memória consultado por `VelaSession` em cada requisição de permissão.

### Sessões e isolamento

Cada `VelaSession` embrulha uma `GeckoSession` criada com `GeckoSessionSettings.Builder()`:
- `usePrivateMode(true)` para abas privadas
- `contextId(ws.contextId)` por área de trabalho (`vela-ws-<id>`), isolando cookies, local storage e cache
- `userAgentMode` / `viewportMode` alternáveis entre mobile e desktop

`contextId` da web app é `vela-webapp-<id>`, separado das áreas de trabalho.

### Abas

`TabManager` mantém:
- `StateFlow` de abas, grupos, abas fechadas, aba ativa, sessão ativa, split, foco e modo privado
- `sessions: ConcurrentHashMap<tabId, VelaSession>` criado sob demanda (`ensureSession`)
- persistência de `stateJson` da sessão (`SessionState.toString()`) e restauração via `GeckoSession.SessionState.fromString` + `restoreState`
- thumbnails JPEG de 360 px em `filesDir/thumbs` capturados por `capturePixels()`
- histórico com mesclagem de visitas dentro de 30 minutos

`VelaGeckoHostView` envolve um `GeckoView` e faz `releaseSession()` antes de `setSession()`, evitando exceção de sessão já definida; registra-se em `HostRegistry` para captura de thumbnails.

### Bridge

A bridge é uma WebExtension MV2 embutida em `assets/vela_bridge/` (background + content script). O background conecta `connectNative("vela")`; o content script executa comandos recebidos via `browser.runtime.sendMessage`. `BridgeManager` mantém uma `Port` por `GeckoSession` e demultiplexa respostas por `id` via `CancellableContinuation`.

Comandos: `eval`, `evalAsync`, `injectCss`, `removeCss`, `domHtml`, `domOutline`, `find`, `readerExtract`, `setVideoRate`, `pickElementStart`, `pickElementCancel`.

Usada por: modo leitura, DevTools, busca na página, userscripts, regras cosméticas, captura de elemento.

## Dados

Room versão 1 com 12 entidades: `workspaces`, `tab_groups`, `tabs`, `closed_tabs`, `history`, `bookmarks`, `downloads`, `articles`, `userscripts`, `cosmetic_rules`, `web_apps`, `site_rules`.

DataStore Preferences (`vela_prefs`) guarda ajustes. Não há migração destrutiva implícita; qualquer mudança de schema futura exige `Migration`.

## Fluxo de navegação

`VelaApp` usa roteamento por estado (`route` + pilha) em vez de `navigation-compose`. A tela `BrowserScreen` permanece como raiz; `BrowserScreen` renderiza `HomeOverlay` quando a aba ativa está sem URL.

## Diálogos e permissões

`VelaSession` expõe `dialog: StateFlow<DialogRequest?>` e `permissionPrompt: StateFlow<DialogRequest?>`. `BrowserScreen` observa os flows da sessão focada e resolve via `resolveDialog(value)` / `resolvePermission(allow)`. Tipos: `alert`, `confirm`, `text`, `auth`, `choice`, `external_app`, `permission`.

## Backup

Formato binário: `VELA1` (5 bytes) | salt 16 | IV 12 | ciphertext+tag AES-256-GCM. Chave derivada com PBKDF2-HMAC-SHA256 (200 000 iterações, 256 bits). Nunca inclui cookies, sessões privadas, senhas ou PINs.
