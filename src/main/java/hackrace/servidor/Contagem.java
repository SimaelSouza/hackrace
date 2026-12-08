package hackrace.servidor;

import hackrace.protocolo.Protocolo;

public class Contagem implements Runnable {

    private static final int SEGUNDOS = 3;
    private static final long INTERVALO_MS = 1000;

    private final Sala sala;
    private final int rodada;

    public Contagem(Sala sala, int rodada) {
        this.sala = sala;
        this.rodada = rodada;
    }

    @Override
    public void run() {
        try {
            for (int n = SEGUNDOS; n >= 1; n--) {
                if (!sala.transmitirContagem(rodada, Protocolo.CONTAGEM + " " + n)) {
                    return;
                }
                Thread.sleep(INTERVALO_MS);
            }
            if (sala.iniciarPartida(rodada)) {
                Log.info("[SALA " + sala.getCodigo() + "] largada!");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
