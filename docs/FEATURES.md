# Recursos — implementado vs pendente

## Implementado (0.1.0)

Navegação e abas
- criação/fechamento/restauração de abas, abas fixadas, renomear
- árvore de abas (parent/child com proteção contra ciclo) e colapso
- grupos de abas (criar, renomear cor, recolher, mover aba, excluir)
- lista de abas fechadas reabríveis
- divisão de tela com duas sessões, troca e foco por painel
- modo privado com `GeckoSession` `usePrivateMode` e limpeza real de contexto (`clearDataForSessionContext`) + remoção de downloads privados
- áreas de trabalho com `contextId` próprio, CRUD e limpeza de armazenamento

Privacidade
- ETP: desligado / padrão / estrito (`ContentBlocking.AntiTracking`)
- cookie behavior configurável, banner de cookies (off/rejeitar/rejeitar ou aceitar)
- fingerprinting protection, Global Privacy Control
- somente HTTPS (allow all / private / always em `GeckoRuntimeSettings`)
- DoH via TRR com modo e URI editáveis
- regras por site persistidas (JS, ETP, notificações, localização, câmera/mic, autoplay, banner)
- indicador de bloqueios por página (`ContentBlockingController`)
- limpeza de histórico e dados de sites por área de trabalho

Conteúdo e produtividade
- modo leitura com extração real (algoritmo próprio no content script), biblioteca offline, busca, favoritos, progresso
- TTS com `TextToSpeech`, chunking e progresso
- busca na página via bridge
- downloads próprios com progresso, tamanho, SHA-256 e verificação, abrir/compartilhar via FileProvider
- histórico por área de trabalho com mesclagem por URL
- favoritos com pastas e tags informadas

Motor e extensões
- WebExtensions: listar, instalar por URL, instalar `.xpi` local, ativar/desativar, atualizar, remover
- userscripts compatíveis com Greasemonkey (`@name`, `@description`, `@match`, `@include`, `@run-at`) com injeção via bridge
- regras cosméticas por domínio com captura de elemento na página
- DevTools interno: console JS (`evalResult`) e árvore DOM (`domOutline`)
- bridge WebExtension embutida (`vela-bridge@vela.app`)

Outros
- web apps em tela cheia em contexto isolado, atalhos dinâmicos, PIN SHA-256 com desbloqueio
- backup/restauração criptografados (AES-256-GCM, PBKDF2 200k) via SAF
- cofre: PIN PBKDF2 + BiometricPrompt (utilitário `LockManager`)
- gestos: preferências de ações persistidas
- IA local: interface e estado honesto (`AiManager` sempre indisponível)

## Implementado em 0.2.0

Interface
- chrome do navegador redesenhado: barra de endereço em pílula flutuante, menu popup e barra inferior animada
- abas em grade: layout em grade implementado e alternável com a lista

Ferramentas e privacidade
- QR: geração de QR para a URL atual e leitura/decodificação de QR a partir de arquivo de imagem
- tradução de página/texto via endpoint MyMemory/LibreTranslate (API pública)
- share sheet do Android para compartilhar URL/página
- user agent customizado aplicado às sessões
- bloqueio de imagens via preferência do Gecko
- gestos de deslize aplicados à superfície do navegador (esquerda/direita/cima/baixo configuráveis)
- limpar ao sair via `cookiePurging` do Gecko (cookies/dados de sites no encerramento)

## Pendente / parcial

- IA local de fato (nenhum runtime de modelo embutido; chamadas retornam nulo)
- autofill/gerenciador de senhas integrado ao sistema e passkeys (apenas tela de status honesta)
- visualização virtual de autofill
- SOCKS5/Tor e proxy configurável (estrutura não exposta na UI; GeckoView não tem API pública simples de proxy por runtime)
- Neko / visualização remota
- mini-apps locais
- Eruda e ferramentas externas de depuração
- Picture-in-picture e controles de mídia em notificação
- pausa/retomada de downloads (cancelar interrompe; sem retomada por `Range`)
- bloqueio do app na inicialização com PIN/biometria do cofre (utilitário existe; tela de lock não ligada)
- seleção de voz/idioma do TTS por site
- captura de página em imagem
- migrações de banco (schema v1 apenas)

## Implementado em 0.3.0

- **Atualizações in-app**: `UpdateManager` consulta `https://api.github.com/repos/lippeziny/vela-browser/releases/latest`, compara versão semântica com a instalada, lista notas e tamanho do APK, baixa o asset `.apk` em `filesDir/updates/vela-update.apk` com progresso, entrega via FileProvider e dispara `ACTION_VIEW` do instalador. Pede permissão de instalar apps desconhecidos (`REQUEST_INSTALL_PACKAGES` + `ACTION_MANAGE_UNKNOWN_APP_SOURCES`) quando necessário. Verificação automática ao abrir configurável em Ajustes > Navegador; tela Ajustes > Extra > Atualizações para checar manualmente.
- **Grade de abas**: layout de 2 colunas com cartões (título, URL, indicador de aba ativa, fechar, dividir, opções), alternável por botão na tela de abas ou por Ajustes > Aparência > Abas.

## Implementado em 0.3.0 (motor)

- **Bloqueio de imagens real**: `GeckoPreferenceController.setGeckoPref("permissions.default.image", 2|1, PREF_BRANCH_USER)` aplicado na criação do runtime e ao alternar em Ajustes > Privacidade.
- **Limpar ao sair real**: `EngineController.clearAllData()` via `StorageController.ClearFlags.ALL`; executado no boot seguinte e em `MainActivity.onDestroy` quando `isFinishing`; histórico do app limpo junto.

## Implementado em 0.4.0

- **Picture-in-Picture (vídeo)**: `MediaSession.Delegate` na `VelaSession` expõe `PageState.mediaActive`; botão PiP na barra superior quando ativo (API 26+). `MainActivity` entra em PiP (`supportsPictureInPicture`, 16:9), oculta a chrome do navegador durante o PiP e notifica `CompositorController.onPipModeChanged`. Sem auto-entrada por fullscreen da web; só botão explícito.

## Implementado em 0.5.0

- **Proxy HTTP/SOCKS5**: Ajustes > Privacidade > Rede; `EngineController` gera YAML (`network.proxy.*`) e usa `GeckoRuntimeSettings.Builder.configFilePath`; aplica ao reiniciar.

## Implementado em 0.6.0

- **Eruda no DevTools**: botão "Eruda" no painel Desenvolvedor injeta o console móvel via `bridge.eval` raw (CDN jsDelivr); depende da rede e da CSP da página.
