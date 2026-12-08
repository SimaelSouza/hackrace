# HackRace

Corrida de digitação multiplayer com tema hacker.

**Stack:** Java 21, Maven, sockets TCP (`java.net`), JavaFX (interface, a partir da etapa 8).

## Estado atual: etapas 0 a 9 (jogo completo; falta executar o guia de rede real)

- **Etapa 0:** projeto Maven com JavaFX configurado e janela de teste com o tema hacker.
- **Etapa 1:** servidor TCP multi-thread (uma thread por cliente).
- **Etapa 2:** protocolo de texto, apelidos únicos.
- **Etapa 3:** salas de 2 jogadores (criar, entrar, sair) com avisos em tempo real ao adversário.
- **Etapa 4:** `PRONTO`, sorteio do texto e contagem regressiva 3-2-1 sincronizada para os dois jogadores.
- **Etapa 5:** progresso em tempo real (`PROGRESSO`), fim da corrida validado pelo servidor (`FIM`), `RESULTADO` com tempo e palavras por minuto, e revanche.
- **Etapa 6:** robustez: vitória por W.O. se o adversário sai no meio da partida, `PING`/`PONG`, defesas contra clientes com defeito (linha longa, excesso de mensagens, inatividade, servidor lotado, cliente lento) e log com horário.
- **Etapa 7:** camada de rede do cliente (`ConexaoServidor` + `OuvinteConexao`): thread de escuta, callbacks por evento, envio em fila, `PING` automático a cada 20 s com medida de latência.
- **Etapa 8:** interface JavaFX com quatro telas (conexão, lobby, corrida, resultado), tema hacker em CSS e classe de entrada `Launcher`.
- **Etapa 9:** guia de teste em rede real (`docs/GUIA-TESTE-REDE.md`) e o servidor passa a mostrar os IPs em que aceita conexões.

## Estrutura

```
src/main/java/hackrace/
  protocolo/Config.java            porta e versão
  protocolo/Protocolo.java         vocabulário do protocolo (comandos e respostas)
  protocolo/Mensagem.java          separa uma linha em COMANDO + argumento
  servidor/Servidor.java           aceita conexões (laço accept), limite de clientes
  servidor/AtendeCliente.java      interpreta os comandos de UM cliente (1 thread por cliente)
  servidor/Jogador.java            apelido, sala atual e FILA DE ENVIO com thread escritora
  servidor/Limites.java            limites de proteção (tempo, clientes, linha, taxa, fila)
  servidor/LeitorDeLinhas.java     leitor de linhas com tamanho máximo
  servidor/LimiteDeTaxa.java       limite de mensagens por segundo (balde de fichas)
  servidor/Log.java                log com horário (hora:min:seg.milésimos)
  servidor/RegistroApelidos.java   apelidos únicos (operação atômica)
  servidor/Sala.java               sala: 2 vagas, estados, texto, prontos, rodada da contagem
  servidor/GerenciadorSalas.java   catálogo de salas (ConcurrentHashMap)
  servidor/Contagem.java           thread da contagem 3-2-1 de uma sala
  servidor/BancoDeTextos.java      textos das corridas (comandos de redes)
  cliente/ConexaoServidor.java     camada de rede do cliente: 3 threads (escuta, envio, PING)
  cliente/OuvinteConexao.java      eventos que a rede avisa para a interface (callbacks)
  cliente/ProgressoDigitacao.java  regra da digitação (acertos/erros/completo), sem interface
  cliente/Launcher.java            classe de entrada do jogo (chama o JavaFX)
  cliente/ui/HackRaceApp.java      janela única, troca de telas, rodapé com latência
  cliente/ui/OuvinteNaThreadFx.java ponte rede -> thread da interface (Platform.runLater)
  cliente/ui/Sessao.java           apelido, sala e adversário atuais
  cliente/ui/Tela*.java            telas: Conexao, Lobby, Corrida, Resultado
  cliente/ClienteConsole.java      cliente de teste no terminal (2 threads, sem ConexaoServidor)
  cliente/AppTeste.java            janela JavaFX de teste de ambiente
src/main/resources/css/hacker.css
```

## Protocolo (texto, uma mensagem por linha)

