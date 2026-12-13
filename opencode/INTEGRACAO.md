# FCC e OpenCode Mobile — revisão parcial

Base FCC `8cb4368a3ad23d1a39b55978f2100907924d278b` (main). Origem Eslamasabry/opencode-mobile-next `5b3fd1743dac63ec0aabeee1e91d3ee03946cd9c` (master). O submódulo upstream_repo permaneceu na referência original. Não houve recuperação de checkout anterior.

## Escopo e verificação

O commit 0ae988c contém 9.879 arquivos originais com modos e blobs Git preservados. Consulte LICENSE, NOTICE, LICENSES e THIRD_PARTY_NOTICES.md. O código Android usa Kotlin Multiplatform, Compose, Metro, os backends em protocol e o motor nativo em engine/phone. Não foram incorporados os fluxos de publicação ou a assinatura do APK original.

A partir da raiz do FCC, use `python3 opencode/verify_import.py /caminho/do/checkout/original` com o histórico local dos checkpoints e readelf. O script compara modos e hashes com a origem, verifica caminhos de projetos explícitos, lê XMLs e verifica ABI e NEEDED de 14 ELF. Não verifica a resolução completa do Gradle, o merge dos manifests nem compatibilidade Kotlin. O analisador Tree-sitter não conseguiu analisar a classe inteira em BuiltinLinux.kt, inclusive na versão original. A revisão de nomes de arquivos sensíveis e delimitadores de chaves privadas encontrou exemplos em testes de redação de dados, sem evidência de chave de publicação. Não equivale a auditoria de segredos.

## Atualização

O caminho de debug com fccOpenCodeReview usa o wrapper em opencode/native, o AGP da origem, o transformador do Termux e o repositório local do Sherpa. O script native/tools/vendor/fetch.sh prepara o AAR de voz. A abertura inicial verifica suporte ao kernel. A seleção confirmada associa perfil e sessão à conversa FCC existente. A pesquisa do hub inclui controles FCC. Os editores próprios continuam disponíveis. O analisador Kotlin 2.4.21 leu 7.050 arquivos sem erros de sintaxe na revisão intermediária. Essas verificações não garantem compatibilidade de tipos nem isolamento no dispositivo.

## Fluxos ligados no código de revisão

A propriedade fccOpenCodeReview seleciona um composite build e a dependência de debug. Não está ativa por padrão. A biblioteca androidApp conserva o namespace, o grafo e os recursos e perde o launcher. OpenCodeHost integra a inicialização, recebe avisos e erros categorizados pelo DiagnosticLog do FCC e usa o mesmo FccRuntime. Os corpos dos logs não são repassados ao armazenamento do FCC. A tela secundária usa o grafo original de navegação e perfil. AppDialogs mantém o modal original e seleciona o catálogo via ModelSheet quando há uma sessão viva. Uma conexão ou sessão pode precisar ser aberta antes de ver esse catálogo.

EmbeddedConversation usa BasicComposerViewModel para envio, anexos e modelos, e ComposerChrome para cancelamento. Converte instantâneos da transcrição em mensagens do ChatScreen do FCC por perfil, sessão e turno. Os pedidos de autorização e estados de falha continuam em telas originais do OpenCode. Não há reenvio automático ao agente FCC. Nenhuma instrução de sistema, definição de ferramenta ou catálogo de modelos do FCC foi alterado. O histórico dos dois sistemas continua separado. A lista ChatsScreen recebe linhas do FCC via KitRecentRow, com ações no dono original do histórico. O painel mantém 28 dp de margem. O hub de configurações recebeu uma linha para reabrir as páginas do FCC.

## Impedimentos antes de publicar

