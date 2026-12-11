# FCC Releases no Android

O atualizador fica desativado quando o build não recebe os dois valores abaixo.
Eles são **públicos**; a chave privada de publicação não pertence ao aplicativo.

- `FCC_UPDATE_BASE_URL`: origem HTTPS do Worker (sem caminho).
- `FCC_UPDATE_PUBLIC_KEY`: chave pública P-256 em DER SPKI codificada em Base64.
- `FCC_RELEASE_VERSION_CODE`/`FCC_RELEASE_VERSION_NAME`: versão do APK desta
  compilação. Na falta dessas variáveis, o Gradle mantém os padrões anteriores.

Uma sessão fria mostra a revisão ativa e consulta o Worker fora da thread
principal, sem esperar para abrir o chat. Uma revisão pendente só é promovida
depois de ser confirmada por um manifesto assinado atual; nunca é promovida
offline, ao voltar do segundo plano ou girar a tela. Falha de rede ou de
integridade mantém a última revisão ativa. No protocolo 1, uma resposta assinada sem conteúdo
remove a revisão ativa e descarta a pendente nessa consulta. No protocolo 2,
retiradas são expressas no lote assinado, preservando o número de revisão;
uma resposta legada ou sem lote não apaga uma revisão v2 já aplicada.
Uma revisão menor não substitui uma maior já aplicada.

O JobScheduler do Android agenda uma consulta periódica (janela de seis
horas, sujeita às restrições do sistema), inclusive após reiniciar o aparelho.
A consulta de recursos aceita conexões tarifadas; a preparação de APKs usa
um trabalho separado que requer rede não tarifada. Ambos respeitam bateria
e armazenamento suficientes nas versões que suportam essas restrições. A consulta periódica apenas prepara os recursos;
a primeira abertura de uma nova sessão continua confirmando e ativando o lote.
Não há serviço permanente nem abertura automática da interface. O trabalho
pode ser interrompido pelo Android, por exemplo após forçar a parada do app.

O módulo Android `:fcc-updater` reúne protocolo, verificação, transporte,
armazenamento atômico e gerenciamento de atualizações; a interface Compose
permanece no app. O protocolo 2 aceita lotes de recursos. O arquivo
`updates/home.json` contém `schema: 1`,
`title`, `message` e `tone` opcional (`neutral`, `info` ou `success`).
É texto e estilo de um cartão da tela inicial, não código, WebView, executável
ou substituição de arquivo no APK. `updates/interface.json` configura a
saudação e o espaçamento dos componentes nativos da tela inicial (12–24 dp).
O servidor entrega apenas metadados assinados, incluindo o commit GitHub
imutável de cada arquivo. O app baixa os recursos diretamente do repositório
`Jonathha/free-claude-code`, verifica tamanho e SHA-256 e só então prepara o lote.
Publicar apenas um mantém os outros; retirar a publicação ativa remove o recurso
e mantém uma marca assinada de retirada para impedir que uma revisão antiga reapareça. Toda revisão é
verificada e armazenada como um lote antes de ativar, com reaproveitamento
dos bytes já verificados. Clientes antigos mantêm o contrato 1. O módulo não
interpreta código arbitrário nem altera permissões ou bibliotecas instaladas.

A compilação de release gera também `free-claude-code.apk.blocks`. Publique esse
arquivo ao lado do APK na mesma release do GitHub, preservando o nome. O cliente
consulta o mapa opcional, reaproveita blocos idênticos do APK instalado e baixa
somente os intervalos necessários do novo APK quando há reaproveitamento suficiente.
O mapa não autoriza código: o SHA-256 integral do manifesto assinado e as verificações
de pacote, versão e certificado continuam obrigatórios. Se faltar o mapa, a origem
não aceitar intervalos ou a reconstrução não corresponder ao hash, o cliente usa o
download normal. Isso cobre código Kotlin, Java, bibliotecas nativas e recursos
sem modificar arquivos-fonte individualmente; o instalador Android aplica o pacote.

O APK pode ser baixado após ação do usuário ou preparado em segundo plano
quando a conexão não é tarifada e o manifesto informa o certificado autorizado.
É validado por tamanho, SHA-256, pacote, versão e assinante; o download pronto
pode ser recuperado após reiniciar o app. A instalação continua dependendo de
ação do usuário e da confirmação do instalador do Android. O cliente só aceita
links de arquivos .apk em Releases do repositório `Jonathha/fcc-releases`, com
redirecionamentos restritos a domínios de assets do GitHub. A chave usada no APK
instalado deve corresponder à chave do novo arquivo. Manifestos novos também
informam o certificado autorizado, permitindo detectar incompatibilidade antes
do download; manifestos antigos continuam aceitos. O app confirma a oferta
antes do download e novamente antes de abrir o instalador, revalidando tamanho,
hash e identidade do arquivo local em segundo plano. Um APK de depuração com
outro certificado não migra em cima de um APK de release.

Os testes JVM checam assinatura em formato WebCrypto, validade temporal,
versão destino, corrupção, lista permitida de arquivos/URLs e política de
revisão. Mesmo com esses testes, antes da distribuição teste em Android real:
abertura offline, aviso e cartão em fonte grande/paisagem, segunda abertura
fria, downloads interrompidos e instalação com permissão, cancelamento e
assinante diferente.
