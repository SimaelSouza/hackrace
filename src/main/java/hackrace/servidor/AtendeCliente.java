package hackrace.servidor;

import hackrace.protocolo.Config;
import hackrace.protocolo.Mensagem;
import hackrace.protocolo.Protocolo;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

public class AtendeCliente implements Runnable {

    /** Tempo máximo esperando a escritora esvaziar a fila (ex.: entregar o ATE_LOGO) ao desconectar. */
    private static final long ESPERA_ESCRITORA_MS = 2000;

    private final int id;
    private final Socket socket;
    private final RegistroApelidos apelidos;
    private final GerenciadorSalas salas;
    private final Runnable aoSair;

    private Jogador jogador;

    public AtendeCliente(int id, Socket socket, RegistroApelidos apelidos,
                         GerenciadorSalas salas, Runnable aoSair) {
        this.id = id;
        this.socket = socket;
        this.apelidos = apelidos;
        this.salas = salas;
        this.aoSair = aoSair;
    }

    @Override
    public void run() {
        try {
            // REDE: TCP_NODELAY desliga o algoritmo de Nagle (que junta mensagens pequenas
            // antes de enviar). Em jogo em tempo real, cada linha deve sair imediatamente.
            socket.setTcpNoDelay(true);
            // REDE: com setSoTimeout, um read() que não recebe NADA por esse tempo lança
            // SocketTimeoutException, em vez de esperar para sempre por um cliente "morto".
            socket.setSoTimeout(Limites.TIMEOUT_OCIOSO_MS);
        } catch (IOException e) {
            Log.erro("[#" + id + "] Não foi possível configurar o socket: " + e);
        }

        try (Socket s = socket;
             BufferedReader entrada = new BufferedReader(
                     new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter saida = new PrintWriter(s.getOutputStream(), true, StandardCharsets.UTF_8)) {

            jogador = new Jogador(id, s, saida);
            jogador.iniciarEscritor();
            try {
                jogador.enviar(Protocolo.BANNER + " " + Config.VERSAO);
                conversar(new LeitorDeLinhas(entrada, Limites.MAX_LINHA));
            } finally {
                limparSessao();
                jogador.encerrar();
                jogador.aguardarEscritor(ESPERA_ESCRITORA_MS);
            }
        } catch (IOException e) {
            Log.erro("[#" + id + "] Conexão encerrada com erro: " + e.getMessage());
        } catch (RuntimeException e) {
            Log.erro("[#" + id + "] Erro inesperado: " + e);
            e.printStackTrace();
        } finally {
            aoSair.run();
        }
    }

    private void conversar(LeitorDeLinhas leitor) throws IOException {
        LimiteDeTaxa limite = new LimiteDeTaxa(Limites.LIMITE_RAFAGA, Limites.LIMITE_MSG_POR_SEGUNDO);
        while (true) {
            String linha;
            try {
                linha = leitor.lerLinha();
            } catch (LeitorDeLinhas.LinhaLongaException e) {
                jogador.enviar(Protocolo.erro("linha longa demais"));
                Log.erro("[#" + id + "] desconectado: " + e.getMessage());
                return;
            } catch (SocketTimeoutException e) {
                jogador.enviar(Protocolo.erro("inatividade"));
                Log.erro("[#" + id + "] desconectado por inatividade");
                return;
            }
            if (linha == null) {
                return;
            }
            if (!limite.permitir()) {
                jogador.enviar(Protocolo.erro("excesso de mensagens"));
                Log.erro("[#" + id + "] desconectado: excesso de mensagens por segundo");
                return;
            }

            Mensagem msg = Mensagem.analisar(linha);
            if (!msg.comando().equals(Protocolo.PROGRESSO) && !msg.comando().equals(Protocolo.PING)) {
                Log.info("[#" + id + "] <- " + linha);
            }
            if (!processar(msg)) {
                return;
            }
        }
    }

    private boolean processar(Mensagem msg) {
        switch (msg.comando()) {
            case Protocolo.NICK -> tratarNick(msg.argumento());
            case Protocolo.CRIAR -> tratarCriar();
            case Protocolo.ENTRAR -> tratarEntrar(msg.argumento());
            case Protocolo.SAIR -> tratarSair();
            case Protocolo.PRONTO -> tratarPronto();
            case Protocolo.PROGRESSO -> tratarProgresso(msg.argumento());
            case Protocolo.FIM -> tratarFim();
            case Protocolo.PING -> jogador.enviar(Protocolo.PONG);
            case Protocolo.QUIT -> {
                jogador.enviar(Protocolo.ATE_LOGO);
                return false;
            }
            default -> jogador.enviar(Protocolo.erro("comando desconhecido"));
        }
        return true;
    }

    // ---------------------------------------------------------------- NICK

    private void tratarNick(String apelido) {
        if (jogador.getNome() != null) {
            jogador.enviar(Protocolo.erro("voce ja tem apelido: " + jogador.getNome()));
            return;
        }
        if (!apelido.matches(Protocolo.REGEX_APELIDO)) {
            jogador.enviar(Protocolo.erro("apelido invalido (3 a 15 letras, numeros ou _)"));
            return;
        }
        if (!apelidos.reservar(apelido)) {
            jogador.enviar(Protocolo.erro("apelido em uso"));
            return;
        }
        jogador.setNome(apelido);
        jogador.enviar(Protocolo.BEMVINDO + " " + apelido);
        Log.info("[#" + id + "] identificado como " + apelido);
    }

    // --------------------------------------------------------------- CRIAR

    private void tratarCriar() {
        if (!estaIdentificado() || jaEstaEmSala()) {
            return;
        }
        Sala sala = salas.criar(jogador);
        jogador.setSala(sala);
        jogador.enviar(Protocolo.SALA_CRIADA + " " + sala.getCodigo());
        Log.info("[#" + id + "] criou a sala " + sala.getCodigo()
                + " (salas abertas: " + salas.quantidadeSalas() + ")");
    }

    // -------------------------------------------------------------- ENTRAR

    private void tratarEntrar(String codigo) {
        if (!estaIdentificado() || jaEstaEmSala()) {
            return;
        }
        if (codigo.isEmpty()) {
            jogador.enviar(Protocolo.erro("uso: ENTRAR <codigo>"));
            return;
        }
        Sala sala = salas.buscar(codigo);
        if (sala == null) {
            jogador.enviar(Protocolo.erro("sala nao encontrada"));
            return;
        }

        synchronized (sala) {
            switch (sala.entrar(jogador)) {
                case CHEIA -> jogador.enviar(Protocolo.erro("sala cheia"));
                case EM_ANDAMENTO -> jogador.enviar(Protocolo.erro("partida em andamento"));
                case FECHADA -> jogador.enviar(Protocolo.erro("sala nao encontrada"));
                case OK -> {
                    jogador.setSala(sala);
                    jogador.enviar(Protocolo.ENTROU + " " + sala.getCodigo());

                    for (Jogador outro : sala.jogadores()) {
                        if (outro != jogador) {
                            jogador.enviar(Protocolo.ADVERSARIO_ENTROU + " " + outro.getNome());
                            outro.enviar(Protocolo.ADVERSARIO_ENTROU + " " + jogador.getNome());
                        }
                    }
                    Log.info("[#" + id + "] entrou na sala " + sala.getCodigo());
                }
            }
        }
    }

    // ---------------------------------------------------------------- SAIR

    private void tratarSair() {
        if (!estaIdentificado()) {
            return;
        }
        Sala sala = jogador.getSala();
        if (sala == null) {
            jogador.enviar(Protocolo.erro("voce nao esta em nenhuma sala"));
            return;
        }
        sairDaSala();
        jogador.enviar(Protocolo.SAIU + " " + sala.getCodigo());
    }

    private void sairDaSala() {
        Sala sala = jogador.getSala();
        if (sala == null) {
            return;
        }
        jogador.setSala(null);
        Sala.Efeito efeito;
        synchronized (sala) {
            efeito = salas.sair(sala, jogador);
            for (Jogador outro : sala.jogadores()) {
                outro.enviar(Protocolo.ADVERSARIO_SAIU + " " + jogador.getNome());
                switch (efeito) {
                    case PARTIDA_CANCELADA -> outro.enviar(Protocolo.PARTIDA_CANCELADA);
                    case VITORIA_POR_WO -> outro.enviar(Protocolo.RESULTADO_WO + " " + outro.getNome());
                    default -> { /* sem partida em andamento: só o aviso de saída */ }
                }
            }
        }
        Log.info("[#" + id + "] saiu da sala " + sala.getCodigo()
                + (efeito == Sala.Efeito.VITORIA_POR_WO ? " no meio da partida (adversário vence por W.O.)" : "")
                + " (salas abertas: " + salas.quantidadeSalas() + ")");
    }

    // -------------------------------------------------------------- PRONTO

    private void tratarPronto() {
        if (!estaIdentificado()) {
            return;
        }
        Sala sala = jogador.getSala();
        if (sala == null) {
            jogador.enviar(Protocolo.erro("voce nao esta em nenhuma sala"));
            return;
        }

        synchronized (sala) {
            Sala.ResultadoPronto resultado = sala.marcarPronto(jogador);
            switch (resultado.tipo()) {
                case PARTIDA_EM_ANDAMENTO -> jogador.enviar(Protocolo.erro("partida em andamento"));
                case SALA_INCOMPLETA -> jogador.enviar(Protocolo.erro("aguarde um adversario entrar"));
                case JA_PRONTO -> jogador.enviar(Protocolo.erro("voce ja esta pronto"));
                case AGUARDANDO_ADVERSARIO -> {
                    jogador.enviar(Protocolo.PRONTO_OK);
                    for (Jogador outro : sala.jogadores()) {
                        if (outro != jogador) {
                            outro.enviar(Protocolo.ADVERSARIO_PRONTO + " " + jogador.getNome());
                        }
                    }
                }
                case TODOS_PRONTOS -> {
                    jogador.enviar(Protocolo.PRONTO_OK);
                    sala.transmitir(Protocolo.TEXTO + " " + sala.getTexto());

                    Thread contagem = new Thread(new Contagem(sala, resultado.rodada()),
                            "contagem-" + sala.getCodigo());
                    contagem.setDaemon(true);
                    contagem.start();
                    Log.info("[#" + id + "] todos prontos na sala " + sala.getCodigo()
                            + ": contagem iniciada (rodada " + resultado.rodada() + ")");
                }
            }
        }
    }

    // ----------------------------------------------------------- PROGRESSO

    private void tratarProgresso(String argumento) {
        if (!estaIdentificado()) {
            return;
        }
        Sala sala = jogador.getSala();
        if (sala == null) {
            jogador.enviar(Protocolo.erro("voce nao esta em nenhuma sala"));
            return;
        }
        int n;
        try {
            n = Integer.parseInt(argumento);
        } catch (NumberFormatException e) {
            jogador.enviar(Protocolo.erro("uso: PROGRESSO <numero>"));
            return;
        }

        synchronized (sala) {
            switch (sala.registrarProgresso(jogador, n)) {
                case NAO_ESTA_JOGANDO -> jogador.enviar(Protocolo.erro("a partida nao esta em andamento"));
                case FORA_DO_TEXTO -> jogador.enviar(Protocolo.erro("progresso fora do texto"));
                case IMPOSSIVEL -> jogador.enviar(Protocolo.erro("progresso impossivel"));
                case IGUAL -> { /* nada mudou: não repassa */ }
                case ENCERRADA -> {

                }
                case ACEITO -> {
                    for (Jogador outro : sala.jogadores()) {
                        if (outro != jogador) {
                            outro.enviar(Protocolo.ADVERSARIO_PROGRESSO + " " + jogador.getNome() + " " + n);
                        }
                    }
                }
            }
        }
    }

    // ----------------------------------------------------------------- FIM

    private void tratarFim() {
        if (!estaIdentificado()) {
            return;
        }
        Sala sala = jogador.getSala();
        if (sala == null) {
            jogador.enviar(Protocolo.erro("voce nao esta em nenhuma sala"));
            return;
        }

        synchronized (sala) {
            Sala.ResultadoFim resultado = sala.finalizar(jogador);
            switch (resultado.tipo()) {
                case NAO_ESTA_JOGANDO -> jogador.enviar(Protocolo.erro("a partida nao esta em andamento"));
                case JA_FINALIZADA -> jogador.enviar(Protocolo.erro("partida ja finalizada"));
                case INCOMPLETO -> jogador.enviar(Protocolo.erro("texto incompleto"));
                case IMPOSSIVEL -> jogador.enviar(Protocolo.erro("tempo impossivel"));
                case VENCEU -> {
                    sala.transmitir(Protocolo.RESULTADO + " " + jogador.getNome()
                            + " " + resultado.tempoMs() + " " + resultado.ppm());
                    Log.info("[SALA " + sala.getCodigo() + "] vencedor: " + jogador.getNome()
                            + " em " + resultado.tempoMs() + " ms (" + resultado.ppm() + " ppm)");
                }
            }
        }
    }

    // ------------------------------------------------------------- apoio

    private boolean estaIdentificado() {
        if (jogador.getNome() == null) {
            jogador.enviar(Protocolo.erro("envie NICK <apelido> primeiro"));
            return false;
        }
        return true;
    }

    private boolean jaEstaEmSala() {
        if (jogador.getSala() != null) {
            jogador.enviar(Protocolo.erro("voce ja esta na sala " + jogador.getSala().getCodigo()));
            return true;
        }
        return false;
    }

    private void limparSessao() {
        if (jogador == null) {
            return;
        }
        sairDaSala();
        if (jogador.getNome() != null) {
            apelidos.liberar(jogador.getNome());
        }
    }
}