| Cliente envia | Servidor responde | Observação |
|---|---|---|
| *(conecta)* | `HACKRACE 1.0` | banner de boas-vindas |
| `NICK <apelido>` | `BEMVINDO <apelido>` | 3 a 15 caracteres: letras, números, `_`. Único (sem diferenciar maiúsculas) |
| `CRIAR` | `SALA_CRIADA <codigo>` | código de 4 caracteres, ex.: `K7QM` |
| `ENTRAR <codigo>` | `ENTROU <codigo>` | depois do `ENTROU`, chega `ADVERSARIO_ENTROU <apelido>` se já havia alguém |
| `SAIR` | `SAIU <codigo>` | sai da sala, continua conectado |
| `PRONTO` | `PRONTO_OK` | precisa estar numa sala com 2 jogadores. Quando os dois ficam prontos, começa a contagem. Depois de uma corrida terminada, `PRONTO` é a revanche |
| `PROGRESSO <n>` | *(nada)* | `n` = caracteres digitados corretamente desde o começo. Só vale depois da `LARGADA`. Sem resposta de sucesso (para não dobrar o tráfego); só erros voltam |
| `FIM` | `RESULTADO ...` (aos dois) | "terminei". O servidor confere antes de aceitar |
| `PING` | `PONG` | batimento cardíaco; funciona em qualquer momento. O cliente deve mandar a cada 20 s (veja "Defesas") |
| `QUIT` | `ATE_LOGO` | servidor encerra a conexão |

**Eventos** (o servidor envia sozinho, sem o cliente pedir):

| Evento | Quando |
|---|---|
| `ADVERSARIO_ENTROU <apelido>` | alguém entrou na sua sala |
| `ADVERSARIO_SAIU <apelido>` | seu adversário saiu ou caiu |
| `ADVERSARIO_PRONTO <apelido>` | seu adversário apertou `PRONTO` e você ainda não |
| `TEXTO <texto>` | os dois estão prontos: este é o texto da corrida |
| `CONTAGEM <n>` | 3, 2, 1, com 1 segundo entre cada um |
| `LARGADA` | pode digitar |
| `ADVERSARIO_PROGRESSO <apelido> <n>` | seu adversário já digitou `n` caracteres certos (só quando o valor muda) |
| `RESULTADO <vencedor> <ms> <ppm>` | fim da corrida: quem ganhou, tempo em milissegundos e palavras por minuto (1 palavra = 5 caracteres) |
| `RESULTADO_WO <vencedor>` | seu adversário saiu ou caiu **no meio da partida**: você vence por W.O. (vem depois do `ADVERSARIO_SAIU`) |
| `PARTIDA_CANCELADA` | seu adversário saiu durante a **contagem** (ninguém vence) |

**Erros:** `ERRO <motivo>`. Exemplos: `ERRO apelido em uso`, `ERRO sala cheia`, `ERRO sala nao encontrada`, `ERRO envie NICK <apelido> primeiro`, `ERRO aguarde um adversario entrar`, `ERRO partida em andamento`, `ERRO a partida nao esta em andamento`, `ERRO progresso fora do texto`, `ERRO progresso impossivel`, `ERRO texto incompleto`, `ERRO tempo impossivel`, `ERRO partida ja finalizada`.

Quatro erros **encerram a conexão** logo depois de serem enviados: `ERRO linha longa demais`, `ERRO excesso de mensagens`, `ERRO inatividade` e `ERRO servidor cheio`.

Os comandos aceitam maiúsculas ou minúsculas. Uma sessão passa por três situações: sem apelido (só `NICK`/`PING`/`QUIT`), com apelido fora de sala (`CRIAR`/`ENTRAR`) e dentro de sala (`SAIR`/`PRONTO`/`PROGRESSO`/`FIM`).

### Defesas do servidor (etapa 6)

Um servidor de rede recebe dados de quem ele não controla. Cada defesa protege os outros jogadores de um cliente com defeito ou mal-intencionado:

| Problema | Defesa | Padrão |
|---|---|---|
| Cliente manda linha enorme (ou sem quebra de linha) para estourar a memória | `LeitorDeLinhas` com tamanho máximo | 128 caracteres |
| Cliente inunda o servidor de mensagens | `LimiteDeTaxa` (balde de fichas) | rajada de 60, depois 40/s |
| Cliente fica mudo (travou, cabo desligado, PC dormiu) | `setSoTimeout` + `PING` | 60 s sem receber nada |
| Muitos clientes esgotam threads e memória | limite de clientes simultâneos | 200 |
| Cliente para de ler e trava a escrita do servidor | fila de envio por jogador com thread escritora | fila de 256 linhas |
| Defeito do nosso código numa thread de cliente | `catch (RuntimeException)` + `finally` de limpeza | n/a |
| Uma conexão falha ao ser aceita (ex.: muitos arquivos abertos) | o laço do `accept` registra e continua | n/a |

