package hackrace.protocolo;

import java.util.Locale;

public record Mensagem(String comando, String argumento) {

    public static Mensagem analisar(String linha) {
        String limpa = linha.strip();
        int espaco = limpa.indexOf(' ');
        if (espaco < 0) {
            return new Mensagem(limpa.toUpperCase(Locale.ROOT), "");
        }
        String comando = limpa.substring(0, espaco).toUpperCase(Locale.ROOT);
        String argumento = limpa.substring(espaco + 1).strip();
        return new Mensagem(comando, argumento);
    }
}
