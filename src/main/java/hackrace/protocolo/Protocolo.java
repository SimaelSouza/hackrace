package hackrace.protocolo;

public final class Protocolo {

    // ---- Cliente -> Servidor ----
    public static final String NICK = "NICK";
    public static final String CRIAR = "CRIAR";
    public static final String ENTRAR = "ENTRAR";
    public static final String SAIR = "SAIR";
    public static final String PRONTO = "PRONTO";
    public static final String PROGRESSO = "PROGRESSO";
    public static final String FIM = "FIM";
    public static final String PING = "PING";
    public static final String QUIT = "QUIT";

    // ---- Servidor -> Cliente: respostas a comandos ----
    public static final String BANNER = "HACKRACE";
    public static final String BEMVINDO = "BEMVINDO";
    public static final String SALA_CRIADA = "SALA_CRIADA";
    public static final String ENTROU = "ENTROU";
    public static final String SAIU = "SAIU";
    public static final String PRONTO_OK = "PRONTO_OK";
    public static final String PONG = "PONG";
    public static final String ATE_LOGO = "ATE_LOGO";
    public static final String ERRO = "ERRO";

    // ---- Servidor -> Cliente: eventos ----
    public static final String ADVERSARIO_ENTROU = "ADVERSARIO_ENTROU";
    public static final String ADVERSARIO_SAIU = "ADVERSARIO_SAIU";
    public static final String ADVERSARIO_PRONTO = "ADVERSARIO_PRONTO";
    public static final String TEXTO = "TEXTO";
    public static final String CONTAGEM = "CONTAGEM";
    public static final String LARGADA = "LARGADA";
    public static final String ADVERSARIO_PROGRESSO = "ADVERSARIO_PROGRESSO";
    public static final String RESULTADO = "RESULTADO";
    public static final String RESULTADO_WO = "RESULTADO_WO";
    public static final String PARTIDA_CANCELADA = "PARTIDA_CANCELADA";

    public static final String REGEX_APELIDO = "[A-Za-z0-9_]{3,15}";

    private Protocolo() {
    }

    public static String erro(String motivo) {
        return ERRO + " " + motivo;
    }
}
