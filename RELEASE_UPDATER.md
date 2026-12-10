# FCC Releases no Android

O atualizador fica desativado quando o build não recebe os dois valores abaixo.
Eles são **públicos**; a chave privada de publicação não pertence ao aplicativo.

- `FCC_UPDATE_BASE_URL`: origem HTTPS do Worker (sem caminho).
- `FCC_UPDATE_PUBLIC_KEY`: chave pública P-256 em DER SPKI codificada em Base64.
- `FCC_RELEASE_VERSION_CODE`/`FCC_RELEASE_VERSION_NAME`: versão do APK desta
  compilação. Na falta dessas variáveis, o Gradle mantém os padrões anteriores.

Uma sessão fria promove a revisão pendente e verifica uma nova atualização fora
da thread principal, sem esperar para abrir o chat. A primeira promoção ocorre
na próxima abertura com um novo processo, não ao voltar do segundo plano ou
girar a tela. O app mantém a última revisão válida offline. Se o Worker retirar a
revisão, uma resposta assinada sem conteúdo prepara sua remoção no próximo
início; uma revisão menor não substitui uma maior.

O único arquivo remoto renderizado é `updates/home.json`, com `schema: 1`,
`title`, `message` e `tone` opcional (`neutral`, `info` ou `success`).
É texto e estilo de um cartão da tela inicial, não código, WebView, executável
ou substituição de arquivo no APK.

O APK é baixado após ação do usuário, validado por tamanho, SHA-256, pacote,
versão e assinante, e encaminhado ao instalador do Android. O cliente só aceita
links de arquivos .apk em Releases do repositório `Jonathha/fcc-releases`, com
redirecionamentos restritos a domínios de assets do GitHub. A chave usada no APK
instalado deve corresponder à chave do novo arquivo. Um APK de depuração com
outro certificado não migra em cima de um APK de release.

Os testes JVM checam assinatura em formato WebCrypto, validade temporal,
versão destino, corrupção, lista permitida de arquivos/URLs e política de
revisão. Mesmo com esses testes, antes da distribuição teste em Android real:
abertura offline, aviso e cartão em fonte grande/paisagem, segunda abertura
fria, downloads interrompidos e instalação com permissão, cancelamento e
assinante diferente.
