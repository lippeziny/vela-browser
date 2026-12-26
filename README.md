# Vela

Navegador Android de código aberto construído com **Kotlin**, **Jetpack Compose** e **GeckoView** (motor do Firefox). Sem telemetria, sem serviços proprietários. Versão 0.2.0.

## Identidade

Não havia imagem de referência no anexo; a identidade visual é original e provisória:
- fundo azul-marinho profundo `#0B1020` / `#0E1526`, superfícies `#111A2E` / `#16233D`
- acento teal `#5EEAD4`, secundário âmbar `#F5B95F`, texto `#F4F7FB`
- tema claro em papel `#F6F1E7`
- cards arredondados (16–20 dp), barra de endereço em pílula

## Estado

Correção 0.6.2:
- corrige crash de inicialização: `TabManager.refreshActiveSession` consultava `ConcurrentHashMap` com id nulo ao carregar workspace
- diagnósticos gravam `Download/vela-boot.txt` sem duplicar arquivos

Correção 0.6.1:
- diagnósticos de inicialização e falha gravados em `Download/vela-boot.log`, `Download/vela-crash.txt` e `Download/vela-exit-info.txt` (motivo de saída do processo anterior via ActivityManager)
- bloqueio de imagens só aplica a preferência experimental do Gecko quando o ajuste muda (evita chamada no boot padrão)

Novidades 0.6.0:
- console Eruda injetável pelo painel Desenvolvedor

Novidades 0.5.0:
- proxy HTTP/SOCKS5 configurável (Ajustes > Privacidade > Rede; aplica ao reiniciar)

Novidades 0.4.0:
- Picture-in-picture: botão PiP na barra superior quando há mídia ativa na página; o conteúdo web ocupa a janela PiP sem a chrome do navegador; Gecko notificado via `onPipModeChanged`

Novidades 0.3.0:
- verificador de atualizações no GitHub: consulta a última release ao abrir (ajustável em Ajustes), compara versão, baixa o APK e abre o instalador do Android; permissão de fontes desconhecidas solicitada quando necessária
- grade de abas em 2 colunas (Ajustes > Abas > Grade ou botão na tela de abas)

Funcional neste APK:
- abas (lista, árvore parent/child, grupos, abas fechadas), abas privadas com limpeza real de contexto
- áreas de trabalho com `contextId` isolado no GeckoView
- visualização em divisão (duas sessões)
- privacidade: ETP (desligado/padrão/estrito), cookie behavior, banner de cookies, fingerprinting protection, GPC, DoH (TRR), HTTPS-only, regras por site
- modo leitura com extração real via bridge, biblioteca offline e TTS (TextToSpeech)
- download próprio com progresso, SHA-256 e abertura via FileProvider
- favoritos (pastas/tags/busca), histórico por área de trabalho
- extensões WebExtension (instalar por URL/.xpi, ativar/desativar, remover, atualizar)
- userscripts compatíveis com Greasemonkey (`@match`, `@include`, `@@run-at`)
- regras cosméticas com captura de elemento na página
- DevTools interno: console JS e árvore DOM via bridge
- web apps em tela cheia com contexto isolado, PIN opcional e atalhos dinâmicos
- backup criptografado AES-256-GCM (PBKDF2-HMAC-SHA256, 200k iterações) via SAF
- cofre com PIN (PBKDF2) e BiometricPrompt
- gestos de deslize na superfície do navegador (voltar/avançar/abas)
- chrome redesenhado (barra em pílula flutuante, menu popup, barra inferior animada)
- QR (gerar e ler imagem), tradução de página/texto (MyMemory/LibreTranslate), share sheet
- user agent customizado, bloqueio de imagens, limpar ao sair, abas em grade

Nota 0.2.0: a paleta e o tema original foram mantidos; o chrome do navegador foi redesenhado.

Pendente / não incluído — ver `docs/FEATURES.md` e `docs/LIMITATIONS.md`.

## Construir

Requisitos: JDK 17, Android SDK com `platforms;android-36` e `build-tools;36.0.0`, Gradle 8.13.

```bash
gradle --no-daemon assembleDebug
# APK em app/build/outputs/apk/debug/app-debug.apk
```

O workflow `.github/workflows/android.yml` compila o APK de debug e publica o artefato `vela-debug-apk`.
`minSdk 26`, `compileSdk 36`, `targetSdk 36`.

## Releases

O workflow `.github/workflows/release.yml` ("Release Vela APK") compila o APK de debug e publica em GitHub Releases ao receber uma tag `vX.Y.Z` ou ao ser executado manualmente (Actions → "Release Vela APK", input `tag`; vazio usa `v0.2.0`).

```bash
git tag v0.2.0
git push origin v0.2.0
```

O asset publicado é `vela-debug.apk` (build de debug, aproximadamente 500 MB devido ao GeckoView); não é build assinado para produção. Notas da release são geradas automaticamente e incluem links para `docs/FEATURES.md`, `docs/LIMITATIONS.md` e `docs/TEST_PLAN.md`.

## Arquitetura

Um único módulo `:app` com pacotes separados por responsabilidade (espelhando os módulos lógicos da especificação):

```
app/src/main/java/app/vela/browser/
  core/         AppGraph (DI manual), VelaApplication
  engine/       EngineController, VelaSession, BridgeManager, VelaGeckoHostView, GeckoAwait
  browser/      TabManager, WorkspaceManager, UrlUtils
  data/db/      Room entities, DAOs, VelaDatabase
  data/prefs/   SettingsStore (DataStore)
  privacy/      PrivacyManager
  downloads/    DownloadManager
  reader/       ReaderManager, TtsController
  scripts/      UserscriptManager, CosmeticRuleManager
  extensions/   ExtensionManager
  webapps/      WebAppManager, WebAppActivity
  backup/       BackupManager
  vault/        LockManager
  ai/           AiManager (scaffold honesto)
  ui/           MainActivity, VelaApp, theme, components, screens
```

Detalhes em `docs/ARCHITECTURE.md` e decisão de motor em `docs/ENGINE_DECISION.md`.

## Licença

MIT — ver `LICENSE`.
