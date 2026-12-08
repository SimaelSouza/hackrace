package hackrace.cliente;

public interface OuvinteConexao {

    default void aoBemVindo(String apelido) { }

    default void aoSalaCriada(String codigo) { }

    default void aoEntrarNaSala(String codigo) { }

    default void aoSairDaSala(String codigo) { }

    default void aoAdversarioEntrar(String apelido) { }

    default void aoAdversarioSair(String apelido) { }

    default void aoAdversarioPronto(String apelido) { }

    default void aoProntoConfirmado() { }

    default void aoReceberTexto(String texto) { }

    default void aoContagem(int numero) { }

    default void aoLargada() { }

    default void aoProgressoAdversario(String apelido, int caracteres) { }

    default void aoResultado(String vencedor, long tempoMs, int ppm) { }

    default void aoResultadoWO(String vencedor) { }

    default void aoPartidaCancelada() { }

    default void aoErro(String motivo) { }

    default void aoLatencia(long milissegundos) { }

    default void aoLinhaDesconhecida(String linha) { }


    default void aoDesconectar(String motivo) { }
}