Os limites ficam em `Limites.java` e podem ser trocados na linha de comando, por exemplo `java -Dhackrace.timeoutOciosoMs=5000 -Dhackrace.maxClientes=10 ...`. No Maven: `mvn exec:java -Dhackrace.timeoutOciosoMs=5000`. O cliente deve mandar `PING` a cada 20 s (`Config.INTERVALO_PING_MS`).

### O que o servidor confere (etapa 5)

| Verificação | Resposta se falhar |
|---|---|
| `PROGRESSO` só com a sala em `JOGANDO` (depois da `LARGADA`) | `ERRO a partida nao esta em andamento` |
| `n` é um número entre 0 e o tamanho do texto | `ERRO uso: PROGRESSO <numero>` / `ERRO progresso fora do texto` |
| `n` ≤ 30 caracteres/segundo × tempo desde a largada + 5 (impede "colar" o texto) | `ERRO progresso impossivel` |
| `FIM` só se o último `PROGRESSO` aceito foi o texto inteiro | `ERRO texto incompleto` |
| `FIM` só se o tempo desde a largada permite 30 caracteres/segundo | `ERRO tempo impossivel` |
| `FIM` só vale para o primeiro a chegar; o segundo recebe | `ERRO partida ja finalizada` |

### Linha do tempo de uma partida

```
ana                      SERVIDOR                      bruno
 | ---- PRONTO ---------> |                              |
 | <--- PRONTO_OK ------- | --- ADVERSARIO_PRONTO ana -> |
 |                        | <------------- PRONTO ------ |
 |                        | ------------- PRONTO_OK ---> |
 | <--- TEXTO ... ------- | ------------- TEXTO ... ---> |
 | <--- CONTAGEM 3 ------ | ------------- CONTAGEM 3 --> |   (1 s)
 | <--- CONTAGEM 2 ------ | ------------- CONTAGEM 2 --> |   (1 s)
 | <--- CONTAGEM 1 ------ | ------------- CONTAGEM 1 --> |   (1 s)
 | <--- LARGADA --------- | ------------- LARGADA -----> |
 | ---- PROGRESSO 12 ---> |                              |
 |                        | --- ADVERSARIO_PROGRESSO ana 12 --> |
 |                        | <------- PROGRESSO 6 ------- |
 | <- ADVERSARIO_PROGRESSO bruno 6 -                     |
 |          ...           |            ...               |
 | ---- PROGRESSO 41 ---> |                              |
 | ---- FIM ------------> |   (servidor confere e fecha) |
 | <-- RESULTADO ana 3417 144 --- RESULTADO ana 3417 144 --> |
```

(`3417` = tempo em ms medido pelo servidor, `144` = palavras por minuto, para um texto de 41 caracteres.)

## Como executar

Todos os comandos na pasta do projeto (onde está o `pom.xml`).

### Em dois computadores (etapa 9)

Veja o guia passo a passo em [`docs/GUIA-TESTE-REDE.md`](docs/GUIA-TESTE-REDE.md): descobrir o IP, liberar o firewall, diagnosticar falhas, capturar no Wireshark e roteiro de demonstração.

### Jogar (etapa 8)

1. Suba o servidor (`mvn exec:java`, veja abaixo).
2. Abra o jogo **duas vezes** (dois terminais, ou duas execuções da classe `hackrace.cliente.Launcher` no IntelliJ):

```bash
mvn javafx:run
```

3. Em cada janela: servidor `localhost`, porta `4444`, um apelido diferente. Um jogador cria a sala e passa o código ao outro, que entra; os dois clicam em PRONTO, aparece a contagem 3-2-1 e vale digitar.

Para testar só o ambiente JavaFX (etapa 0), execute a classe `hackrace.cliente.AppTeste` pelo IntelliJ.

### Testar o servidor, as salas e a corrida (etapas 1 a 6)

Terminal 1, servidor:

```bash
mvn exec:java
```

Terminais 2 e 3, **dois jogadores**:

