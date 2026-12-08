package hackrace.cliente.ui;

import hackrace.cliente.OuvinteConexao;
import javafx.scene.Parent;

abstract class TelaBase implements OuvinteConexao {

    protected final HackRaceApp app;
    protected final Sessao sessao;

    protected TelaBase(HackRaceApp app) {
        this.app = app;
        this.sessao = app.sessao();
    }

    abstract Parent conteudo();

    @Override
    public void aoDesconectar(String motivo) {
        app.voltarParaConexao("Conexão encerrada: " + motivo);
    }
}
