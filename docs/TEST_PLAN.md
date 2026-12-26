# Plano de testes

## Build
1. Compilar via `.github/workflows/android.yml` (JDK 17, Gradle 8.13, Android 36).
2. Confirmar artefato `vela-debug-apk` com `app-debug.apk`.
3. Instalar em dispositivo Android 8+ (minSdk 26).

### Workflow de release
- push de tag `vX.Y.Z` (`git tag v0.2.0 && git push origin v0.2.0`) dispara "Release Vela APK"; confirmar Release `Vela v0.2.0`, asset `vela-debug.apk` e notas geradas com links para `docs/FEATURES.md`, `docs/LIMITATIONS.md` e `docs/TEST_PLAN.md`
- confirmar `permissions: contents: write` no workflow e que o job usa `GH_TOKEN` do `GITHUB_TOKEN`
- executar manualmente "Release Vela APK" com `tag` vazio → fallback `v0.2.0`; com `tag` explícita (ex.: `v0.2.1`) → Release com essa tag
- reexecutar o workflow para a mesma tag → upload substitui o asset (`--clobber`) sem erro de release duplicada
- confirmar artefato `vela-debug-apk` também anexado ao run

## Testes manuais por área

### Motor e navegação
- abrir `https://example.com`; verificar barra de progresso, título e favicon
- navegar por 3 páginas; voltar/avançar
- rotação da tela com página carregada
- abrir link `target=_blank`; verificar nova aba
- erro offline (modo avião): tela de erro com "Tentar novamente"

### Abas e áreas de trabalho
- criar/renomear/fixar/colapsar árvore; fechar aba com filho e verificar reparent
- criar grupo, mover aba, recolher, excluir
- reabrir aba fechada
- criar área de trabalho, fazer login em um site, alternar e confirmar sessão não vazando
- excluir área de trabalho e confirmar que dados foram limpos

### Privacidade
- mudar ETP para estrito e verificar contador de bloqueios em página de teste (ex.: `https://panopticlick.eff.org` ou `https://coveryourtracks.eff.org`)
- ligar/desligar JavaScript por regra de site e recarregar
- DoH: alternar modo e confirmar estado online
- apagar histórico e confirmar lista vazia

### Modo privado
- abrir aba privada, fazer login, fechar sessão; reabrir aba normal e confirmar ausência de cookies
- download em modo privado: confirmar arquivo e registro removidos ao sair

### Modo leitura / biblioteca
- extrair artigo de site jornalístico; conferir título, texto e contagem de palavras
- salvar na biblioteca, buscar por termo, favoritar, excluir
- TTS: iniciar, pausar/parar, ajustar velocidade

### Downloads
- baixar PDF/PNG; verificar progresso, conclusão e SHA-256
- verificar SHA-256 após conclusão
- abrir/compartilhar via FileProvider
- cancelar download em andamento

### Extensões / userscripts / cosméticos
- instalar userscript de teste com `@match https://example.com/*`
- regra cosmética `h1` em `example.com`; confirmar ocultação
- capturar elemento na página e conferir seletor gerado
- instalar `.xpi` assinado e ativar/desativar/remover

### Web apps / backup / DevTools
- criar web app para um site; abrir pelo atalho; definir PIN e tentar abrir
- exportar backup com senha de 8+ caracteres; restaurar em instalação limpa
- senha errada na restauração → mensagem de erro
- DevTools: executar `document.title` e conferir saída

### 0.2.0 — UI, QR, tradução, gestos, UA, imagens, abas em grade
- chrome: conferir barra de endereço em pílula flutuante, menu popup e barra inferior animada em tema claro/escuro e após rotação
- QR: gerar QR da URL atual e conferir com outro aparelho; ler arquivo de imagem com QR e confirmar URL/texto extraído; arquivo sem QR ou inválido → mensagem de erro sem crash
- tradução: traduzir página ou texto via MyMemory/LibreTranslate alterando idioma de origem/destino; sem rede ou erro/limite da API → mensagem de erro sem travar; confirmar ciência de que o texto vai para terceiro
- share sheet: compartilhar URL/página atual, escolher app destino, confirmar conteúdo; cancelar não altera estado
- user agent customizado: definir UA, recarregar site detector de UA e confirmar valor; limpar campo volta ao UA padrão; confirmar que a mudança exige recarga quando aplicável
- bloqueio de imagens: ativar, recarregar página com `<img>` e background CSS, verificar bloqueio (caveat: cache/background CSS); desativar e recarregar restaura imagens
- gestos: configurar ações de deslize (esquerda/direita/cima/baixo) e testar na superfície do navegador; página com scroll horizontal não dispara o gesto correspondente; ação `none` não faz nada
- limpar ao sair: ativar, fazer login em site, encerrar o app e reabrir → cookies/dados do site limpos; downloads, histórico e favoritos permanecem
- abas em grade: alternar Lista/Grade em Ajustes, abrir tela de abas, confirmar grade com contagem/seleção/fechamento corretos e persistência após reiniciar; testar com muitas abas (rolagem)

## Critérios de aceite
- nenhum crash em navegação, troca de aba ou área de trabalho
- nenhuma chamada de rede para telemetria (verificar com proxy/mitm)
- limpeza privada remove cookies e storage observavelmente
- APK debug assina e instala
