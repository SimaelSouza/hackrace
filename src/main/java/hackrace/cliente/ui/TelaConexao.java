package hackrace.cliente.ui;

import hackrace.cliente.ConexaoServidor;
import hackrace.protocolo.Config;
import hackrace.protocolo.Protocolo;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.io.IOException;

final class TelaConexao extends TelaBase {

    private final TextField host = Ui.campo("localhost", "endereço do servidor");
    private final TextField porta = Ui.campo(String.valueOf(Config.PORTA_PADRAO), "porta");
    private final TextField apelido = Ui.campo("", "apelido (3 a 15: letras, números, _)");
    private final Label status = Ui.rotulo("", "terminal-fraco");
    private final Button conectar = Ui.botao("CONECTAR", this::conectar);

    TelaConexao(HackRaceApp app, String aviso) {
        super(app);
        if (aviso != null) {
            status.setText("> " + aviso);
        }
        apelido.setOnAction(e -> conectar());
    }

    @Override
    Parent conteudo() {
        Label titulo = Ui.rotulo("HACKRACE", "titulo");
        Label sub = Ui.rotulo("> corrida de digitação em rede_", "terminal");
        VBox caixa = new VBox(12, titulo, sub,
                Ui.rotulo("servidor", "terminal-fraco"), host,
                Ui.rotulo("porta", "terminal-fraco"), porta,
                Ui.rotulo("apelido", "terminal-fraco"), apelido,
                conectar, status);
        caixa.setAlignment(Pos.CENTER_LEFT);
        caixa.setMaxWidth(420);
        caixa.setPadding(new Insets(30));
        VBox centro = new VBox(caixa);
        centro.setAlignment(Pos.CENTER);
        return centro;
    }

    private void conectar() {
        String nome = apelido.getText().strip();
        if (!nome.matches(Protocolo.REGEX_APELIDO)) {
            status.setText("> apelido inválido: use 3 a 15 letras, números ou _");
            return;
        }

        ConexaoServidor existente = sessao.conexao;
        if (existente != null && existente.estaConectada()) {
            status.setText("> enviando apelido...");
            existente.nick(nome);
            return;
        }
        int numeroPorta;
        try {
            numeroPorta = Integer.parseInt(porta.getText().strip());
            if (numeroPorta < 1 || numeroPorta > 65535) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            status.setText("> porta inválida (1 a 65535)");
            return;
        }
        String endereco = host.getText().strip();
        if (endereco.isEmpty()) {
            status.setText("> informe o endereço do servidor");
            return;
        }

        conectar.setDisable(true);
        status.setText("> conectando a " + endereco + ":" + numeroPorta + "...");
        sessao.host = endereco;
        sessao.porta = numeroPorta;


        Thread fundo = new Thread(() -> {
            try {
                ConexaoServidor c = ConexaoServidor.conectar(endereco, numeroPorta, app.novoOuvinte());
                sessao.conexao = c;
                c.nick(nome);                   // a resposta (BEMVINDO ou ERRO) chega em aoBemVindo/aoErro
            } catch (IOException e) {
                javafx.application.Platform.runLater(() -> {
                    status.setText("> falha ao conectar: " + e.getMessage());
                    conectar.setDisable(false);
                });
            }
        }, "conectando");
        fundo.setDaemon(true);
        fundo.start();
    }

    @Override
    public void aoBemVindo(String nome) {
        sessao.apelido = nome;
        app.mostrar(new TelaLobby(app));
    }

    @Override
    public void aoErro(String motivo) {
        status.setText("> servidor: " + motivo);
        conectar.setDisable(false);
    }

    @Override
    public void aoDesconectar(String motivo) {
        if (sessao.conexao == null) {
            return;     // eco do close() feito por voltarParaConexao: não apagar o aviso já mostrado
        }
        sessao.limparTudo();
        status.setText("> desconectado: " + motivo);
        conectar.setDisable(false);
    }
}
