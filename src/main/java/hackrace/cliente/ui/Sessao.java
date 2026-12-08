package hackrace.cliente.ui;

import hackrace.cliente.ConexaoServidor;

public final class Sessao {
    public volatile ConexaoServidor conexao;
    public String host;
    public int porta;
    public String apelido;
    public String codigoSala;
    public String adversario;
    public boolean euPronto;
    public boolean adversarioPronto;

    public void sairDaSala() {
        codigoSala = null;
        adversario = null;
        euPronto = false;
        adversarioPronto = false;
    }

    public void limparTudo() {
        conexao = null;
        apelido = null;
        sairDaSala();
    }
}
