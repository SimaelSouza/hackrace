package hackrace.cliente.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

final class TelaResultado extends TelaBase {

    private final String vencedor;
    private final long tempoMs;
    private final int ppm;
    private final boolean porWO;
    private final Label avisoAdversario = Ui.rotulo("", "terminal-fraco");
    private final Button revanche;

    TelaResultado(HackRaceApp app, String vencedor, long tempoMs, int ppm, boolean porWO) {
        super(app);
        this.vencedor = vencedor;
        this.tempoMs = tempoMs;
        this.ppm = ppm;
        this.porWO = porWO;
        this.revanche = Ui.botao("REVANCHE", this::pedirRevanche);
        revanche.setDisable(sessao.adversario == null);
    }

    @Override
    Parent conteudo() {
        boolean euVenci = vencedor.equals(sessao.apelido);
        Label titulo = Ui.rotulo(euVenci ? "VOCÊ VENCEU" : "VOCÊ PERDEU",
                euVenci ? "titulo" : "titulo-derrota");

        VBox caixa = new VBox(12, titulo);
        if (porWO) {
            caixa.getChildren().add(Ui.rotulo("> vitória por W.O.: o adversário saiu da partida", "terminal"));
        } else {
            caixa.getChildren().addAll(
                    Ui.rotulo("> vencedor: " + vencedor, "terminal"),
                    Ui.rotulo("> tempo: " + Ui.segundos(tempoMs) + "  (medido pelo servidor)", "terminal"),
                    Ui.rotulo("> velocidade: " + ppm + " PPM", "terminal"));
        }
        caixa.getChildren().addAll(revanche, Ui.botao("SAIR DA SALA", this::sair), avisoAdversario);
        caixa.setAlignment(Pos.CENTER_LEFT);
        caixa.setMaxWidth(480);
        caixa.setPadding(new Insets(30));
        VBox centro = new VBox(caixa);
        centro.setAlignment(Pos.CENTER);
        return centro;
    }

    private void pedirRevanche() {
        // Mesmo comando da primeira partida: depois de FINALIZADA, o PRONTO reinicia a sala.
        sessao.euPronto = false;
        sessao.adversarioPronto = false;
        sessao.conexao.pronto();
        app.mostrar(new TelaLobby(app));
    }

    private void sair() {
        sessao.conexao.sairDaSala();
        sessao.sairDaSala();
        app.mostrar(new TelaLobby(app));
    }

    @Override
    public void aoAdversarioSair(String apelido) {
        sessao.adversario = null;
        revanche.setDisable(true);
        avisoAdversario.setText("> " + apelido + " saiu da sala");
    }

    @Override
    public void aoAdversarioPronto(String apelido) {
        sessao.adversarioPronto = true;
        avisoAdversario.setText("> " + apelido + " quer a revanche!");
    }
}
