# Atualização do APK

O aplicativo consulta o Worker ao abrir e a cada 15 minutos em primeiro
plano, fora da thread principal. A confirmação da instalação pode antecipar
a consulta para obter ofertas direcionadas. Falhas espaçam as novas tentativas
de 1 a 15 minutos, respeitando o prazo em segundos de `Retry-After`. O Worker responde com uma oferta assinada para o código de
versão instalado. Uma falha de rede ou de integridade mantém o app funcionando
na versão atual.

Configure no build oficial:

- `FCC_UPDATE_BASE_URL`: origem HTTPS do Worker, sem caminho.
- `FCC_UPDATE_PUBLIC_KEY`: chave pública ECDSA P-256 em DER SPKI codificada em
  Base64. A chave privada de assinatura fica apenas nos Secrets do Worker.
- `FCC_RELEASE_VERSION_CODE` e `FCC_RELEASE_VERSION_NAME`: versão do APK
  compilado.

O painel gera o código Android e usa o nome da OB como versionName. A
Action compara o certificado do APK com o valor configurado, assina os
metadados e envia as partes ao Worker para armazenamento privado no R2.
Durante o release, nenhum APK é enviado aos artefatos do GitHub. A publicação
pelo painel continua separada. Links externos já hospedados são aceitos pelo painel.

O módulo `fcc-integrity` confere o certificado, calcula o hash local e
assina a presença com Android Keystore. O Worker valida o atestado e aplica
a política de acesso. A chave administrativa não participa do aplicativo.
Uma troca do certificado exige coordenar a confiança no módulo, Worker e
pipeline. A presença oficial só roda em release.

O módulo `fcc-updater` valida a oferta assinada e preserva downloads
interrompidos por hash. A retomada usa Range e verifica o digest do arquivo
inteiro. O instalador só é aberto após nova conferência da oferta, do pacote,
da versão e da assinatura. A instalação depende da confirmação do
usuário e da permissão do Android para instalar apps desta origem.

O APK preparado fica em cache privado do app até ser instalado ou substituído.
Conversas, configurações, credenciais e demais dados do usuário ficam fora do
processo de atualização.

## Diagnósticos

O app oficial grava no diretório privado sem backup até 50 lotes de 20
eventos. Um único gravador agrupa as entradas durante 250 ms. A fila de
entrada aceita 256 eventos e prioriza alertas e erros em sobrecarga.
Uma interrupção abrupta pode perder eventos ainda em memória. Falta de
espaço, saturação ou rotação também podem causar descartes. O histórico
detalhado local permanece separado da fila de transmissão.

A janela começa na primeira gravação. Depois de acumular cinco minutos em
primeiro plano, o app aproveita o próximo sinal de presença autorizado.
Enquanto houver acúmulo, envia no máximo um lote por minuto. Com a tela do
aplicativo fechada, o envio pausa.
Cada evento tem um identificador estável para o Worker reconhecer reenvios.
O app remove o lote confirmado, descarta registros com cerca de sete dias e
rotaciona os lotes antigos ao atingir o limite. Apagar os logs locais também
limpa os envios pendentes. Isso não revoga uma transmissão já iniciada.

Atualize o Worker antes do APK oficial. O envio depende do suporte anunciado
pelo Worker com `logProtocol: 1` e da autorização da instalação.

Execute `gradle :fcc-integrity:testDebugUnitTest :fcc-updater:testDebugUnitTest :app:assembleDebug :app:testDebugUnitTest --tests 'com.example.fcc.Diagnostic*'` para verificar a integração local.
