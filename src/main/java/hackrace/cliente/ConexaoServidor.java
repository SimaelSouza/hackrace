package hackrace.cliente;

import hackrace.protocolo.Config;
import hackrace.protocolo.Mensagem;
import hackrace.protocolo.Protocolo;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public class ConexaoServidor implements AutoCloseable {

    private static final int TIMEOUT_CONEXAO_MS = 5_000;

    private final Socket socket;
    private final BufferedReader entrada;
    private final PrintWriter saida;
    private final OuvinteConexao ouvinte;

    private final ExecutorService envio = Executors.newSingleThreadExecutor(daemon("envio-servidor"));
    private final ScheduledExecutorService batimento =
            Executors.newSingleThreadScheduledExecutor(daemon("ping-servidor"));
    private final Thread escuta;

    private final AtomicBoolean encerrada = new AtomicBoolean(false);

    private volatile long pingEnviadoEm;

    private final String versaoServidor;

    private ConexaoServidor(Socket socket, BufferedReader entrada, PrintWriter saida,
                            String versao, OuvinteConexao ouvinte, long intervaloPingMs) {
        this.socket = socket;
        this.entrada = entrada;
        this.saida = saida;
        this.versaoServidor = versao;
        this.ouvinte = ouvinte;

        this.escuta = new Thread(this::ouvirServidor, "escuta-servidor");
        this.escuta.setDaemon(true);
        this.escuta.start();

        this.batimento.scheduleWithFixedDelay(this::enviarPing,
                intervaloPingMs, intervaloPingMs, TimeUnit.MILLISECONDS);
    }


    public static ConexaoServidor conectar(String host, int porta, OuvinteConexao ouvinte) throws IOException {
        return conectar(host, porta, ouvinte, Config.INTERVALO_PING_MS);
    }

    public static ConexaoServidor conectar(String host, int porta, OuvinteConexao ouvinte,
                                           long intervaloPingMs) throws IOException {
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(host, porta), TIMEOUT_CONEXAO_MS);
            socket.setTcpNoDelay(true);

            BufferedReader entrada = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter saida = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);


            socket.setSoTimeout(TIMEOUT_CONEXAO_MS);
            String banner;
            try {
                banner = entrada.readLine();
            } catch (SocketTimeoutException e) {
                throw new IOException("o servidor não enviou o banner (não parece ser um servidor HackRace)", e);
            }
            if (banner == null || !banner.startsWith(Protocolo.BANNER)) {
                throw new IOException("resposta inesperada: não é um servidor HackRace");
            }
            socket.setSoTimeout(0);

            String versao = banner.length() > Protocolo.BANNER.length()
                    ? banner.substring(Protocolo.BANNER.length()).strip() : "";
            return new ConexaoServidor(socket, entrada, saida, versao, ouvinte, intervaloPingMs);
        } catch (IOException | RuntimeException e) {
            try { socket.close(); } catch (IOException ignorada) { /* já falhou */ }
            throw e instanceof IOException io ? io : new IOException(e);
        }
    }

    public String getVersaoServidor() {
        return versaoServidor;
    }

    public boolean estaConectada() {
        return !encerrada.get();
    }

    //  envio (comandos)

    public void nick(String apelido)      { enviar(Protocolo.NICK + " " + apelido); }
    public void criarSala()               { enviar(Protocolo.CRIAR); }
    public void entrarNaSala(String cod)  { enviar(Protocolo.ENTRAR + " " + cod); }
    public void sairDaSala()              { enviar(Protocolo.SAIR); }
    public void pronto()                  { enviar(Protocolo.PRONTO); }
    public void progresso(int caracteres) { enviar(Protocolo.PROGRESSO + " " + caracteres); }
    public void fim()                     { enviar(Protocolo.FIM); }

    public void enviar(String linha) {
        try {
            envio.execute(() -> {
                saida.println(linha);
                if (saida.checkError()) {
                    encerrar("falha ao enviar para o servidor");
                }
            });
        } catch (RejectedExecutionException e) {
        }
    }

    private void enviarPing() {
        pingEnviadoEm = System.nanoTime();
        enviar(Protocolo.PING);
    }

    // escuta (eventos)

    private void ouvirServidor() {
        String motivo = "o servidor encerrou a conexão";
        try {
            String linha;
            while ((linha = entrada.readLine()) != null) {      // BLOQUEIA aqui esperando o servidor
                try {
                    tratar(linha);
                } catch (RuntimeException e) {
                    System.err.println("Erro ao tratar \"" + linha + "\": " + e);
                }
                if (linha.equals(Protocolo.ATE_LOGO)) {
                    motivo = "desconectado";
                    break;
                }
            }
        } catch (IOException e) {
            motivo = encerrada.get() ? "desconectado" : "conexão perdida: " + e.getMessage();
        }
        encerrar(motivo);
    }

    private void tratar(String linha) {
        Mensagem m = Mensagem.analisar(linha);
        String arg = m.argumento();
        switch (m.comando()) {
            case Protocolo.BEMVINDO -> ouvinte.aoBemVindo(arg);
            case Protocolo.SALA_CRIADA -> ouvinte.aoSalaCriada(arg);
            case Protocolo.ENTROU -> ouvinte.aoEntrarNaSala(arg);
            case Protocolo.SAIU -> ouvinte.aoSairDaSala(arg);
            case Protocolo.ADVERSARIO_ENTROU -> ouvinte.aoAdversarioEntrar(arg);
            case Protocolo.ADVERSARIO_SAIU -> ouvinte.aoAdversarioSair(arg);
            case Protocolo.ADVERSARIO_PRONTO -> ouvinte.aoAdversarioPronto(arg);
            case Protocolo.PRONTO_OK -> ouvinte.aoProntoConfirmado();
            case Protocolo.TEXTO -> ouvinte.aoReceberTexto(arg);
            case Protocolo.CONTAGEM -> numero(arg, linha, ouvinte::aoContagem);
            case Protocolo.LARGADA -> ouvinte.aoLargada();
            case Protocolo.ADVERSARIO_PROGRESSO -> {
                // formato: ADVERSARIO_PROGRESSO <apelido> <n>
                String[] p = arg.split(" ");
                if (p.length == 2 && ehInteiro(p[1])) {
                    ouvinte.aoProgressoAdversario(p[0], Integer.parseInt(p[1]));
                } else {
                    ouvinte.aoLinhaDesconhecida(linha);
                }
            }
            case Protocolo.RESULTADO -> {
                // formato: RESULTADO <vencedor> <tempoMs> <ppm>
                String[] p = arg.split(" ");
                if (p.length == 3 && ehInteiro(p[1]) && ehInteiro(p[2])) {
                    ouvinte.aoResultado(p[0], Long.parseLong(p[1]), Integer.parseInt(p[2]));
                } else {
                    ouvinte.aoLinhaDesconhecida(linha);
                }
            }
            case Protocolo.RESULTADO_WO -> ouvinte.aoResultadoWO(arg);
            case Protocolo.PARTIDA_CANCELADA -> ouvinte.aoPartidaCancelada();
            case Protocolo.ERRO -> ouvinte.aoErro(arg);
            case Protocolo.PONG -> {
                long ms = (System.nanoTime() - pingEnviadoEm) / 1_000_000;
                ouvinte.aoLatencia(ms);
            }
            case Protocolo.ATE_LOGO -> { /* tratado em ouvirServidor: fecha a conexão */ }
            default -> ouvinte.aoLinhaDesconhecida(linha);
        }
    }

    private void numero(String arg, String linha, java.util.function.IntConsumer acao) {
        if (ehInteiro(arg)) {
            acao.accept(Integer.parseInt(arg));
        } else {
            ouvinte.aoLinhaDesconhecida(linha);
        }
    }

    private static boolean ehInteiro(String s) {
        // Servidor é "de confiança" aqui, mas o cliente também não deve quebrar com lixo na rede.
        return s.length() > 0 && s.length() <= 9 && s.chars().allMatch(Character::isDigit);
    }

    // ------------------------------------------------------------------ encerramento

   @Override
    public void close() {
        if (encerrada.get()) {
            return;
        }
        try {
            envio.execute(() -> saida.println(Protocolo.QUIT));
            envio.shutdown();                                 // termina o que está na fila (inclui o QUIT)
            envio.awaitTermination(500, TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException | InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        encerrar("desconectado");
    }

    private void encerrar(String motivo) {
        if (!encerrada.compareAndSet(false, true)) {
            return;
        }
        batimento.shutdownNow();
        envio.shutdown();
        try {
            socket.close();    // também destrava a thread de escuta, que estaria presa no readLine()
        } catch (IOException ignorada) {

        }
        ouvinte.aoDesconectar(motivo);
    }

    private static java.util.concurrent.ThreadFactory daemon(String nome) {
        return r -> {
            Thread t = new Thread(r, nome);
            t.setDaemon(true);
            return t;
        };
    }
}
