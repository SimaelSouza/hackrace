package hackrace.servidor;

public class LimiteDeTaxa {

    private final double capacidade;
    private final double fichasPorNano;
    private double fichas;
    private long ultimaAtualizacao;

    public LimiteDeTaxa(int rajada, int porSegundo) {
        this.capacidade = rajada;
        this.fichasPorNano = porSegundo / 1e9;
        this.fichas = rajada;
        this.ultimaAtualizacao = System.nanoTime();
    }

    public boolean permitir() {
        long agora = System.nanoTime();
        fichas = Math.min(capacidade, fichas + (agora - ultimaAtualizacao) * fichasPorNano);
        ultimaAtualizacao = agora;
        if (fichas >= 1) {
            fichas -= 1;
            return true;
        }
        return false;
    }
}
