# Plano de testes

## Build
1. Compilar via `.github/workflows/android.yml` (JDK 17, Gradle 8.13, Android 36).
2. Confirmar artefato `vela-debug-apk` com `app-debug.apk`.
3. Instalar em dispositivo Android 8+ (minSdk 26).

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

## Critérios de aceite
- nenhum crash em navegação, troca de aba ou área de trabalho
- nenhuma chamada de rede para telemetria (verificar com proxy/mitm)
- limpeza privada remove cookies e storage observavelmente
- APK debug assina e instala
