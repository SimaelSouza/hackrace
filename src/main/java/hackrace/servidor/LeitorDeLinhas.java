package hackrace.servidor;

import java.io.BufferedReader;
import java.io.IOException;

public class LeitorDeLinhas {

    public static class LinhaLongaException extends IOException {
        private static final long serialVersionUID = 1L; // exceções são Serializable em Java

        public LinhaLongaException(int maximo) {
            super("linha com mais de " + maximo + " caracteres");
        }
    }

    private final BufferedReader entrada;
    private final int maximo;

    public LeitorDeLinhas(BufferedReader entrada, int maximo) {
        this.entrada = entrada;
        this.maximo = maximo;
    }

    public String lerLinha() throws IOException {
        StringBuilder linha = new StringBuilder();
        int c;
        while ((c = entrada.read()) != -1) {
            if (c == '\n') {
                return linha.toString();
            }
            if (c == '\r') {
                continue;
            }
            if (linha.length() >= maximo) {
                throw new LinhaLongaException(maximo);
            }
            linha.append((char) c);
        }
        // Conexão fechada no meio de uma linha: devolve o que chegou (como o readLine faz).
        return linha.length() > 0 ? linha.toString() : null;
    }
}
