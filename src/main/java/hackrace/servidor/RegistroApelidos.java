package hackrace.servidor;

import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class RegistroApelidos {

    private final Set<String> usados = ConcurrentHashMap.newKeySet();

    public boolean reservar(String apelido) {
        return usados.add(chave(apelido));
    }

    public void liberar(String apelido) {
        usados.remove(chave(apelido));
    }

    private static String chave(String apelido) {
        return apelido.toLowerCase(Locale.ROOT);
    }
}
