# FCC e OpenCode Mobile — integração permanente

Base FCC `8cb4368a3ad23d1a39b55978f2100907924d278b` (main). Origem Eslamasabry/opencode-mobile-next `5b3fd1743dac63ec0aabeee1e91d3ee03946cd9c` (master). O submódulo upstream_repo permaneceu na referência original. Não houve recuperação de checkout anterior.

## Escopo e verificação

O commit 0ae988c contém 9.879 arquivos originais com modos e blobs Git preservados. Consulte LICENSE, NOTICE, LICENSES e THIRD_PARTY_NOTICES.md. O código Android usa Kotlin Multiplatform, Compose, Metro, os backends em protocol e o motor nativo em engine/phone. Não foram incorporados os fluxos de publicação ou a assinatura do APK original.

A partir da raiz do FCC, use `python3 opencode/verify_import.py /caminho/do/checkout/original` com o histórico local dos checkpoints e readelf. O script compara modos e hashes com a origem, verifica caminhos de projetos explícitos, lê XMLs e verifica ABI e NEEDED de 14 ELF. Não verifica a resolução completa do Gradle, o merge dos manifests nem compatibilidade Kotlin. O analisador Tree-sitter não conseguiu analisar a classe inteira em BuiltinLinux.kt, inclusive na versão original. A revisão de nomes de arquivos sensíveis e delimitadores de chaves privadas encontrou exemplos em testes de redação de dados, sem evidência de chave de publicação. Não equivale a auditoria de segredos.

## Build permanente

O composite build `opencode/native` é incluído sempre em `settings.gradle.kts`; não existe mais a propriedade `fccOpenCodeReview`, o source set `app/src/opencode` ou dependência restrita a debug. O módulo `androidApp` é compilado como biblioteca com o namespace original, o grafo Metro, os recursos e os serviços originais, e entra em todas as variantes do FCC. `FCC_EMBEDDED_OC` é `true` em todas as variantes.

O toolchain acompanha a origem: wrapper Gradle 9.9.0 com SHA-256 fixado, AGP 9.5.1, `compileSdk 37.1`, `minSdk 26`, Java 17 e JDK 21 para a lógica de build. O FCC mantém `targetSdk 28`. `fcc-updater` e `fcc-integrity` usam a mesma API de compilação e o mesmo bytecode. O workflow prepara `platforms;android-37.1`, `build-tools;37.0.0`, o NDK e executa `opencode/native/tools/vendor/fetch.sh` antes do Gradle. O AAR de voz continua fora do Git e é validado por SHA-256.

O Sherpa precisa de `libsherpa-onnx-jni.so` e `libonnxruntime.so`; `libsherpa-onnx-c-api.so` e `libsherpa-onnx-cxx-api.so` ficam excluídos do APK. O transformador do Termux remove apenas as classes originais de `TerminalSession`, como antes.

## Fluxos ligados

`OpenCodeHost` substitui `FccApplication` como `Application`: chama `OcApplication`, instala o `DiagnosticLog` do FCC, aplica o marcador de execução local e expõe o destino da Activity original do OpenCode. Os componentes do OpenCode entram pelo merge do manifesto da biblioteca; o manifesto do FCC mantém o launcher, o proxy, o Shizuku e o FileProvider, e absorve as permissões de armazenamento, rede local, voz e notificações promovidas.

A tela principal do FCC continua sendo o launcher e a conversa principal. O grafo original do OpenCode abre por Activity explícita para configurações, histórico, modelos e setup. `firstLaunch()` abre a configuração do Linux quando ainda não há uma instalação; a seleção confirmada associa perfil e sessão à conversa FCC pelo extra `fcc.owner`. O histórico do FCC e o histórico do OpenCode permanecem separados. Os logs do OpenCode entram no `DiagnosticLog` apenas por categoria, sem corpos de mensagens.

`EmbeddedConversation` usa `BasicComposerViewModel` para envio, anexos e modelos, e `ComposerChrome` para cancelamento. A projeção da transcrição agora cobre `BlockRow`, `ThoughtRow`, `PromptRow.files`, `WorkLineRow`, `NoticeRow` e o motivo em `FooterRow`; as linhas usam a chave estável da própria linha, não apenas turno e papel. Imagens de prompt em `data:` são gravadas no cache do app para o balão do FCC; outros anexos aparecem pelo nome. Falhas e interrupções continuam visíveis, e o agente FCC não é acionado automaticamente.

## Rede e atualizações

O OpenCode pode abrir um host LAN ou Tailscale escolhido pelo usuário, então a política de rede do app permite tráfego claro. O tráfego de provedores do FCC fora de loopback é recusado no interceptor de `ProviderHttpClients`; `localhost`, `127.0.0.0/8` e `::1` continuam aceitos. O painel administrativo continua restrito a loopback e, com a integração embutida, exige o código temporário emitido pelo FCC e o cabeçalho `Host` de `127.0.0.1`.

O feed de atualização e a assinatura de release do OpenCode não pertencem ao APK do FCC. No build embutido, `AppUpdates` nasce sem suporte, sem feed e sem o signer público do OpenCode; a página de Updates continua no grafo, mas não baixa nem instala releases do projeto original. O atualizador do FCC continua sendo o único caminho de atualização do APK.

