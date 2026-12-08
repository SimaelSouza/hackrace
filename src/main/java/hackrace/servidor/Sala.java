package hackrace.servidor;

import hackrace.protocolo.Protocolo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Sala {

    public enum Estado { AGUARDANDO, CONTAGEM, JOGANDO, FINALIZADA }

    public enum ResultadoEntrada { OK, CHEIA, EM_ANDAMENTO, FECHADA }

   public enum Efeito { NENHUM, SALA_VAZIA, PARTIDA_CANCELADA, VITORIA_POR_WO }

    public enum TipoPronto { PARTIDA_EM_ANDAMENTO, SALA_INCOMPLETA, JA_PRONTO, AGUARDANDO_ADVERSARIO, TODOS_PRONTOS }

    public record ResultadoPronto(TipoPronto tipo, int rodada) {
    }

    public enum TipoProgresso { ACEITO, IGUAL, ENCERRADA, NAO_ESTA_JOGANDO, FORA_DO_TEXTO, IMPOSSIVEL }

    public enum TipoFim { VENCEU, JA_FINALIZADA, NAO_ESTA_JOGANDO, INCOMPLETO, IMPOSSIVEL }

    public record ResultadoFim(TipoFim tipo, long tempoMs, int ppm) {
    }

    public static final int CAPACIDADE = 2;

   public static final int VELOCIDADE_MAXIMA_CPS = 30;

    // Pequena folga no começo da corrida, para não rejeitar um jogador legítimo.
    public static final int FOLGA_PROGRESSO = 5;

    private final String codigo;
    private final List<Jogador> jogadores = new ArrayList<>();
    private final Set<Jogador> prontos = new HashSet<>();
    private final Map<Jogador, Integer> progresso = new HashMap<>();
    private Estado estado = Estado.AGUARDANDO;

    private boolean fechada = false;

    private String texto;


    private int rodada = 0;

    private long inicioNanos;

    public Sala(String codigo, Jogador criador) {
        this.codigo = codigo;
        this.jogadores.add(criador);
    }

    public String getCodigo() {
        return codigo;
    }

    public synchronized Estado getEstado() {
        return estado;
    }

    public synchronized String getTexto() {
        return texto;
    }

    public synchronized long getInicioNanos() {
        return inicioNanos;
    }

    public synchronized ResultadoEntrada entrar(Jogador jogador) {
        if (fechada) {
            return ResultadoEntrada.FECHADA;
        }
        if (estado != Estado.AGUARDANDO) {
            return ResultadoEntrada.EM_ANDAMENTO;
        }
        if (jogadores.size() >= CAPACIDADE) {
            return ResultadoEntrada.CHEIA;
        }
        jogadores.add(jogador);
        return ResultadoEntrada.OK;
    }

    public synchronized Efeito remover(Jogador jogador) {
        jogadores.remove(jogador);
        prontos.clear(); // quem sobrou precisa apertar PRONTO de novo
        progresso.clear();
        if (jogadores.isEmpty()) {
            fechada = true;
            return Efeito.SALA_VAZIA;
        }
        Estado anterior = estado;
        estado = Estado.AGUARDANDO;
        texto = null;
        return switch (anterior) {
            case CONTAGEM -> Efeito.PARTIDA_CANCELADA;
            case JOGANDO -> Efeito.VITORIA_POR_WO;
            default -> Efeito.NENHUM;
        };
    }

    public synchronized ResultadoPronto marcarPronto(Jogador jogador) {
        if (estado == Estado.FINALIZADA) {
            estado = Estado.AGUARDANDO;
            texto = null;
            prontos.clear();
            progresso.clear();
        }
        if (estado != Estado.AGUARDANDO) {
            return new ResultadoPronto(TipoPronto.PARTIDA_EM_ANDAMENTO, 0);
        }
        if (jogadores.size() < CAPACIDADE) {
            return new ResultadoPronto(TipoPronto.SALA_INCOMPLETA, 0);
        }
        if (!prontos.add(jogador)) {
            return new ResultadoPronto(TipoPronto.JA_PRONTO, 0);
        }
        if (prontos.size() < CAPACIDADE) {
            return new ResultadoPronto(TipoPronto.AGUARDANDO_ADVERSARIO, 0);
        }
        estado = Estado.CONTAGEM;
        texto = BancoDeTextos.sortear();
        rodada++;
        return new ResultadoPronto(TipoPronto.TODOS_PRONTOS, rodada);
    }

    public synchronized void transmitir(String linha) {
        for (Jogador j : jogadores) {
            j.enviar(linha);
        }
    }

    public synchronized boolean transmitirContagem(int minhaRodada, String linha) {
        if (estado != Estado.CONTAGEM || rodada != minhaRodada) {
            return false;
        }
        transmitir(linha);
        return true;
    }

    public synchronized boolean iniciarPartida(int minhaRodada) {
        if (estado != Estado.CONTAGEM || rodada != minhaRodada) {
            return false;
        }
        estado = Estado.JOGANDO;
        progresso.clear();
        for (Jogador j : jogadores) {
            progresso.put(j, 0);
        }
        inicioNanos = System.nanoTime();
        transmitir(Protocolo.LARGADA);
        return true;
    }

    public synchronized TipoProgresso registrarProgresso(Jogador jogador, int n) {
        if (estado == Estado.FINALIZADA) {
            return TipoProgresso.ENCERRADA;
        }
        if (estado != Estado.JOGANDO) {
            return TipoProgresso.NAO_ESTA_JOGANDO;
        }
        if (n < 0 || n > texto.length()) {
            return TipoProgresso.FORA_DO_TEXTO;
        }
        double segundos = (System.nanoTime() - inicioNanos) / 1e9;
        if (n > segundos * VELOCIDADE_MAXIMA_CPS + FOLGA_PROGRESSO) {
            return TipoProgresso.IMPOSSIVEL;
        }
        if (progresso.getOrDefault(jogador, 0) == n) {
            return TipoProgresso.IGUAL;
        }
        progresso.put(jogador, n);
        return TipoProgresso.ACEITO;
    }

    public synchronized ResultadoFim finalizar(Jogador jogador) {
        if (estado == Estado.FINALIZADA) {
            return new ResultadoFim(TipoFim.JA_FINALIZADA, 0, 0);
        }
        if (estado != Estado.JOGANDO) {
            return new ResultadoFim(TipoFim.NAO_ESTA_JOGANDO, 0, 0);
        }
        int total = texto.length();
        if (progresso.getOrDefault(jogador, 0) < total) {
            return new ResultadoFim(TipoFim.INCOMPLETO, 0, 0);
        }
        long nanos = System.nanoTime() - inicioNanos;
        double segundos = nanos / 1e9;
        if (segundos * VELOCIDADE_MAXIMA_CPS < total) {
            return new ResultadoFim(TipoFim.IMPOSSIVEL, 0, 0);
        }
        estado = Estado.FINALIZADA;
        // Convenção de PPM: 1 "palavra" = 5 caracteres.
        int ppm = (int) Math.round((total / 5.0) / (segundos / 60.0));
        return new ResultadoFim(TipoFim.VENCEU, nanos / 1_000_000, ppm);
    }

    public synchronized List<Jogador> jogadores() {
        return new ArrayList<>(jogadores);
    }
}
