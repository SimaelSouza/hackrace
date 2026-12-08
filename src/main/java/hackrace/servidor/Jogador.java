package hackrace.servidor;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

public class Jogador {

    // Marcador "acabou": comparado por IDENTIDADE (==), então nenhuma linha real o confunde.
    private static final String SENTINELA = new String("<<fim-da-fila>>");

    private final int id;
    private final Socket socket;
    private final PrintWriter saida;
    private final BlockingQueue<String> fila = new LinkedBlockingQueue<>(Limites.FILA_ENVIO);
    private final AtomicBoolean derrubado = new AtomicBoolean(false);
    private Thread escritor;

    // 'volatile': o apelido é escrito pela thread do dono e LIDO por outras threads
    // (ao montar avisos). volatile garante que a leitura enxerga o valor mais recente.
    private volatile String nome;

    private Sala sala;

    public Jogador(int id, Socket socket, PrintWriter saida) {
        this.id = id;
        this.socket = socket;
        this.saida = saida;
    }

    public void iniciarEscritor() {
        escritor = new Thread(this::escrever, "escritor-" + id);
        escritor.setDaemon(true);
        escritor.start();
    }

    private void escrever() {
        try {
            while (true) {
                String linha = fila.take();
                if (linha == SENTINELA) {
                    return;
                }
                saida.println(linha); // autoflush: a linha sai na hora pela rede
                if (saida.checkError()) { // PrintWriter não lança IOException; avisa por aqui
                    derrubar("falha ao escrever no socket");
                    return;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public void enviar(String linha) {
        if (derrubado.get()) {
            return;
        }
        if (!fila.offer(linha)) {
            derrubar("fila de envio cheia (cliente lento)");
        }
    }

    public void encerrar() {
        if (!derrubado.get() && !fila.offer(SENTINELA)) {
            derrubar("fila de envio cheia ao encerrar");
        }
    }

    public void aguardarEscritor(long milissegundos) {
        try {
            if (escritor != null) {
                escritor.join(milissegundos);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public void derrubar(String motivo) {
        if (!derrubado.compareAndSet(false, true)) {
            return;
        }
        Log.erro("[#" + id + "] derrubando cliente: " + motivo);
        try {
            socket.close();
        } catch (IOException ignorada) {
            // já estava fechado
        }
        if (escritor != null) {
            escritor.interrupt();
        }
    }

    public int getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public Sala getSala() {
        return sala;
    }

    public void setSala(Sala sala) {
        this.sala = sala;
    }
}
