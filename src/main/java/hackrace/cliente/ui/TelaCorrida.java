package hackrace.cliente.ui;

import hackrace.cliente.ProgressoDigitacao;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

final class TelaCorrida extends TelaBase {

    private final ProgressoDigitacao logica;
    private final Label contagem = Ui.rotulo("PREPARE-SE", "contagem");
    private final Text certo = new Text();
    private final Text errado = new Text();
    private final Text resto;
    private final ProgressBar minhaBarra = new ProgressBar(0);
    private final ProgressBar barraAdversario = new ProgressBar(0);
    private final Label rotuloAdversario;
    private final TextField entrada = Ui.campo("", "aguarde a largada...");
    private final Label aviso = Ui.rotulo("", "terminal-fraco");

    private int ultimoEnviado = 0;
    private boolean terminou = false;

    TelaCorrida(HackRaceApp app, String texto) {
        super(app);
        this.logica = new ProgressoDigitacao(texto);
        this.resto = new Text(texto);
        this.rotuloAdversario = Ui.rotulo("> " + sessao.adversario, "terminal");

        certo.getStyleClass().add("txt-certo");
        errado.getStyleClass().add("txt-erro");
        resto.getStyleClass().add("txt-resto");
        minhaBarra.getStyleClass().add("barra");
        barraAdversario.getStyleClass().addAll("barra", "barra-adversario");
        minhaBarra.setMaxWidth(Double.MAX_VALUE);
        barraAdversario.setMaxWidth(Double.MAX_VALUE);

        entrada.setDisable(true);
        // Anti-colar: só aceita mudanças de UM caractere por vez. Colar o texto inteiro seria
        // trapaça (e o servidor também recusaria: mais de 30 caracteres por segundo).
        entrada.setTextFormatter(new TextFormatter<String>(change ->
                change.isContentChange() && change.getText().length() > 1 ? null : change));
        entrada.textProperty().addListener((obs, antigo, novo) -> aoDigitar(novo));
    }

    @Override
    Parent conteudo() {
        TextFlow texto = new TextFlow(certo, errado, resto);
        texto.getStyleClass().add("texto-corrida");
        VBox caixa = new VBox(14,
                contagem,
                texto,
                entrada,
                Ui.rotulo("> " + sessao.apelido + " (você)", "terminal"), minhaBarra,
                rotuloAdversario, barraAdversario,
                aviso);
        caixa.setAlignment(Pos.TOP_LEFT);
        caixa.setPadding(new Insets(30));
        return caixa;
    }

    private void aoDigitar(String digitado) {
        if (terminou) {
            return;
        }
        ProgressoDigitacao.Estado e = logica.avaliar(digitado);

        String t = logica.getTexto();
        int fimErrado = Math.min(t.length(), e.acertos() + e.errados());
        certo.setText(t.substring(0, e.acertos()));
        errado.setText(t.substring(e.acertos(), fimErrado));
        resto.setText(t.substring(fimErrado));
        entrada.getStyleClass().remove("campo-erro");
        if (e.temErro()) {
            entrada.getStyleClass().add("campo-erro");
        }
        minhaBarra.setProgress(logica.fracao(e.acertos()));

        if (e.acertos() != ultimoEnviado) {
            ultimoEnviado = e.acertos();
            sessao.conexao.progresso(e.acertos());
        }
        if (e.completo()) {
            terminou = true;
            entrada.setDisable(true);
            sessao.conexao.fim();      // o servidor confere e responde RESULTADO
            aviso.setText("> texto completo! aguardando o servidor...");
        }
    }

    // ------------------------------------------------------------------ eventos do servidor

    @Override
    public void aoContagem(int numero) {
        contagem.setText(String.valueOf(numero));
    }

    @Override
    public void aoLargada() {
        contagem.setText("VALENDO!");
        entrada.setDisable(false);
        entrada.setPromptText("digite o texto acima");
        entrada.requestFocus();
    }

    @Override
    public void aoProgressoAdversario(String apelido, int caracteres) {
        barraAdversario.setProgress(logica.fracao(caracteres));
    }

    @Override
    public void aoAdversarioSair(String apelido) {
        sessao.adversario = null;
        sessao.adversarioPronto = false;
        aviso.setText("> " + apelido + " saiu da sala");
    }

    @Override
    public void aoResultado(String vencedor, long tempoMs, int ppm) {
        app.mostrar(new TelaResultado(app, vencedor, tempoMs, ppm, false));
    }

    @Override
    public void aoResultadoWO(String vencedor) {
        app.mostrar(new TelaResultado(app, vencedor, 0, 0, true));
    }

    @Override
    public void aoPartidaCancelada() {
        app.mostrar(new TelaLobby(app));
    }

    @Override
    public void aoErro(String motivo) {
        aviso.setText("> servidor: " + motivo);
    }
}
