package hackrace.cliente.ui;

import hackrace.cliente.ConexaoServidor;
import hackrace.cliente.OuvinteConexao;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

import java.util.Objects;

public class HackRaceApp extends Application {

    private final Sessao sessao = new Sessao();
    private final BorderPane raiz = new BorderPane();
    private final Label rodape = new Label();
    private TelaBase telaAtual;

    Sessao sessao() {
        return sessao;
    }

    TelaBase telaAtual() {
        return telaAtual;
    }

    @Override
    public void start(Stage palco) {
        rodape.getStyleClass().add("rodape");
        BorderPane.setMargin(rodape, new Insets(6, 14, 8, 14));
        raiz.getStyleClass().add("raiz");
        raiz.setBottom(rodape);

        Scene cena = new Scene(raiz, 820, 560);
        cena.getStylesheets().add(
                Objects.requireNonNull(getClass().getResource("/css/hacker.css")).toExternalForm());

        palco.setTitle("HackRace");
        palco.setMinWidth(700);
        palco.setMinHeight(480);
        palco.setScene(cena);
        palco.show();

        voltarParaConexao(null);
    }

    @Override
    public void stop() {
        ConexaoServidor c = sessao.conexao;
        if (c != null) {
            c.close();
        }
    }

    OuvinteConexao novoOuvinte() {
        return new OuvinteNaThreadFx(this::telaAtual, this::mostrarLatencia);
    }

    void mostrar(TelaBase tela) {
        telaAtual = tela;                       // a partir daqui, os eventos do servidor vão para 'tela'
        raiz.setCenter(tela.conteudo());
        atualizarRodape(null);
    }

    void voltarParaConexao(String aviso) {
        ConexaoServidor c = sessao.conexao;
        sessao.limparTudo();
        if (c != null) {
            c.close();
        }
        mostrar(new TelaConexao(this, aviso));
        rodape.setText("> desconectado");
    }

    private void mostrarLatencia(long ms) {
        atualizarRodape(ms);
    }

    private void atualizarRodape(Long ms) {
        if (sessao.conexao == null) {
            return;
        }
        String base = "> conectado a " + sessao.host + ":" + sessao.porta
                + (sessao.apelido != null ? " como " + sessao.apelido : "");
        rodape.setText(ms == null ? base : base + " | latência " + ms + " ms");
    }
}
