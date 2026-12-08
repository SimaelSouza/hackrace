package hackrace.servidor;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class GerenciadorSalas {

    // Sem I, O, 0 e 1 para o código não ser confundido ao ser ditado em voz alta.
    private static final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int TAMANHO_CODIGO = 4;

    private final Map<String, Sala> salas = new ConcurrentHashMap<>();

    public Sala criar(Jogador criador) {
        while (true) {
            String codigo = gerarCodigo();
            Sala nova = new Sala(codigo, criador);
            // putIfAbsent é atômico: só insere se o código ainda não existe.
            // Se outra thread gerou o mesmo código no mesmo instante, tentamos outro.
            if (salas.putIfAbsent(codigo, nova) == null) {
                return nova;
            }
        }
    }

    public Sala buscar(String codigo) {
        return salas.get(codigo.toUpperCase(Locale.ROOT));
    }

    public Sala.Efeito sair(Sala sala, Jogador jogador) {
        Sala.Efeito efeito = sala.remover(jogador);
        if (efeito == Sala.Efeito.SALA_VAZIA) {
            // remove(chave, valor) só remove se ainda for ESTA sala (segurança extra).
            salas.remove(sala.getCodigo(), sala);
        }
        return efeito;
    }

    public int quantidadeSalas() {
        return salas.size();
    }

    private static String gerarCodigo() {
        StringBuilder sb = new StringBuilder(TAMANHO_CODIGO);
        for (int i = 0; i < TAMANHO_CODIGO; i++) {
            sb.append(ALFABETO.charAt(ThreadLocalRandom.current().nextInt(ALFABETO.length())));
        }
        return sb.toString();
    }
}