* O mesmo UID Android é usado pelo processo hospedeiro. BuiltinLinux pode usar PRoot sem Landlock, dependendo do marcador. No lançador protegido, engine/phone/src/boundary.rs configura handled_access_net em zero. FccProxyAdminApiRoutes e FccProxyAccess aceitam loopback em operações administrativas. O isolamento de arquivos não demonstra isolamento TCP. O processo isolado usado pelo leitor de PDF não fornece acesso normal a armazenamento privado e rede. A revisão exige Landlock ABI 6, o lançador nativo e autenticação do proxy com token de pelo menos 24 caracteres. O painel exige código temporário. Não considerar isso uma solução de isolamento. Falta mediar acessos locais e ao workspace e verificar todos os lançadores e serviços antes de liberar o modo local.
* Ubuntu Base 24.04.5 vem de cdimage.ubuntu.com. AgentPinsJson fixa @opencode/cli-linux-arm64 e cli-linux-x64-baseline em 2.4.3 no NPM. fetch_proot.sh prepara PRoot 5.1.107.102 e dependências. A tela PhoneSetup não foi imposta no primeiro uso. Os binários para arm64-v8a e x86_64 não atendem a armeabi-v7a.
* A origem pede Gradle 9.9.0, AGP 9.5.1, API 37.1, JDK 21 e bytecode 17. O wrapper FCC é 9.3.1, AGP 9.1.1, compileSdk 36.1 e minSdk 24. A configuração de revisão pede API mínima 26 em debug. O composite não fornece um segundo runtime Gradle. É necessário compatibilizar o wrapper e os plugins, verificar recursos e dependências transitivas, incluindo o AAR externo de voz preparado pelo tools/vendor/fetch.sh com SHA-256. Nenhuma compilação foi realizada.
* A revisão não comprova conexão a computadores, retomada de sessão, atualização, autorização das ferramentas ou compatibilidade do streaming. Falta vincular conversa, perfil, projeto e workspace de modo persistente durante a alternância entre mecanismos. A projeção de mensagens ainda não cobre todos os eventos de trabalho, avisos e anexos. Os painéis de configuração do FCC conservam seu próprio estilo. A navegação por Activity e o estado do histórico após recriação precisam de validação. Confirmar os caminhos de inicialização, notificações, migração, integridade e privacidade antes de liberar.
* Checkpoint parcial em main a pedido do responsável. Não distribuir como versão validada. O workflow de push observado seleciona apenas fcc-updater-library-validation. O workflow de runtime usa workflow_dispatch. Revalidar os gatilhos e a ponta da branch quando a integração estiver pronta.

## Arquivos anteriores do FCC alterados
- app/build.gradle.kts
- app/src/main/java/com/example/AppDialogs.kt
- app/src/main/java/com/example/AppShell.kt
- app/src/main/java/com/example/AppSidebar.kt
- app/src/main/java/com/example/AppTopBarNavigation.kt
- app/src/main/java/com/example/AppUiState.kt
- app/src/main/java/com/example/fcc/ui/screens/ChatScreen.kt
- app/src/main/java/com/example/fcc/ui/screens/ChatScreenComposer.kt
- settings.gradle.kts

## Módulos presentes na revisão

- **android** — background, camera, linux, media, migration, notifications, platform, schedules, terminal, tiles, voice, webview, widgets
- **core** — common, data, domain, markdown, model, net, net-okhttp, security, testing
- **engine** — agents, analytics, attention, cards, composer, connection, delivery, diagnostics, entry, factsbook, files, git, integrations-catalog, integrations-host, integrations-quota, integrations-usage, lifecycle, linuxsetup, media, migration, profiles, project-terminal, requests, review, runtime, schedules, settings, setupassist, setupscripts, team, transcript, updates, usage, voice
- **protocol** — codex, oc2, overseer, paseo
- **feature** — agents, agenttools, background, capabilities, chat, chat-composer, chats, codexprobe, computer, desktopupdates, devservices, diagnostics, factsbook, files, gate, git, handoff, integrations, integrations-catalog, linux, monitor, onboarding, phone, phonesetup, plans, preview, projects, prompts, review, schedules, search, servers, settings, setup, setupassistant, setupreview, team, terminal, updates, usage, voice, widgetactions
- **ui** — design, gate, kit, kit-chat, kit-content, routes, shell, words
- **tools** — flutter-migration-readers, strings
- **third_party** — backdrop
- **androidApp** — biblioteca Android

## Configurações de origem por grupo

- **Server** — Servers, ServerCapabilities, ServerConfiguration, ThisPhone
- **Agent** — ModelAndMode, Providers, Usage, Tools, Agents, AiTeam
- **Conversations** — ShowReasoning, ShowTimestamps, EdgeDock, PhraseChips, DefaultShell, Voice, Permissions
- **ThisApp** — Notifications, Background, Appearance, Language, Privacy, Updates, Storage
- **Help** — Guide, Tips, Capabilities, ReportProblem, About