```bash
mvn exec:java -Dexec.mainClass=hackrace.cliente.ClienteConsole
```

Roteiro de teste manual:

```
Terminal 2 (ana)                    Terminal 3 (bruno)
NICK ana
CRIAR            -> SALA_CRIADA K7QM
                                    NICK bruno
                                    ENTRAR K7QM  -> ENTROU K7QM
                                                    ADVERSARIO_ENTROU ana
<- ADVERSARIO_ENTROU bruno
                                    SAIR         -> SAIU K7QM
<- ADVERSARIO_SAIU bruno
```

Para a contagem: com os dois na sala, digite `PRONTO` nos dois terminais. Cada um deve receber o mesmo `TEXTO`, depois `CONTAGEM 3`, `2`, `1` e `LARGADA`, quase ao mesmo tempo.

Para a corrida (o cliente de console mostra uma `[dica]` com o tamanho do texto, chamado `N` abaixo). Depois da `LARGADA`:

1. No terminal de ana: `PROGRESSO 5`. O terminal de bruno deve mostrar `ADVERSARIO_PROGRESSO ana 5`.
2. Tente trapacear logo na largada: `PROGRESSO N` deve dar `ERRO progresso impossivel`.
3. Vá subindo o número aos poucos (`PROGRESSO 10`, `PROGRESSO 20`...) até `PROGRESSO N`, e então `FIM`. Os dois terminais recebem o mesmo `RESULTADO`.
4. Para a revanche, digite `PRONTO` nos dois terminais.

Como o servidor limita a 30 caracteres por segundo, subir devagar à mão sempre passa; é a proteção contra "colar" o texto inteiro de uma vez.

Teste também: apelido repetido, `ENTRAR` com código errado, um terceiro jogador numa sala cheia, `PRONTO` sozinho na sala, e **fechar um terminal à força** (Ctrl+C) durante a contagem: o outro jogador deve receber `ADVERSARIO_SAIU` e `PARTIDA_CANCELADA`, e a contagem para. Se for durante a corrida, ele recebe `RESULTADO_WO` e vence.

Também funciona com `nc localhost 4444` ou `telnet localhost 4444`.

Outra porta: `mvn exec:java -Dexec.args="5000"` no servidor, e `-Dexec.args="localhost 5000"` no cliente.

Em outro computador da rede: troque `localhost` pelo IP do servidor (`ip a` no Linux, `ipconfig` no Windows) e libere a porta no firewall.

## O que você precisa saber explicar

### Etapa 1: servidor multi-thread

1. **Por que uma thread por cliente?** `accept()` e `readLine()` são chamadas bloqueantes. Se o mesmo laço fizesse as duas coisas, um cliente conectado travaria os demais.
2. **O que o `accept()` devolve?** Um `Socket` novo, dedicado àquele cliente. O `ServerSocket` só escuta e segue livre para aceitar outros.
3. **TCP é fluxo de bytes, não de mensagens.** Por isso usamos a quebra de linha como delimitador (o `readLine()` devolve uma mensagem por vez).
4. **Por que dois fluxos independentes (leitura e escrita)?** TCP é full-duplex: cliente e servidor podem enviar ao mesmo tempo. Por isso o cliente tem uma thread só para escutar.
5. **`TCP_NODELAY`:** desliga o algoritmo de Nagle (que junta mensagens pequenas). Em jogo em tempo real, queremos baixa latência.
6. **Por que o servidor não cai quando um cliente falha?** O erro de cada cliente é tratado dentro da própria thread dele; só falhas do `ServerSocket` encerram o servidor.

### Etapa 2: protocolo e apelidos

7. **O que é um protocolo de aplicação?** O TCP entrega bytes; o protocolo define o que eles significam. O nosso é de texto (`COMANDO argumento`), como o SMTP e o HTTP/1.1, e pode ser testado com `nc`.
8. **Por que o servidor valida tudo?** Nunca se confia no que o cliente manda (apelido inválido, comando fora de hora). O servidor responde `ERRO` e a conexão continua.
9. **Condição de corrida no apelido.** `if (!contem) adiciona` não é seguro: duas threads passam no `if` juntas. O `add()` do conjunto concorrente testa e insere numa operação atômica, então só uma ganha.
10. **Eventos assíncronos.** Avisos como `ADVERSARIO_ENTROU` chegam sem o cliente pedir. É por isso que o cliente precisa de uma thread só para escutar.

