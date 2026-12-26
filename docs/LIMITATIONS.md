# Limitações conhecidas — 0.2.0

1. **Sem imagem de referência visual.** O anexo da especificação não continha imagem; a identidade "Vela" é provisória e original.
2. **APK grande.** O GeckoView embute bibliotecas nativas pesadas; o APK debug fica na casa de ~500 MB.
3. **Extensões exigem assinatura.** O GeckoView recusa WebExtensions sem assinatura válida de distribuidor confiável. A bridge embutida é auto-aprovada; extensões de terceiros passam pela tela de extensões.
4. **Autofill/Google Password Manager.** O Vela não conecta o `AutofillService` do Google Play Services aos formulários do GeckoView, não exporta senhas e não implementa passkeys na UI. A tela "Senhas e autofill" descreve esse estado.
5. **IA local.** Nenhum modelo é embutido ou baixado. `AiManager` responde `disponível = false` e retorna `null`; nada é enviado para servidores.
6. **Proxy/SOCKS5/Tor.** Não há UI nem configuração de proxy em 0.2.0.
7. **Gestos.** Os deslizes são aplicados à superfície do navegador conforme as ações configuradas (voltar/avançar/abas). O reconhecimento só atua quando a página não pode rolar horizontalmente naquela direção; conteúdo com scroll horizontal mantém o gesto de rolagem.
8. **Bloqueio de imagens.** Aplicado via preferência do Gecko; pode não bloquear imagens já presentes no cache ou carregadas como background CSS. Recarregue a página após alternar.
9. **User agent customizado.** Aplicado às sessões do navegador; alterações podem exigir recarregar a página para surtir efeito, e sites ainda podem detectar o cliente por outros sinais.
10. **Limpar ao sair.** Usa `cookiePurging` do Gecko (`ContentBlocking.Settings.cookiePurging`): limpa cookies e dados de sites no encerramento do runtime, mas não apaga downloads, histórico ou favoritos do Vela. Para esses, use as ações manuais de Privacidade.
11. **Tradução.** Usa API pública gratuita (MyMemory/LibreTranslate) com limites de taxa e sem garantia de disponibilidade; o texto enviado é processado por servidores de terceiros.
12. **QR.** O leitor decodifica arquivos de imagem; não há scanner por câmera.
13. **Downloads sem pausa/retomada.** Cancelar interrompe e marca como cancelado; não há retomada por `Range`.
14. **Reader.** A extração é heurística (content script próprio); páginas com paywall ou renderização por canvas podem produzir texto incompleto.
15. **DevTools.** Console e DOM apenas; sem network inspector ou breakpoints.
16. **Backup.** Restauração sobrescreve por chave (id); não há resolução de conflitos nem backup incremental.
17. **Vault PIN/biometria.** `LockManager` está implementado como utilitário; a tela de bloqueio do app na inicialização não foi ligada.
18. **Schema v1.** Sem migrações; mudar entidades exige incrementar versão e adicionar `Migration`.
