package hackrace.cliente.ui;

import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

final class Ui {
    private Ui() { }

    static Label rotulo(String texto, String classe) {
        Label l = new Label(texto);
        l.getStyleClass().add(classe);
        l.setWrapText(true);
        return l;
    }

    static Button botao(String texto, Runnable acao) {
        Button b = new Button(texto);
        b.getStyleClass().add("botao");
        b.setOnAction(e -> acao.run());
        return b;
    }

    static TextField campo(String valor, String dica) {
        TextField t = new TextField(valor);
        t.setPromptText(dica);
        t.getStyleClass().add("campo");
        return t;
    }

    static String segundos(long ms) {
        return String.format("%.2f s", ms / 1000.0);
    }
}
