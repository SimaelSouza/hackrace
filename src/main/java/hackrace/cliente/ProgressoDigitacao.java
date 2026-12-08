package hackrace.cliente;

public final class ProgressoDigitacao {

    public record Estado(int acertos, int errados, boolean completo) {
        public boolean temErro() {
            return errados > 0;
        }
    }

    private final String texto;

    public ProgressoDigitacao(String texto) {
        this.texto = texto;
    }

    public String getTexto() {
        return texto;
    }

    public Estado avaliar(String digitado) {
        int max = Math.min(digitado.length(), texto.length());
        int acertos = 0;
        while (acertos < max && digitado.charAt(acertos) == texto.charAt(acertos)) {
            acertos++;
        }
        // Tudo que foi digitado depois do primeiro erro conta como errado (limitado ao texto).
        int errados = digitado.length() - acertos;
        boolean completo = acertos == texto.length() && digitado.length() == texto.length();
        return new Estado(acertos, errados, completo);
    }

    public double fracao(int caracteres) {
        return texto.isEmpty() ? 0 : Math.min(1.0, (double) caracteres / texto.length());
    }
}
