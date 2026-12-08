package hackrace.servidor;

public final class Limites {

    public static final int TIMEOUT_OCIOSO_MS = Integer.getInteger("hackrace.timeoutOciosoMs", 60_000);

    public static final int MAX_CLIENTES = Integer.getInteger("hackrace.maxClientes", 200);

    public static final int MAX_LINHA = 128;

    /** Balde de mensagens: aceita uma rajada de até 60 mensagens... */
    public static final int LIMITE_RAFAGA = Integer.getInteger("hackrace.limiteRafaga", 60);

    public static final int LIMITE_MSG_POR_SEGUNDO = Integer.getInteger("hackrace.limiteMsgPorSegundo", 40);

    public static final int FILA_ENVIO = Integer.getInteger("hackrace.filaEnvio", 256);

    private Limites() {
    }
}
