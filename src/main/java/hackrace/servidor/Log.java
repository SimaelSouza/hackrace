package hackrace.servidor;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public final class Log {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    private Log() {
    }

    public static void info(String mensagem) {
        System.out.println(LocalTime.now().format(HORA) + " " + mensagem);
    }

    public static void erro(String mensagem) {
        System.err.println(LocalTime.now().format(HORA) + " ! " + mensagem);
    }
}
