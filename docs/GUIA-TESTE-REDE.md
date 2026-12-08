# Guia de teste em rede real

Objetivo: provar que o HackRace funciona com **computadores diferentes**, e não só em `localhost`.
Cenário: **PC1** roda o servidor (e, se quiser, um jogador); **PC2** roda o outro jogador. Os dois na mesma rede (mesmo roteador ou mesmo Wi-Fi).

## 1. Descobrir o IP do servidor

Ao subir o servidor (`mvn exec:java`), ele imprime as linhas `Endereço para os clientes: 192.168.x.x:4444`. Esse é o endereço que o PC2 vai digitar. Se aparecer mais de um, use o da rede que os dois PCs compartilham (em geral `192.168.…` ou `10.…`).

Conferir à mão: Windows `ipconfig` (campo *Endereço IPv4*); Linux `ip -4 addr`.

## 2. Liberar a porta no firewall do PC1

O firewall bloqueia conexões de entrada por padrão. A porta do jogo é a **TCP 4444**.

- **Windows** (PowerShell como administrador):
  ```
  netsh advfirewall firewall add rule name="HackRace" dir=in action=allow protocol=TCP localport=4444
  ```
  Para remover depois: `netsh advfirewall firewall delete rule name="HackRace"`.
  Se o Windows perguntar se o Java pode se comunicar na rede, marque **Redes privadas** e permita.
- **Linux (ufw)**: `sudo ufw allow 4444/tcp` (remover: `sudo ufw delete allow 4444/tcp`).

## 3. Testar a conectividade ANTES do jogo (no PC2)

Vá do mais simples ao mais específico; onde falhar está o problema.

| Teste | Comando | Se passar |
|---|---|---|
| Os PCs se enxergam | `ping 192.168.x.x` | a rede está ok (alguns roteadores bloqueiam ping; não é definitivo) |
| A porta está aberta | Windows: `Test-NetConnection 192.168.x.x -Port 4444`<br>Linux: `nc -vz 192.168.x.x 4444` | `TcpTestSucceeded : True` / `succeeded` |
| O servidor é o HackRace | `mvn exec:java -Dexec.mainClass=hackrace.cliente.ClienteConsole -Dexec.args="192.168.x.x 4444"` | aparece `<- HACKRACE 1.0` |

## 4. Jogar

1. PC1: `mvn exec:java` (servidor).
2. PC1 e PC2: `mvn javafx:run` (ou rodar `hackrace.cliente.Launcher` no IntelliJ).
3. Na tela de conexão do PC1 use `localhost`; no PC2 use o IP do PC1. Porta `4444`.
4. Um cria a sala, o outro entra com o código, os dois clicam em PRONTO.

## 5. Se der errado

| Sintoma | Causa provável |
|---|---|
| `Connection refused` (recusada na hora) | servidor não está rodando, ou porta/IP errados |
| `timed out` / demora 5 s e falha | firewall bloqueando, IP errado, PCs em redes diferentes, ou Wi-Fi com "isolamento de clientes" (comum em rede pública/visitantes) |
| Funciona com `localhost` e não com o IP | quase sempre firewall do PC1 |
| `resposta inesperada: não é um servidor HackRace` | a porta é de outro programa |
| `servidor: apelido em uso` | outro jogador já escolheu esse apelido; troque |
| Cai depois de ~60 s parado | o cliente não está mandando PING (use o jogo, não um cliente antigo) |

## 5.1 Teste rápido de saúde

Antes de depender da rede, confira que tudo funciona só no PC1 com `localhost`. Se funcionar ali e falhar no PC2, o problema é de rede, não de código.

## 6. Captura com Wireshark (para a apresentação)

1. Instale o Wireshark no **PC1** (servidor) e escolha a placa de rede da rede local (Wi-Fi ou Ethernet). Capturar `localhost` no Windows exige configuração extra; por isso use os dois PCs.
2. Filtro de exibição: `tcp.port == 4444`. Dê **Start** e depois conecte o cliente do PC2.
3. O que mostrar e explicar:
   - **Handshake de 3 vias**: `SYN`, `SYN, ACK`, `ACK` quando o cliente conecta.
   - **Dados em texto puro**: clique com o botão direito num pacote > *Follow > TCP Stream*. Aparecem `HACKRACE 1.0`, `NICK ana`, `CRIAR`, `SALA_CRIADA ...`, `CONTAGEM 3`, `PROGRESSO 12` e assim por diante, exatamente o protocolo da tabela do README.
   - **Pacotes pequenos saindo na hora**: cada `PROGRESSO` vai num segmento próprio (`PSH, ACK`), efeito do `TCP_NODELAY` (sem ele, o algoritmo de Nagle poderia juntar ou atrasar mensagens pequenas).
   - **Heartbeat**: com a partida parada, um `PING` do cliente e um `PONG` do servidor a cada ~20 s.
   - **Encerramento**: `FIN, ACK` quando o jogador clica em sair ou fecha o jogo.
4. Gráfico útil: *Statistics > Flow Graph* (linha do tempo cliente-servidor). Salve a captura em *File > Save As* (`.pcapng`) e tire prints.

## 7. Experimentos para mostrar na demo

| Experimento | O que acontece | O que explica |
|---|---|---|
| Fechar o jogo do PC2 no meio da partida | PC1 vê "saiu da sala" e vence por W.O. na hora | o TCP avisa o fim (`FIN`/`RST`) e o servidor trata |
| Desligar o Wi-Fi do PC2 no meio da partida | demora (até ~60 s) para o PC1 vencer por W.O. | queda "silenciosa": sem `FIN`, só o tempo limite e a falta de `PING` revelam |
| Olhar o rodapé do jogo | latência em ms entre cliente e servidor | medida pelo `PING`/`PONG` |
| Dois jogadores digitando juntos | a barra do adversário se move em tempo real | `PROGRESSO` repassado pelo servidor |

## 8. Checklist de aceitação da v1

- [ ] PC2 conecta ao IP do PC1 e escolhe apelido
- [ ] criar sala, entrar com código, os dois veem o adversário
- [ ] contagem 3-2-1 aparece junto nos dois
- [ ] barra do adversário avança em tempo real
- [ ] resultado igual nos dois PCs, com tempo e PPM
- [ ] revanche funciona
- [ ] fechar um jogo no meio dá W.O. para o outro
- [ ] captura do Wireshark salva com handshake, texto do protocolo e `FIN`