### Etapa 3: salas

11. **Estado compartilhado entre threads.** Todas as threads usam o mesmo `GerenciadorSalas` e as mesmas `Sala`. Por isso: `ConcurrentHashMap` no catálogo e `synchronized` nos métodos da sala (duas pessoas disputando a última vaga: só uma entra).
12. **Por que várias threads não podem escrever direto no mesmo socket?** A thread de A avisa o jogador B, enquanto a thread de B pode estar respondendo algo ao mesmo tempo. Escritas simultâneas misturariam as linhas no fluxo de bytes. (Na etapa 3 resolvemos com `synchronized` em `enviar()`; na etapa 6 trocamos por uma fila de envio com uma única thread escritora, que resolve isso e mais um problema. Veja a pergunta 36.)
13. **Por que `jogadores()` devolve uma cópia?** Para ninguém percorrer a lista original enquanto outra thread a altera (`ConcurrentModificationException`).
14. **Como detectamos a queda de um jogador?** `readLine()` devolve `null` (conexão fechada) ou lança `IOException` (rede caiu). O bloco `finally` roda nos dois casos: tira o jogador da sala, avisa o adversário e libera o apelido.
15. **Por que a sala tem a flag `fechada`?** Se alguém ainda guarda o código de uma sala que acabou de esvaziar, não deve conseguir entrar nela.

### Etapa 4: PRONTO, texto e contagem

16. **Quem controla o tempo da largada?** O servidor. Os relógios dos clientes não são sincronizados entre si. O servidor manda cada número aos dois no mesmo instante (nos testes, diferença de cerca de 0,1 ms entre os dois) e marca o instante da largada (`inicioNanos`) para medir o tempo da corrida na etapa 5.
17. **Por que a contagem roda numa thread própria?** `Thread.sleep(1000)` bloquearia a thread do jogador que apertou `PRONTO`, e ele não conseguiria nem sair da sala durante a contagem.
18. **O que é a `rodada` e por que ela existe?** Se um jogador sai durante a contagem e outro entra e os dois apertam `PRONTO` rapidamente, nasce uma segunda contagem enquanto a thread da primeira ainda dorme. Sem a `rodada`, a thread antiga acordaria e os jogadores receberiam `CONTAGEM 2` duas vezes (já testamos: o teste falha sem essa proteção). Com ela, a thread antiga percebe que o número mudou e termina.
19. **Por que verificar e transmitir sob o mesmo cadeado?** Se a contagem checasse "ainda vale?" e só depois enviasse, um jogador poderia cancelar entre as duas coisas e o `CONTAGEM 2` chegaria depois do `PARTIDA_CANCELADA`. `transmitirContagem()` faz as duas coisas de forma indivisível.
20. **Por que `synchronized (sala)` dentro do `AtendeCliente`?** A mudança de estado e os avisos ficam no mesmo bloco, então os dois jogadores veem os eventos na mesma ordem em que a sala mudou. Sem isso, o `ADVERSARIO_PRONTO` poderia chegar depois do `TEXTO` quando os dois apertam `PRONTO` ao mesmo tempo.
21. **Por que quem decide "sou o segundo a ficar pronto?" é atômico?** `marcarPronto()` é `synchronized`: mesmo que os dois apertem `PRONTO` no mesmo microssegundo, só um deles dispara a contagem (testado com 25 salas simultâneas, duas vezes).
22. **Por que o `TEXTO` vai antes da contagem e nenhum progresso vale antes da `LARGADA`?** Para a tela poder mostrar o texto enquanto os jogadores se preparam. Na etapa 5, o servidor só aceita `PROGRESSO` com a sala em `JOGANDO`.

### Etapa 5: progresso, fim e resultado

