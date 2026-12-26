# Limitações conhecidas — 0.3.0

1. **Sem imagem de referência visual.** O anexo da especificação não continha imagem; a identidade "Vela" é provisória e original.
2. **APK grande.** O GeckoView embute bibliotecas nativas pesadas; o APK debug fica na casa de ~500 MB.
3. **Extensões exigem assinatura.** O GeckoView recusa WebExtensions sem assinatura válida de distribuidor confiável. A bridge embutida é auto-aprovada; extensões de terceiros passam pela tela de extensões.
4. **Autofill/Google Password Manager.** O Vela não conecta o `AutofillService` do Google Play Services aos formulários do GeckoView, não exporta senhas e não implementa passkeys na UI. A tela "Senhas e autofill" descreve esse estado.
5. **IA local.** Nenhum modelo é embutido ou baixado. `AiManager` responde `disponível = false` e retorna `null`; nada é enviado para servidores.
6. **Proxy/SOCKS5/Tor.** Proxy HTTP e SOCKS5 configurado via YAML de boot do Gecko (`configFilePath` em `filesDir/gecko_proxy.yaml`); a mudança vale na próxima abertura do app. Sem autenticação de proxy, sem regras por site e sem Tor embutido — para Tor, aponte SOCKS5 para 127.0.0.1:9050 com Orbot. DNS remoto só para SOCKS5.
7. **Gestos.** Os deslizes são aplicados à superfície do navegador conforme as ações configuradas (voltar/avançar/abas). O reconhecimento só atua quando a página não pode rolar horizontalmente naquela direção; conteúdo com scroll horizontal mantém o gesto de rolagem.
8. **Bloqueio de imagens.** Usa a preferência do Gecko `permissions.default.image` via `GeckoPreferenceController` (API experimental): bloqueia imagens http/https (inclui `TYPE_IMAGE`/`TYPE_IMAGESET`); `data:`/`blob:` e imagens já carregadas permanecem até recarregar. Alternar exige recarregar a página.
9. **User agent customizado.** Aplicado às sessões do navegador; alterações podem exigir recarregar a página para surtir efeito, e sites ainda podem detectar o cliente por outros sinais.
10. **Limpar ao sair.** Ao marcar a opção, o Vela chama `StorageController.clearData(ALL)` do Gecko (cookies, cache, histórico do Gecko, DOM storage, permissões, sessões de auth) e apaga o histórico do app na inicialização seguinte e ao fechar a atividade; favoritos, downloads e senhas do Vela não são apagados. O Android pode matar o processo sem callback — por isso a limpeza também roda no próximo boot. `cookiePurging` continua ativo como camada extra de ETP.
11. **Tradução.** Usa API pública gratuita (MyMemory/LibreTranslate) com limites de taxa e sem garantia de disponibilidade; o texto enviado é processado por servidores de terceiros.
12. **QR.** O leitor decodifica arquivos de imagem; não há scanner por câmera.
13. **Downloads sem pausa/retomada.** Cancelar interrompe e marca como cancelado; não há retomada por `Range`.
14. **Reader.** A extração é heurística (content script próprio); páginas com paywall ou renderização por canvas podem produzir texto incompleto.
15. **DevTools.** Console e DOM apenas; sem network inspector ou breakpoints.
16. **Backup.** Restauração sobrescreve por chave (id); não há resolução de conflitos nem backup incremental.
17. **Vault PIN/biometria.** `LockManager` está implementado como utilitário; a tela de bloqueio do app na inicialização não foi ligada.
18. **Schema v1.** Sem migrações; mudar entidades exige incrementar versão e adicionar `Migration`.

19. **Atualizações in-app.** Consulta a API pública do GitHub (limite de 60 req/h sem token) e baixa o APK debug anexado à release; a instalação depende de permitir "instalar apps desconhecidos" para o Vela. Sem verificação de assinatura do APK baixado.
20. **PiP.** Só entra pelo botão quando a página reporta mídia ativa (`MediaSession`); não há auto-entrada em fullscreen web nem PiP para vídeo em canvas sem MediaSession. A janela PiP mostra o conteúdo web; controles de mídia do sistema refletem o MediaSession do Gecko.
21. **Eruda.** Carregado do CDN `cdn.jsdelivr.net/npm/eruda` via injeção da bridge; sites com CSP restritiva podem bloquear o script, e é necessário internet.
