package hackrace.cliente.ui;

import hackrace.cliente.OuvinteConexao;
import javafx.application.Platform;

import java.util.function.LongConsumer;
import java.util.function.Supplier;

final class OuvinteNaThreadFx implements OuvinteConexao {

    private final Supplier<OuvinteConexao> alvo;
    private final LongConsumer aoMedirLatencia;

    OuvinteNaThreadFx(Supplier<OuvinteConexao> alvo, LongConsumer aoMedirLatencia) {
        this.alvo = alvo;
        this.aoMedirLatencia = aoMedirLatencia;
    }

    private void naInterface(java.util.function.Consumer<OuvinteConexao> acao) {
        Platform.runLater(() -> {
            OuvinteConexao tela = alvo.get();
            if (tela != null) {
                acao.accept(tela);
            }
        });
    }

    @Override public void aoBemVindo(String apelido) { naInterface(t -> t.aoBemVindo(apelido)); }
    @Override public void aoSalaCriada(String codigo) { naInterface(t -> t.aoSalaCriada(codigo)); }
    @Override public void aoEntrarNaSala(String codigo) { naInterface(t -> t.aoEntrarNaSala(codigo)); }
    @Override public void aoSairDaSala(String codigo) { naInterface(t -> t.aoSairDaSala(codigo)); }
    @Override public void aoAdversarioEntrar(String apelido) { naInterface(t -> t.aoAdversarioEntrar(apelido)); }
    @Override public void aoAdversarioSair(String apelido) { naInterface(t -> t.aoAdversarioSair(apelido)); }
    @Override public void aoAdversarioPronto(String apelido) { naInterface(t -> t.aoAdversarioPronto(apelido)); }
    @Override public void aoProntoConfirmado() { naInterface(OuvinteConexao::aoProntoConfirmado); }
    @Override public void aoReceberTexto(String texto) { naInterface(t -> t.aoReceberTexto(texto)); }
    @Override public void aoContagem(int numero) { naInterface(t -> t.aoContagem(numero)); }
    @Override public void aoLargada() { naInterface(OuvinteConexao::aoLargada); }
    @Override public void aoProgressoAdversario(String apelido, int caracteres) {
        naInterface(t -> t.aoProgressoAdversario(apelido, caracteres));
    }
    @Override public void aoResultado(String vencedor, long tempoMs, int ppm) {
        naInterface(t -> t.aoResultado(vencedor, tempoMs, ppm));
    }
    @Override public void aoResultadoWO(String vencedor) { naInterface(t -> t.aoResultadoWO(vencedor)); }
    @Override public void aoPartidaCancelada() { naInterface(OuvinteConexao::aoPartidaCancelada); }
    @Override public void aoErro(String motivo) { naInterface(t -> t.aoErro(motivo)); }
    @Override public void aoLinhaDesconhecida(String linha) { naInterface(t -> t.aoLinhaDesconhecida(linha)); }
    @Override public void aoDesconectar(String motivo) { naInterface(t -> t.aoDesconectar(motivo)); }

    @Override public void aoLatencia(long ms) {
        Platform.runLater(() -> aoMedirLatencia.accept(ms));
    }
}