23. **Por que o servidor não confia no cliente?** O cliente é só um programa na máquina do jogador, e qualquer um pode escrever outro que mande `FIM` com um tempo falso. Por isso o cliente apenas AFIRMA ("digitei `n`", "terminei") e o servidor decide: o tempo vem do relógio do servidor (`System.nanoTime()` desde a largada), nunca de um número enviado pelo cliente.
24. **Como o servidor detecta trapaça sem ver o teclado?** Por plausibilidade: um humano não passa de 30 caracteres por segundo. `PROGRESSO` acima de `30 × segundos + 5` é `progresso impossivel` (cobre "colar" o texto), e `FIM` antes do tempo mínimo é `tempo impossivel`. Não pega um robô que digita em ritmo humano; para um jogo de faculdade é um limite razoável, e dá para explicar isso na apresentação.
25. **Por que `PROGRESSO` não tem resposta de sucesso?** Seria uma mensagem a mais a cada atualização. Só erros voltam. O cliente também só deve enviar quando o número muda, e o servidor nem repassa valores repetidos (economia de tráfego).
26. **O que são mensagens "em voo" e por que o `PROGRESSO` atrasado é ignorado em silêncio?** Enquanto a mensagem de um jogador viaja pela rede, o adversário pode já ter terminado. Quando ela chega, a corrida acabou. Isso é normal em redes, não é erro do jogador, então o servidor ignora sem mandar `ERRO`. Já o `FIM` atrasado recebe `partida ja finalizada`, porque é raro e informativo.
27. **Como o servidor escolhe o vencedor se os dois mandam `FIM` ao mesmo tempo?** `finalizar()` é `synchronized`, então um é processado antes do outro. O primeiro vira o vencedor e a sala passa a `FINALIZADA`; o segundo encontra a sala já finalizada. Testamos com 20 salas em que os dois jogadores enviam `FIM` ao mesmo tempo: em todas houve exatamente um vencedor e os dois receberam o mesmo `RESULTADO`.
28. **Isso é justo?** Quase. Vence quem tem o `FIM` processado primeiro, então quem tem mais latência de rede leva uma pequena desvantagem. Numa rede local isso é de milissegundos. Uma alternativa seria o servidor estimar a latência de cada jogador e compensar; fica como extra.
29. **Como funciona a revanche?** `PRONTO` com a sala em `FINALIZADA` volta a sala para `AGUARDANDO` e zera prontos e progresso; o jogador conta como o primeiro a ficar pronto. O texto é sorteado de novo.
30. **Por que sair depois do fim não é `PARTIDA_CANCELADA`?** A partida já tinha terminado, então não há nada a cancelar; o adversário só recebe `ADVERSARIO_SAIU`.
31. **Por que a decisão de repassar o progresso fica sob `synchronized (sala)`?** Mesma regra de ouro da etapa 4: a mudança de estado e os avisos saem sob o mesmo cadeado, então cada jogador vê os eventos na ordem em que a sala mudou. Nos testes, cada jogador recebeu todos os progressos do adversário, na ordem, sem perdas nem duplicatas.

### Etapa 6: robustez

