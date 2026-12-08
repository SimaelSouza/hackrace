package hackrace.cliente;

import hackrace.cliente.ui.HackRaceApp;
import javafx.application.Application;

public final class Launcher {

    private Launcher() { }

    public static void main(String[] args) {
        Application.launch(HackRaceApp.class, args);
    }
}