## Impedimentos antes de publicar

* Nenhuma compilação, execução de Gradle, emulador ou aparelho foi usada nesta revisão. A compatibilidade entre AGP 9.5.1, Compose do FCC, Compose Multiplatform da origem, recursos e manifests ainda precisa ser comprovada por build. O merge dos manifests e a resolução de dependências não foram observados.
* O mesmo UID Android é usado pelo processo hospedeiro. BuiltinLinux pode usar PRoot sem Landlock, dependendo do marcador. No lançador protegido, engine/phone/src/boundary.rs configura handled_access_net em zero. FccProxyAdminApiRoutes e FccProxyAccess aceitam loopback em operações administrativas. O isolamento de arquivos não demonstra isolamento TCP. O processo isolado usado pelo leitor de PDF não fornece acesso normal a armazenamento privado e rede. A revisão exige Landlock ABI 6, o lançador nativo e autenticação do proxy com token de pelo menos 24 caracteres. O painel exige código temporário. Não considerar isso uma solução de isolamento. Falta mediar acessos locais e ao workspace e verificar todos os lançadores e serviços antes de liberar o modo local.
* Ubuntu Base 24.04.5 vem de cdimage.ubuntu.com. AgentPinsJson fixa @opencode/cli-linux-arm64 e cli-linux-x64-baseline em 2.4.3 no NPM. fetch_proot.sh prepara PRoot 5.1.107.102 e dependências. A tela PhoneSetup não foi imposta no primeiro uso. Os binários para arm64-v8a e x86_64 não atendem a armeabi-v7a.
* A revisão não comprova conexão a computadores, retomada de sessão, atualização, autorização das ferramentas ou compatibilidade do streaming. Falta validar a alternância entre conversa, perfil, projeto e workspace. A navegação por Activity, o estado do histórico após recriação, as notificações, a migração, a integridade e a privacidade precisam de teste no aparelho. Confirmar também que o Firebase sem `google-services.json` permanece inativo e que os serviços de segundo plano do OpenCode respeitam o ciclo de vida do FCC.
* O workflow de push observado seleciona apenas fcc-updater-library-validation. O workflow de runtime usa workflow_dispatch. Revalidar os gatilhos e a ponta da branch quando a integração estiver pronta. Não distribuir como versão validada antes dessas verificações.

## Arquivos do FCC alterados nesta etapa

- `.github/workflows/git-runtime.yml`
- `.github/workflows/library-validation.yml`
- `app/build.gradle.kts`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/example/OpenCodeHost.kt` (movido de `app/src/opencode`)
- `app/src/main/java/com/example/FccApplication.kt` (removido)
- `app/src/main/java/com/example/fcc/proxy/ProviderHttpClients.kt`
- `app/src/main/res/xml/network_security_config.xml`
- `fcc-integrity/build.gradle.kts`
- `fcc-updater/build.gradle.kts`
- `gradle/libs.versions.toml`
- `gradle/wrapper/gradle-wrapper.properties`
- `settings.gradle.kts`
- `opencode/native/androidApp/build.gradle.kts`
- `opencode/native/androidApp/src/main/kotlin/io/github/eslamasabry/opencode_mobile/graph/PlatformWiring.kt`
- `opencode/native/feature/chat/src/commonMain/kotlin/io/github/eslamasabry/oc/feature/chat/composer/EmbeddedConversation.kt`
- `opencode/verify_import.py`

## Módulos presentes

- **android** — background, camera, linux, media, migration, notifications, platform, schedules, terminal, tiles, voice, webview, widgets
- **core** — common, data, domain, markdown, model, net, net-okhttp, security, testing
- **engine** — agents, analytics, attention, cards, composer, connection, delivery, diagnostics, entry, factsbook, files, git, integrations-catalog, integrations-host, integrations-quota, integrations-usage, lifecycle, linuxsetup, media, migration, profiles, project-terminal, requests, review, runtime, schedules, settings, setupassist, setupscripts, team, transcript, updates, usage, voice
- **protocol** — codex, oc2, overseer, paseo
- **feature** — agents, agenttools, background, capabilities, chat, chat-composer, chats, codexprobe, computer, desktopupdates, devservices, diagnostics, factsbook, files, gate, git, handoff, integrations, integrations-catalog, linux, monitor, onboarding, phone, phonesetup, plans, preview, projects, prompts, review, schedules, search, servers, settings, setup, setupassistant, setupreview, team, terminal, updates, usage, voice, widgetactions
- **ui** — design, gate, kit, kit-chat, kit-content, routes, shell, words
- **tools** — flutter-migration-readers, strings
- **third_party** — backdrop
- **androidApp** — biblioteca Android embutida

## Configurações de origem por grupo

- **Server** — Servers, ServerCapabilities, ServerConfiguration, ThisPhone
- **Agent** — ModelAndMode, Providers, Usage, Tools, Agents, AiTeam
- **Conversations** — ShowReasoning, ShowTimestamps, EdgeDock, PhraseChips, DefaultShell, Voice, Permissions
- **ThisApp** — Notifications, Background, Appearance, Language, Privacy, Updates, Storage
- **Help** — Guide, Tips, Capabilities, ReportProblem, About