32. **O que acontece se o adversário sai no meio da partida?** Quem sai (ou cai) perde: o outro recebe `ADVERSARIO_SAIU` e depois `RESULTADO_WO <vencedor>`. Se a saída foi durante a **contagem**, ninguém vence e vem `PARTIDA_CANCELADA`. Se a corrida **já tinha terminado**, vem só o `ADVERSARIO_SAIU`. Os três casos passam por `Sala.remover()`, que devolve o `Efeito` da saída; o mesmo código serve para `SAIR`, `QUIT` e queda de conexão.
33. **Por que um servidor precisa de limites?** Ele recebe dados de quem não controla. Sem limites, um único cliente defeituoso derruba o jogo de todos: uma linha de gigabytes sem quebra de linha esgota a memória (por isso o `LeitorDeLinhas` tem tamanho máximo, já que o `readLine()` comum não tem), uma enxurrada de mensagens consome a CPU, e milhares de conexões esgotam threads.
34. **Como funciona o limite de mensagens por segundo?** Balde de fichas (`LimiteDeTaxa`): o balde começa com 60 fichas, cada mensagem gasta uma, e ele ganha 40 por segundo. Aceita rajadas curtas (um jogador digitando rápido) e só barra quem se mantém acima do limite. Quem esvazia o balde recebe `ERRO excesso de mensagens` e é desconectado. Nos testes, de 400 `PING` enviados de uma vez, o servidor respondeu 60 e cortou o resto, sem afetar os outros jogadores.
35. **Para que serve o `PING`/`PONG` e o tempo limite?** `setSoTimeout` faz o `readLine()` lançar `SocketTimeoutException` se nada chegar por 60 s. Sem isso, um cliente "morto" (cabo desligado, PC que dormiu) ficaria para sempre ocupando uma sala, pois o TCP sozinho demora muito para perceber uma conexão que parou de responder sem se despedir. O cliente manda `PING` a cada 20 s para provar que está vivo (batimento cardíaco, ou *heartbeat*). Quem fica mudo é desconectado e o adversário é avisado.
36. **O que é a fila de envio e que problema ela resolve?** Escrever num socket pode **bloquear** quando o outro lado para de ler (o buffer de envio do sistema enche). Se a thread de A bloqueasse escrevendo para B enquanto segura o cadeado da sala, a sala inteira travaria por causa de um cliente. Agora `Jogador.enviar()` só coloca a linha numa fila (nunca bloqueia); uma thread escritora exclusiva de cada jogador tira da fila e escreve no socket. Se a fila enche, o cliente é lento demais e é desconectado. Bônus: com uma única thread escrevendo em cada socket, as linhas nunca se misturam e a ordem de entrada na fila é a ordem de chegada ao cliente. Foi testado de forma determinística: escrever direto num socket que ninguém lê travou a thread; com a fila, 65 chamadas a `enviar()` levaram 0,09 s e o cliente foi derrubado.
37. **Por que o `finally` espera a escritora antes de fechar o socket?** O `ATE_LOGO` e os `ERRO ...` de desconexão são enfileirados como qualquer linha. Fechar o socket logo depois os perderia. Por isso `encerrar()` coloca um marcador no fim da fila e `aguardarEscritor()` espera (até 2 s) a fila esvaziar antes de o `try-with-resources` fechar o socket.
38. **Por que o servidor limita o número de clientes?** Cada cliente usa duas threads (a que lê e a escritora). Sem limite, conexões demais esgotam threads e memória. Acima de 200, a conexão recebe `ERRO servidor cheio` e é fechada, sem criar thread.
39. **Por que o log tem horário em milissegundos?** Para mostrar na apresentação a ordem exata dos eventos de rede (por exemplo, a contagem saindo a cada 1000 ms e a largada).

### Etapa 7: camada de rede do cliente

40. **Por que separar a rede da interface?** Para a tela não saber nada de sockets: ela chama `criarSala()`, `pronto()`, `progresso(n)` e recebe eventos (`aoContagem`, `aoProgressoAdversario`...). Dá para testar a rede sem interface e trocar a interface sem mexer na rede.
41. **Por que o cliente precisa de uma thread só para escutar?** O TCP é *full-duplex* e o servidor fala quando quer (o adversário avançou, a contagem chegou). Se o cliente esperasse uma resposta depois de cada envio, perderia esses avisos. A thread `escuta-servidor` fica bloqueada no `readLine()` e transforma cada linha em um callback.
42. **De qual thread vêm os callbacks?** Da thread de escuta, nunca da thread da interface. No JavaFX só a thread da interface pode mexer nos componentes, então a etapa 8 usará `Platform.runLater(...)` dentro dos callbacks. Uma exceção no código do ouvinte é capturada para não matar a escuta.
43. **Por que o envio também tem fila e thread própria?** Pelo mesmo motivo da etapa 6: escrever no socket pode bloquear. Os métodos `pronto()`, `progresso()` etc. só enfileiram, então a thread da interface nunca trava esperando a rede.
44. **Como o `PING` evita a desconexão por inatividade?** A thread `ping-servidor` manda `PING` a cada 20 s, bem abaixo dos 60 s do servidor. O `PONG` de volta também mede a latência (`aoLatencia`), que pode aparecer na tela. Sem o `PING`, um jogador que só espera o adversário seria derrubado. Testado: com timeout de 2 s no servidor, o cliente sem `PING` foi desconectado (`ERRO inatividade`) e o com `PING` a cada 0,5 s ficou conectado por 5 s.
45. **Por que `connect` com tempo limite e leitura do banner?** `new Socket(host, porta)` pode esperar muito se o IP não responder (firewall descartando pacotes). Usamos `connect(endereço, 5000)` e, ao conectar, esperamos o banner `HACKRACE <versão>` por 5 s. Assim detectamos porta errada ou serviço que não é o HackRace e mostramos erro claro. Como bloqueia, na interface a conexão deve rodar numa thread de fundo.
46. **Como garantir que `aoDesconectar` é chamado uma vez só?** A desconexão pode ser detectada por três lugares (escuta, falha de envio, `close()`). Um `AtomicBoolean` com `compareAndSet(false, true)` deixa só o primeiro executar o encerramento; fechar o socket também destrava a thread de escuta presa no `readLine()`.

