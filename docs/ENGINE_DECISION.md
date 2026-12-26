# Decisão de motor (item §22 da especificação)

## Comparação

| Critério | WebView (Chromium do sistema) | Chromium embutido (AndroidX WebView / CEF) | GeckoView |
|---|---|---|---|
| Extensões | não suporta | não suporta oficialmente no Android | WebExtensions suportadas, com `ensureBuiltIn`/`install` |
| Bloqueio de rastreamento rico | não | não expõe API de ETP | `ContentBlocking` com listas padrão do Firefox, fingerprinting protection, cookie banner |
| DoH/TRR | não controlável | parcial | configuração de TRR e URI |
| Isolamento por contexto | não há `contextId` por sessão | não | `contextId` por `GeckoSession` |
| Atualização independente do sistema | não (segue o sistema/Play) | não | sim, AAR versionado |
| Tamanho do APK | pequeno | grande | ~200 MB por ABI |
| Maturidade Android | alta | média | alta |
| Privacidade/telemetria | depende do OEM | depende | código aberto, sem telemetria se configuração limpa |

## Decisão

**GeckoView 144** (`org.mozilla.geckoview:geckoview:144.0.20251009125714`).

Motivos determinantes:
1. A especificação exige extensões (WebExtension), ETP configurável, DoH/TRR, HTTPS-only e isolamento por `contextId` — só o GeckoView expõe essas APIs.
2. `WebExtensionController` permite instalar extensões assinadas e manter a bridge interna.
3. `GeckoSessionSettings.contextId` entrega o isolamento real por área de trabalho e por web app.

Custos aceitos:
- APK grande (AAR de ~227 MB).
- Algumas APIs de UI (ex.: `GeckoView` não é Compose) exigem `AndroidView`.
- Extensões precisam ser assinadas; não é possível carregar extensões arbitrárias de terceiros sem assinatura válida.
- O autofill do Play Services não integra com formulários do GeckoView por padrão.

## Rejeitados

- **WebView**: não atende extensões nem ETP/TRR; `contextId` inexistente.
- **Chromium embutido**: sem API estável de extensões no Android e pacote maior sem ganho de recursos exigidos.
