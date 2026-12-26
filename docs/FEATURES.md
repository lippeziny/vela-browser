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
- QR/scan: não implementado (ver pendências)
- tradução: não implementada (ver pendências)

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
- gestos: configurações de ações persistidas (ver limitações de aplicação)
- IA local: interface e estado honesto (`AiManager` sempre indisponível em 0.1.0)

## Pendente / parcial

- IA local de fato (nenhum runtime de modelo embutido; chamadas retornam nulo)
- autofill/gerenciador de senhas integrado ao sistema e passkeys (apenas tela de status honesta)
- SOCKS5/Tor e proxy configurável (estrutura não exposta na UI; GeckoView não tem API pública simples de proxy por runtime)
- Neko / visualização remota
- mini-apps locais
- visualização virtual de autofill
- Eruda e ferramentas externas de depuração
- biblioteca completa de gestos (os ajustes existem; a aplicação dos gestos na superfície do navegador não está ligada)
- tradução de página, leitura em voz com seleção de voz/idioma por site
- QR scanner (câmera) e geração de QR
- compartilhamento avançado (texto, captura de página)
- bloqueio de imagens (chave existe em SettingsData, sem efeito na UI/engine)
- custom user agent (chave existe, sem efeito)
- clear-on-exit (chave existe; limpeza manual disponível)
- Picture-in-picture e controles de mídia em notificação
- migrações de banco (schema v1 apenas)
- visualização em grade de abas (layout salvo; UI usa lista)