### Etapa 8: interface JavaFX

47. **Por que a interface não pode mexer na tela a partir da thread de rede?** Os componentes do JavaFX não são thread-safe: só a *JavaFX Application Thread* pode alterá-los. Os callbacks da `ConexaoServidor` vêm da thread de escuta, então a classe `OuvinteNaThreadFx` envolve cada evento em `Platform.runLater(...)`, que enfileira a tarefa para a thread da interface.
48. **Os eventos chegam em ordem?** Sim. `Platform.runLater` é uma fila FIFO, então a tela recebe TEXTO, CONTAGEM 3, 2, 1 e LARGADA na ordem do servidor. A tela destino é escolhida na hora em que o evento *executa* (não quando chega): assim o TEXTO troca o lobby pela corrida, e o CONTAGEM 3 seguinte já vai para a tela nova.
49. **Por que conectar numa thread de fundo?** `connect` bloqueia (até 5 s). Na thread da interface, a janela congelaria. A tela de conexão conecta numa thread de fundo e usa o resultado depois (o apelido aceito chega como evento `aoBemVindo`).
50. **Quem decide o resultado: o cliente ou o servidor?** O servidor. O cliente só informa "acertei n caracteres" (`PROGRESSO n`) e "terminei" (`FIM`). Tempo, PPM e vencedor vêm do relógio do servidor. Por isso uma interface adulterada não consegue declarar vitória: `FIM` fora de ritmo humano (mais de 30 caracteres por segundo) é recusado.
51. **Como a digitação é validada?** `ProgressoDigitacao` compara o que foi digitado com o texto: acertos são o maior prefixo igual; o resto é erro (vermelho) e o jogador precisa apagar. A interface só envia `PROGRESSO` quando o número de acertos muda, o que poupa rede e respeita o limite de mensagens. A regra é testável sem interface e sem rede.
52. **Por que não dá para colar o texto?** O campo só aceita alterações de um caractere por vez (`TextFormatter`). É uma proteção de conveniência no cliente; a proteção real é a do servidor.
53. **Por que existe a classe `Launcher`?** Quando a classe com `main` estende `Application` e o JavaFX está no classpath (Maven/IntelliJ), a JVM falha com "componentes JavaFX ausentes". O `Launcher` não estende `Application` e só chama `Application.launch`.
54. **O que acontece se a conexão cai no meio do jogo?** `aoDesconectar` (chamado uma vez) leva à tela de conexão com um aviso. O servidor trata o outro lado: se estava em partida, o adversário vence por W.O.

## Como testar a etapa 6 à mão

- **W.O.:** com a corrida em andamento, feche um terminal à força (Ctrl+C). O outro deve receber `ADVERSARIO_SAIU` e `RESULTADO_WO`.
- **Inatividade:** suba o servidor com `mvn exec:java -Dhackrace.timeoutOciosoMs=5000`, conecte um cliente e não digite nada: depois de 5 s ele recebe `ERRO inatividade`. Digitando `PING` de vez em quando, ele continua conectado.
- **Linha longa:** cole uma linha com mais de 128 caracteres: `ERRO linha longa demais` e a conexão cai.
- **Servidor cheio:** suba com `-Dhackrace.maxClientes=2` e abra três clientes: o terceiro recebe `ERRO servidor cheio`.

## Limitações conhecidas

- O texto da corrida só usa caracteres ASCII (sem acentos), para ninguém ser prejudicado pelo teclado.
- A interface das telas ainda não foi testada com a tela real de um desktop pelo autor do código; os dados de rede foram testados.
- O cliente de console não digita sozinho e não manda `PING`: quem calcula o `PROGRESSO` letra por letra é a interface JavaFX (etapa 8), usando a `ConexaoServidor`, que já manda o `PING` sozinha.
- A plausibilidade por velocidade não detecta um robô que digita em ritmo humano.
- Não há autenticação: qualquer um escolhe qualquer apelido livre.
- As mensagens trafegam em texto puro (sem TLS), o que também ajuda a depurar com Wireshark.
- Quem tem mais latência de rede leva uma pequena desvantagem na disputa do `FIM` (pergunta 28).
- O servidor mantém tudo em memória: se for reiniciado, as salas se perdem.

## Autor

Simael da Silva Souza - Dev Backend