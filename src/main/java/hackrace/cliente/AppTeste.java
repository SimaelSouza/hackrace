package hackrace.cliente;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.Objects;

public class AppTeste extends Application {

    @Override
    public void start(Stage palco) {
        Label titulo = new Label("HACKRACE");
        titulo.getStyleClass().add("titulo");

        Label status = new Label("> ambiente JavaFX configurado com sucesso_");
        status.getStyleClass().add("terminal");

        Label versao = new Label("> java " + System.getProperty("java.version")
                + " | javafx " + System.getProperty("javafx.runtime.version"));
        versao.getStyleClass().add("terminal-fraco");

        VBox raiz = new VBox(12, titulo, status, versao);
        raiz.setAlignment(Pos.CENTER_LEFT);
        raiz.setPadding(new Insets(30));
        raiz.getStyleClass().add("raiz");

        Scene cena = new Scene(raiz, 560, 240);
        cena.getStylesheets().add(
                Objects.requireNonNull(getClass().getResource("/css/hacker.css")).toExternalForm());

        palco.setTitle("HackRace - teste de ambiente");
        palco.setScene(cena);
        palco.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
