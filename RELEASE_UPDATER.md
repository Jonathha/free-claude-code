# Atualização do APK

O aplicativo consulta o Worker de distribuição durante uma sessão fria, fora da
thread principal. O Worker responde com uma oferta assinada para o código de
versão instalado. Uma falha de rede ou de integridade mantém o app funcionando
na versão atual.

Configure no build oficial:

- `FCC_UPDATE_BASE_URL`: origem HTTPS do Worker, sem caminho.
- `FCC_UPDATE_PUBLIC_KEY`: chave pública ECDSA P-256 em DER SPKI codificada em
  Base64. A chave privada de assinatura fica apenas nos Secrets do Worker.
- `FCC_RELEASE_VERSION_CODE` e `FCC_RELEASE_VERSION_NAME`: versão do APK
  compilado.

O administrador publica o APK assinado em uma GitHub Release, copia a URL do
asset e a valida no painel. O Worker confere a URL, a versão, o certificado
autorizado, o tamanho e o SHA-256 registrado pelo pipeline de release. Depois,
baixa o APK do GitHub e o guarda no armazenamento privado do site. O aplicativo
baixa o arquivo pelo site, verifica o SHA-256, o pacote, a versão e o assinante
instalado, e abre o instalador Android. A instalação depende da confirmação do
usuário e da permissão do Android para instalar apps desta origem.

O APK preparado fica em cache privado do app até ser instalado ou substituído.
Conversas, configurações, credenciais e demais dados do usuário ficam fora do
processo de atualização.
