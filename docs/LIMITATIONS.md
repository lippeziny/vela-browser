# Limitações conhecidas — 0.1.0

1. **Sem imagem de referência visual.** O anexo da especificação não continha imagem; a identidade "Vela" é provisória e original.
2. **APK grande.** O GeckoView 144 AAR tem cerca de 227 MB; o APK debug resultante fica na casa de 150–250 MB.
3. **Extensões exigem assinatura.** O GeckoView recusa WebExtensions sem assinatura válida de distribuidor confiável. A bridge embutida é auto-aprovada; extensões de terceiros passam pela tela de extensões.
4. **Autofill/Google Password Manager.** O Vela não conecta o `AutofillService` do Google Play Services aos formulários do GeckoView, não exporta senhas e não implementa passkeys na UI. A tela "Senhas e autofill" descreve esse estado.
5. **IA local.** Nenhum modelo é embutido ou baixado. `AiManager` responde `disponível = false` e retorna `null`; nada é enviado para servidores.
6. **Proxy/SOCKS5/Tor.** Não há UI nem configuração de proxy em 0.1.0.
7. **Gestos.** As preferências existem, mas a superfície do navegador ainda não interpreta os deslizes.
8. **Bloqueio de imagens e user agent customizado.** Campos existem em `SettingsData`, sem aplicação no motor.
9. **Limpar ao sair.** A opção existe nos ajustes, mas a limpeza automática no fechamento não está ligada; há ações manuais em Privacidade.
10. **Downloads sem pausa/retomada.** Cancelar interrompe e marca como cancelado; não há retomada por `Range`.
11. **Reader.** A extração é heurística (content script próprio); páginas com paywall ou renderização por canvas podem produzir texto incompleto.
12. **DevTools.** Console e DOM apenas; sem network inspector ou breakpoints.
13. **Backup.** Restauração sobrescreve por chave (id); não há resolução de conflitos nem backup incremental.
14. **Vault PIN/biometria.** `LockManager` está implementado como utilitário; a tela de bloqueio do app na inicialização não foi ligada em 0.1.0.
15. **Schema v1.** Sem migrações; mudar entidades exige incrementar versão e adicionar `Migration`.
