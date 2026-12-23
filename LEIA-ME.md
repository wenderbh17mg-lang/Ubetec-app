# UBETEC — app Android (versão 1.12, empresas e técnicos)

App único **UBETEC** (`br.com.ubetec.app`): abre a plataforma em **https://ubetec.com.br** — empresas e técnicos
entram com o login de sempre. Para o técnico, continua com o GPS em segundo plano durante o expediente/deslocamento,
microfone e câmera (como o antigo "UBETEC Técnico").

## Novidades da versão 1.12 (publicada em 23/12/2026)

- **Navegação 3D nativa da Mapbox** no "Mapa UBETEC" (`NavegacaoActivity.kt`, Navigation SDK v3): voz em português,
  faixas, limite de velocidade, trânsito na rota, rota mais rápida quando aparece, novo caminho quando sai dela, e a voz
  continua com a tela bloqueada. Se faltar token, rota ou GPS, a plataforma abre a navegação de antes.
- **Imersão**: tela cheia; câmera baixa atrás do veículo, com horizonte e prédios em 3D, que afasta com a velocidade e
  sobe perto das curvas (`CameraImersiva.kt`); luz do mapa pelo sol de verdade no lugar (`LuzDoSol.kt`); começo com a rota
  inteira e mergulho até a rua; o trecho percorrido some; os botões somem sozinhos ("⋮" ou um toque no mapa traz de volta).
  Quem mexeu no mapa volta sozinho para a navegação quando começa a andar (ou em 6 s, se já estava andando).
  Parado, o ícone e a câmera apontam para onde a rota vai; andando, vale o GPS (`Rumo.kt`).
  Com o celular deitado, a manobra e o painel ficam numa coluna à esquerda e o mapa aparece inteiro.
- **Ícone em 3D**: símbolo da UBETEC (padrão), seta, carro, furgão e moto, em 5 cores (`assets/navegacao/*.glb`). São
  desenhos próprios, gerados por `python3 ferramentas/modelos3d.py`. Se o modelo não abrir, aparece o ícone plano.
  No destino fica um pino 3D em pé (`destino.glb`), que dá para ver de longe.
