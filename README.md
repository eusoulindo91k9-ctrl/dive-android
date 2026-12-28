# Dive for Android — 6.0

**Projeto independente e experimental, sem afiliação oficial à OpenAI.**

Aplicação Android independente inspirada na proposta de uso por voz/texto,
controle imediato e feedback flutuante do OpenAI Skydive e Mobile Dive.
O novo design é original: fundo quente, tipografia escura, orb azul orgânico animado,
navegação simplificada, microanimações, feedback tátil e controles nativos.

## Instalação
- Android 11 (API 30) ou superior. APK assinado para instalação manual.
- A versão 6 mantém o pacote e o certificado de desenvolvimento da v1.
- Abra Ajustes no app e ative o serviço Dive no Android. Em alguns aparelhos
  com Android 13+, autorize configurações restritas nas informações do app
  somente se confiar no APK.
- Atalho disponível nas Configurações rápidas.
- Em Início, escreva ou fale uma tarefa. Pare pelo painel flutuante.

## Novidades da V6
- Conversa contínua para OpenRouter e demais provedores por API. Um perfil
  fica fixo durante a sessão; mensagens anteriores (até 12 turnos, 8000
  caracteres) são mantidas apenas na memória e removidas ao encerrar.
- Escolha "Com voz" ou "Só texto" uma vez ao iniciar. O modo por voz usa o
  reconhecimento de fala Android em um serviço foreground de microfone.
  A cada frase, transcreve, solicita uma resposta ao modelo e fala a resposta
  por Android TTS; retoma a escuta depois de terminar de falar. Não é um canal
  WebRTC de áudio nativo do OpenRouter. Reconhecimento e latência dependem do
  dispositivo e do provedor. Quando possível, usa reconhecimento local; o
  reconhecedor padrão pode utilizar a rede. O botão de mic pausa/retoma a
  escuta e a notificação permite pausar ou encerrar. Pausa após cinco minutos
  sem voz, tela bloqueada/sensível ou falhas repetidas do reconhecedor.
- A tela é observada somente quando disponível e durante um turno; perguntas
  gerais podem ser respondidas sem captura quando a tela não está acessível.
  Não contorna telas protegidas e conserva as confirmações para ações sensíveis.
- Requisições para inferência, teste e catálogo têm até cinco novas tentativas
  (seis solicitações no total), com espera exponencial cancelável. Para 429,
  respeita Retry-After e o reset de limite quando informados. Não repete
  gestos do Android; não repete requisições com credenciais inválidas, saldo
  insuficiente sem prazo de retry, TLS inválido, redirecionamento, indicação
  X-Should-Retry:false ou espera do servidor superior a cinco minutos.
  Uma nova tentativa pode consumir créditos; nenhuma troca automática de modelo.
- O contexto e a sessão permanecem ativos se uma solicitação falhar, para que
  o usuário possa enviar outra mensagem sem iniciar uma conversa nova.

## Novidades da V5
- Painel de sessão compacto, nativo, arrastável pelo nome do aplicativo,
  expansível, com tempo da sessão, microfone e encerramento independente.
- Skydive começa sem transmissão de voz. O botão de microfone e a ação da
  notificação ligam/desligam a faixa WebRTC e o dispositivo de áudio local.
  A parada usa mute imediato, desativa a gravação no PeerConnection e solicita
  a parada do AudioRecord pelo módulo WebRTC. Em caso de falha de parada, a
  sessão é encerrada. A interface aguarda a confirmação de início/parada.
  A tela continua compartilhada durante a pausa do microfone.
- Provedores por API utilizam ditado Android sob demanda, com botões Gravar
  voz e Parar gravação, transcrição editável e confirmação antes de enviar.
  O reconhecedor do Android pode finalizar automaticamente após silêncio.
- Espera inicial de tarefas 650 → 180 ms, espera adaptativa após ações,
  lista de apps em cache, captura de tela com intervalo controlado,
  monitoramento do Skydive fora da thread principal. Os tempos do modelo
  remoto, da rede e da resposta do Android ainda variam.

