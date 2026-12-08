package hackrace.cliente.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

final class TelaLobby extends TelaBase {

    private final VBox caixa = new VBox(12);
    private final Label mensagem = Ui.rotulo("", "terminal-fraco");

    TelaLobby(HackRaceApp app) {
        super(app);
        desenhar();
    }

    @Override
    Parent conteudo() {
        caixa.setAlignment(Pos.CENTER_LEFT);
        caixa.setMaxWidth(460);
        caixa.setPadding(new Insets(30));
        VBox centro = new VBox(caixa);
        centro.setAlignment(Pos.CENTER);
        return centro;
    }

    private void desenhar() {
        caixa.getChildren().clear();
        caixa.getChildren().add(Ui.rotulo("LOBBY", "titulo"));
        caixa.getChildren().add(Ui.rotulo("> olá, " + sessao.apelido + "_", "terminal"));

        if (sessao.codigoSala == null) {
            desenharForaDeSala();
        } else {
            desenharDentroDaSala();
        }
        caixa.getChildren().add(mensagem);
    }

    private void desenharForaDeSala() {
        TextField codigo = Ui.campo("", "código da sala (4 letras)");
        Runnable entrar = () -> {
            String c = codigo.getText().strip().toUpperCase();
            if (c.isEmpty()) {
                mensagem.setText("> digite o código da sala");
            } else {
                sessao.conexao.entrarNaSala(c);
            }
        };
        codigo.setOnAction(e -> entrar.run());
        caixa.getChildren().addAll(
                Ui.botao("CRIAR SALA", () -> sessao.conexao.criarSala()),
                Ui.rotulo("ou entre numa sala existente:", "terminal-fraco"),
                codigo,
                Ui.botao("ENTRAR", entrar));
    }

    private void desenharDentroDaSala() {
        caixa.getChildren().add(Ui.rotulo("SALA  " + sessao.codigoSala, "codigo-sala"));
        caixa.getChildren().add(Ui.rotulo(
                sessao.codigoSala != null && sessao.adversario == null
                        ? "> passe este código ao adversário e aguarde..."
                        : "> adversário: " + sessao.adversario
                                + (sessao.adversarioPronto ? "  [PRONTO]" : "  [aguardando]"),
                "terminal"));

        Button pronto = Ui.botao(sessao.euPronto ? "PRONTO - aguardando adversário..." : "ESTOU PRONTO",
                () -> {
                    sessao.conexao.pronto();
                    mensagem.setText("> enviado, aguardando confirmação...");
                });
        pronto.setDisable(sessao.adversario == null || sessao.euPronto);
        caixa.getChildren().addAll(pronto, Ui.botao("SAIR DA SALA", () -> sessao.conexao.sairDaSala()));
    }

    // ------------------------------------------------------------------ eventos do servidor

    @Override
    public void aoSalaCriada(String codigo) {
        sessao.sairDaSala();
        sessao.codigoSala = codigo;
        desenhar();
    }

    @Override
    public void aoEntrarNaSala(String codigo) {
        sessao.sairDaSala();
        sessao.codigoSala = codigo;
        desenhar();
    }

    @Override
    public void aoSairDaSala(String codigo) {
        sessao.sairDaSala();
        desenhar();
    }

    @Override
    public void aoAdversarioEntrar(String apelido) {
        sessao.adversario = apelido;
        desenhar();
    }

    @Override
    public void aoAdversarioSair(String apelido) {
        sessao.adversario = null;
        sessao.adversarioPronto = false;
        sessao.euPronto = false;
        desenhar();
    }

    @Override
    public void aoAdversarioPronto(String apelido) {
        sessao.adversarioPronto = true;
        desenhar();
    }

    @Override
    public void aoProntoConfirmado() {
        sessao.euPronto = true;
        mensagem.setText("");
        desenhar();
    }

    @Override
    public void aoReceberTexto(String texto) {
        sessao.euPronto = false;
        sessao.adversarioPronto = false;
        app.mostrar(new TelaCorrida(app, texto));
    }

    @Override
    public void aoErro(String motivo) {
        mensagem.setText("> servidor: " + motivo);
    }
}