- **Alertas na via**: placas em pé na beira da rua e, na hora certa, cartão acima do velocímetro e voz ("Radar a 300
  metros. Limite de 60."). Semáforos e pedágios já vêm na rota da Mapbox; radares fixos (OpenStreetMap e ANTT), obras e
  avisos dos técnicos vêm da plataforma v199.93+ (`ServidorDaVia.kt` → `POST /api/app/alertas-rota`, com o endereço e o
  login que a página manda em `navegar`). Acima do limite perto do radar: cartão vermelho e apito. **Avisar na via** (⋮):
  o técnico conta o que viu (obra, acidente, buraco…) e os outros recebem; depois de passar, pergunta "Ainda está lá?".
  O título, a frase, a placa e a distância do aviso vêm da plataforma: dá para mudar sem versão nova. Contas em
  `AlertasNaRota.kt` (sem nada do Android), desenhos em `PlacasDaVia.kt`, cartão em `CartaoDaVia.kt`.
  Blitz e radar móvel ficam de fora de propósito (questão legal).
- **Personalizar** (guardado por usuário no celular): ícone, cor, câmera, luz, radares e obras, semáforos, comércios,
  prédios em 3D e voz.
- **Voz natural** (`VozNavegacao.kt`): a melhor voz em português do Android; sem internet, a que está no aparelho.
- Para compilar: secret `MAPBOX_DOWNLOADS_TOKEN` (escopo DOWNLOADS:READ) no GitHub. O token público (pk.) vem da
  plataforma (`/api/app/mapa`) e não pode ter restrição de URL.
- versionCode 13. Só arm64-v8a e armeabi-v7a. As bibliotecas da Mapbox vão compactadas no APK (`useLegacyPackaging` no
  `build.gradle`): o download tem cerca de 41 MB (sem isso, 85 MB).

## Novidades da versão 1.11

- **Abertura com a marca**: ao abrir o app aparece o fundo azul-marinho da tela de entrada (#0A1A42) com o logo da
  UBETEC no meio (o mesmo do ícone: quadrado em degradê #3B82F6 → #1D4ED8, U branco e bolinha #93C5FD). A abertura
  fica na tela até a página carregar (no máximo 8 s) e esmaece, emendando na animação da plataforma (v199.73), sem a
  tela vazia de antes. Tema `AppTheme.NoActionBarLaunch` (`windowSplashScreenBackground` + `abertura_icone`) e
  `SplashScreen.setKeepOnScreenCondition` na `MainActivity`.
- **"Abrindo a plataforma…" e "Sem conexão"** com o logo e as cores da UBETEC (`www/`).
- Cor do ícone dos avisos em azul UBETEC (#1D4ED8).
- versionCode 12.

## Novidades da versão 1.10

- **Voz do próprio celular**: o navegador de dentro do app (WebView) não tem reconhecimento nem síntese de voz, então
  o microfone da plataforma não funcionava no app. Agora o app usa o reconhecimento do Android (o mesmo do microfone
  do teclado do Google) e a voz do Android — sem chave e sem custo. Com a plataforma v199.53: **falar com o
  assistente**, **ditar o relatório** ("Falar o relatório"), **comandos do passo a passo** ("próximo", "voltar",
  "repetir", "sair"), e ouvir as respostas, os passos, a navegação e os avisos em voz alta.
  Plugin `UbetecApp`: `vozInfo()` → `{reconhecer, falar, microfone}`; `ouvir({sessao, idioma, parciais, alternativas,
  silencioMs})` → `{sessao, texto, alternativas, erro?}` com os eventos `vozParcial` e `vozEstado`; `pararOuvir()`,
  `cancelarOuvir()`; `falar({texto, idioma, velocidade, tom, volume})` → `{ok, erro?}`; `calar()`;
  `abrirAjustesApp()`. `info()` traz `voz: true`. Código em `VozAndroid.java`; o microfone (RECORD_AUDIO) é pedido
  na primeira vez que a pessoa toca no microfone.
- Manifesto: `<queries>` de `android.speech.RecognitionService` e `android.intent.action.TTS_SERVICE` (no Android 11+
  sem isso o app não enxerga o reconhecimento nem a voz do celular).
- versionCode 11.

## Novidades da versão 1.9

- **Botão flutuante (igual Uber/99)**: quando o técnico sai do app (Waze, Google Maps, WhatsApp…), uma bolinha do
  UBETEC fica por cima das outras telas — um toque volta direto para o UBETEC. Arraste para mudar de altura (gruda na
  borda) ou até o **×** embaixo para esconder até a próxima saída. Ponto verde = expediente/atividade em andamento.
  Liga em **Meu perfil › Botão flutuante** na plataforma; o Android pede a permissão **"Sobrepor a outros apps"**.
  Modo padrão: só durante expediente, deslocamento ou atendimento (ou "sempre que sair do app").
  Plugin `UbetecApp`: `bolha()`, `bolhaConfig({ligada, modo})`, `bolhaSessao({ativa, atividade})`, `bolhaPermissao()`,
  evento `voltou` ({bolhaPermissao}); `info()` traz `bolha` e `bolhaPermissao`.
- **Câmera do celular**: o manifesto declara `<queries>` de `IMAGE_CAPTURE` e `VIDEO_CAPTURE` — no Android 11+ os
  botões de foto/vídeo abriam a galeria porque o app não "enxergava" a câmera.
- versionCode 10.

## Novidades da versão 1.4

- **O app se atualiza**: a plataforma compara a versão instalada com a última publicada em Releases e mostra
  "Nova versão do app" com **Atualizar** — baixa dentro do app (com progresso) e abre o instalador do Android.
  Na primeira vez, o Android pede para permitir "Instalar apps desconhecidos" para o UBETEC.
- **Versão na etiqueta**: o `gerar-apk.yml` publica `UBETEC.apk` com a etiqueta `v<versão>-c<versionCode>-b<build>`
  (ex.: `v1.4-c5-b9`). Para lançar uma versão nova, aumente `versionCode` e `versionName` em `android/app/build.gradle`.

## Novidades da versão 1.3

- **Tela ajustada ao celular**: o app vai de ponta a ponta (padrão do Android 15) e informa à plataforma a altura
  da barra de status e da barra de gestos. O topo não fica mais por baixo do relógio/bateria, e a barra inferior
  fica acima dos gestos. Com o teclado aberto, a tela encolhe para o campo continuar visível.
- **Ícones das barras acompanham o tema** (claro/escuro) — plugin `UbetecApp` (`android/app/src/main/java/.../UbetecAppPlugin.java`).
- **Avisos com o app fechado** (Firebase Cloud Messaging) com três canais no Android: *Avisos*, *Alertas urgentes* e
  *Mensagens* — cada um com som e vibração que a pessoa ajusta no celular.
  Para ligar: coloque o `google-services.json` do Firebase em `android/app/` (é configuração pública do app,
  não é senha) e a conta de serviço do Firebase na variável **FCM_SERVICE_ACCOUNT** do painel da hospedagem.
  Sem o arquivo, o app funciona normalmente e mostra "Avisos com o app fechado — em preparação".


## Gerar o APK pelo GitHub (recomendado)

Envie TODO o conteúdo desta pasta para um repositório no GitHub (Add file › Upload files). O arquivo `.github/workflows/gerar-apk.yml` compila sozinho a cada envio; em ~8 min o `UBETEC-<versão>.apk` aparece em **Releases**.
A chave de teste `android/app/ubetec-debug.keystore` é fixa: cada APK novo instala por cima do anterior.

## Gerar o APK no Android Studio (alternativa)

Rode antes `npm install` e `npx cap sync android` (precisa do Node 22).

1. Abra o **Android Studio** › **Open** › escolha a pasta **`android`** desta pasta.
2. Espere o "Gradle sync" terminar (na primeira vez baixa coisas do Google — alguns minutos).
3. Menu **Build › Build App Bundle(s) / APK(s) › Build APK(s)** → **locate** → `app-debug.apk`.
4. Mande o `app-debug.apk` para o celular (WhatsApp, e-mail, cabo) e instale (permitir "instalar apps desta fonte").

Obs.: é um app novo (outro identificador). Quem tinha o "UBETEC Técnico" pode desinstalar o antigo depois de instalar este.
Se o endereço mudar, troque `server.url` em `capacitor.config.json` **e** em `android/app/src/main/assets/capacitor.config.json` e gere de novo.

---
# UBETEC Técnico — app Android (GPS em segundo plano)

O app abre a própria plataforma UBETEC (o mesmo endereço do site) e acrescenta o que o navegador não
consegue: **continuar enviando a posição com o Waze/Google Maps na frente ou a tela apagada**.

- O GPS em segundo plano só liga quando a plataforma manda: **expediente aberto** (equipe interna) ou
  **deslocamento/atendimento de uma O.S.** Fora disso, nada é enviado.
- Enquanto está ligado, o Android mostra a notificação fixa **"UBETEC — localização ao vivo"** (obrigatória).
- Ao chegar a até 120 m do local com o UBETEC atrás do Waze/Google, chega a notificação **"Você chegou ao local"**.
  Tocando nela (ou só voltando ao UBETEC), a tela de **check-in** já está aberta — com a opção **Reportar um problema**.
- Atualizações da plataforma (novas versões do zip) chegam sozinhas no app: ele carrega o site. Só é preciso
  gerar um app novo se mudar algo desta pasta.

## Novidade da versão 1.1 (v116 da plataforma)

- O app passa a pedir **microfone** e **câmera**: sem isso, o botão de áudio da conversa da O.S. dizia
  "microfone bloqueado" e não dava para tirar foto na hora de anexar. Na primeira vez que o técnico gravar
  um áudio (ou tirar uma foto pela conversa), o Android pergunta — é só tocar em **Permitir**.
- Para valer, **gere o app de novo** (passos abaixo) e instale por cima do anterior (versionCode 2).

## 1. Antes de tudo: o endereço da plataforma

Esta pasta é separada do zip do servidor (não envie para a StayCloud). Abra `capacitor.config.json` e confira o endereço em `"server" → "url"`. Ele precisa ser o endereço público
da UBETEC **com https**, por exemplo:

```json
"url": "https://app.ubetec.com.br"
```

(Hoje está `https://ubetec-backend-v12.stayai.space`. Se o endereço mudar, troque aqui e gere o app de novo.)

## 2. Gerar o app no seu computador (Windows) — uma vez

1. Instale o **Android Studio** (gratuito): https://developer.android.com/studio — aceite as opções padrão.
2. Instale o **Node.js 22** (se ainda não tiver): https://nodejs.org
3. Abra o **Prompt de Comando** na pasta `app-tecnico` e rode:
   ```
   npm install
   npx cap sync android
   npx cap open android
   ```
4. O Android Studio abre o projeto. Espere terminar o "Gradle sync" (barra de baixo; na primeira vez demora).
5. Menu **Build › Build App Bundle(s) / APK(s) › Build APK(s)**. No fim, clique em **locate**: o arquivo é
   `app-debug.apk`.

> Sem Android Studio: dá para gerar no GitHub. Veja `github-actions/gerar-apk.yml` (instruções no topo do arquivo).

## 3. Instalar nos celulares dos técnicos

**Teste / poucos técnicos (mais rápido):** mande o `app-debug.apk` pelo WhatsApp ou e-mail. No celular, abra o
arquivo e permita "instalar apps desta fonte".

**Google Play (recomendado para muitos técnicos):** conta de desenvolvedor Google (US$ 25, uma vez). Gere
**Build › Generate Signed App Bundle** (crie e GUARDE a chave/keystore — sem ela não dá para atualizar o app) e
envie o `.aab` no Play Console. A Google pede a declaração de uso de localização: explique que é para a empresa
acompanhar o técnico **durante o atendimento**, com notificação visível, e que só liga em atendimento/expediente.

## 4. Primeiro uso no celular do técnico

1. Abrir o **UBETEC Técnico** e entrar com o login de sempre.
2. Permitir **Notificações** e **Localização** ("Durante o uso do app" já basta — o serviço fica ativo com a notificação).
3. Em alguns celulares (Xiaomi, Samsung, Motorola…) vale tirar o UBETEC da **economia de bateria**:
   Configurações › Apps › UBETEC Técnico › Bateria › **Sem restrições**. Sem isso, alguns aparelhos param o GPS.

## iPhone

O mesmo projeto funciona no iPhone (`npx cap add ios`), mas exige um **Mac com Xcode** e a conta
**Apple Developer (US$ 99/ano)**. Fica para depois do Android.