## Provedores

| Preset | Catálogo | Inferência |
| --- | --- | --- |
| OpenAI | /v1/models | Responses API |
| OpenRouter | /api/v1/models | Chat Completions |
| Anthropic | /v1/models | Messages |
| Gemini | /v1beta/models | generateContent |
| DeepSeek | /models | Chat Completions |
| Custom API | Base URL + /models | Base URL + /chat/completions |

Adicione múltiplos perfis (inclusive mais de um perfil por provedor).
Insira sua própria API key; toque em Buscar modelos para consultar o endpoint
real. A lista filtra modelos claramente não textuais, mas não garante que todos
os modelos retornados sejam compatíveis com inferência no protocolo selecionado.
Você pode informar manualmente o ID, pesquisar e selecionar um modelo no catálogo.
Escolha intensidade quando a informação estiver disponível. OpenRouter/DeepSeek
usam metadados quando publicados; OpenAI, Gemini e Anthropic complementam os
catálogos com regras conservadoras por família. Catálogos incompletos podem deixar
recursos como desconhecidos. O modo Automático usa o padrão do provedor.
O modo visual envia imagens somente para um modelo identificado como compatível
ou se o usuário ativá-lo explicitamente. Para modelos de texto, a árvore de
acessibilidade é usada, sem cliques por coordenadas inferidos de imagens.

### OpenRouter: Nemotron e HTTP 404
O ID exato `nvidia/nemotron-3.5-super-vl:free` preserva o sufixo :free;
a rota pública consultada informa visão, texto e reasoning. A disponibilidade
pode mudar. Por padrão, perfis existentes mantêm o roteamento privado
(`data_collection: deny`). Se o catálogo ou a inferência não encontrar rota,
edite o perfil e selecione "Padrão" em Roteamento apenas se aceitar as políticas
de dados dos provedores. Confira também as preferências da conta OpenRouter.
Nenhum fallback pago é selecionado pelo app. "Testar modelo (sem tela)" executa
uma solicitação real usando a chave local e não envia captura de tela.
Erros 400, 401, 402, 403, 404, 429 e 5xx têm diagnósticos específicos.

### Captura e acessibilidade
Janelas transitórias (próprio app, painel do sistema, diálogo de permissão ou
raiz ausente) aguardam até 10 segundos; não são chamadas de telas protegidas.
Campos de senha só bloqueiam se estiverem visíveis e dentro da tela, e apps
sensíveis conhecidos e tela bloqueada continuam protegidos. A captura tenta
novamente erros transitórios; se o Android informar janela segura, encerra.
Quando a captura falha por outro motivo e a janela continua disponível, o agente
pode usar a árvore acessível sem cliques por coordenadas. Não remove FLAG_SECURE
nem tenta contornar proteções do sistema.

## Conta ChatGPT / Skydive ao vivo (experimental)
A opção nova reproduz o método publicado no Mobile Dive: autorização pelo navegador
usando OAuth authorization code + PKCE, callback de loopback com verificação de
estado, credenciais criptografadas pelo Android Keystore, renovação de sessão
e negociação WebRTC do serviço Skydive. O aplicativo não coleta senha do ChatGPT
nem usa cookies do navegador. A tela de autorização pode identificar o cliente
público Codex, como no projeto original. A integração não é oficial de parceiros
nem garante acesso: depende da aceitação pelo serviço e elegibilidade da conta;
não contorna restrições, erros de autorização ou limites.

Em Provedores, toque em Conectar conta ChatGPT e conclua a autorização no navegador,
depois volte ao Dive. Ative Skydive e inicie a sessão ao vivo, aceitando os diálogos
do microfone e compartilhamento de tela do Android. O aplicativo usa MediaProjection
para captura contínua, áudio WebRTC e um canal de dados negociado. O controle
continua usar Android AccessibilityService. O comando digitado é enviado ao canal
quando a sessão abre; o usuário pode falar ou enviar comandos escritos adicionais
pelo app. Pare no botão flutuante, no indicador de captura do sistema ou na
notificação. A orientação deve permanecer igual; o compartilhamento pausa no
próprio Dive e encerra em telas identificadas como protegidas.

O modo experimental não foi validado com uma conta ChatGPT real; o backend não é
API pública para apps independentes, pode recusar o cliente e pode mudar. O
gerenciamento de provedores por API key permanece disponível e independente.

## Segurança
Todos os perfis e segredos ficam em um único envelope AES-GCM protegido por
Android Keystore, sem backup do app. O formulário é protegido de capturas.
Base URL HTTPS obrigatória; URL com credenciais/query/fragmentos ou redirecionamento
é recusada. Não registramos chaves nem respostas brutas. O app confirma antes
de transmitir dados em uma sessão. Para ações sensíveis, a interface solicita
confirmação conforme detecção heurística; isso não substitui supervisão humana.
A IA não é autorizada a aceitar os botões da confirmação. Não abra telas
privadas; o filtro de senha/apps bancários não é exaustivo.

## Referências
- https://openai.com/index/meet-skydive/
- https://help.openai.com/en/articles/20001410-sign-in-with-chatgpt
- https://developers.openai.com/api/docs/guides/reasoning
- https://developers.openai.com/api/reference/resources/models/methods/list
- https://openrouter.ai/docs/api_reference/models
- https://openrouter.ai/docs/guides/best-practices/reasoning-tokens
- https://platform.claude.com/docs/en/api/models/list
- https://platform.claude.com/docs/en/build-with-claude/thinking/adaptive
- https://ai.google.dev/gemini-api/docs/thinking
- https://api-docs.deepseek.com/api/list-models/
- https://api-docs.deepseek.com/guides/thinking_mode/
- https://github.com/PallavAg/mobile-dive (referência de proposta; código Android próprio)

## Compilação e validação
Android SDK Platform 35, Build Tools 35.0.0, JDK (ou ECJ via ECJ_JAR), zip e bash.
Baixe e descompacte o AAR WebRTC Android de Maven Central: https://repo.maven.apache.org/maven2/io/github/webrtc-sdk/android/150.7871.10/android-150.7871.10.aar (SHA-256: a7fce0bd117e52e7dcf5f89a8a706ff4b7c03fb54f496fb404a03f87b215e343). Execute `ANDROID_HOME=/caminho/sdk RTC_DIR=/caminho/aar-descompactado ./build.sh`. O resultado fica em out/Dive_Android.apk.
A chave de assinatura não faz parte do código-fonte. O build gera uma chave de
desenvolvimento local; APKs compilados com uma chave distinta não atualizam
instalações assinadas com a chave anterior. Preserve sua própria chave para
atualizações futuras. Não publique arquivos de assinatura, tokens nem API keys.

Validação V6: 50 verificações novas de memória, cancelamento e retry (incluindo
429/503, Retry-After e X-Should-Retry em HTTPS local, e dois turnos com contexto),
21 verificações de estado do microfone e tempos de espera, além de 49 verificações de protocolo, roteamento, classificação de tela
e HTTPS local (catálogo, inferência, teste e HTTP 404); 15 verificações de
autorização local. Compilação Java/DEX, manifesto, assinatura do APK.
A rota pública do modelo Nemotron gratuito foi consultada diretamente; não foram
usadas credenciais reais, portanto não há confirmação de inferência autenticada
ou do comportamento do AccessibilityService, painel e captura física do microfone
no aparelho do usuário. O reconhecimento de voz contínuo ainda não foi
validado em hardware Android real; os testes HTTPS usam um servidor local
com credenciais de teste. A validação do áudio WebRTC ao vivo depende de
uma sessão autenticada; os testes JVM verificam a lógica, não o hardware.
O servidor de testes e os stubs JVM não integram o APK.

## Licença e créditos

Apache License 2.0 (veja [LICENSE](LICENSE)). As licenças e atribuições
originais de Mobile Dive e WebRTC estão preservadas em [NOTICE](NOTICE) e
[assets](assets/). O fluxo experimental Skydive usa uma interface que pode
mudar e não constitui uma integração oficial.
