package hackrace.servidor;

import hackrace.protocolo.Config;
import hackrace.protocolo.Protocolo;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

public class Servidor {

    private static final AtomicInteger contadorClientes = new AtomicInteger(0);

    private static final AtomicInteger clientesAtivos = new AtomicInteger(0);

    public static void main(String[] args) {
        // Estado COMPARTILHADO por todas as threads de cliente. Existe uma única instância
        // de cada um, criada aqui e entregue a cada AtendeCliente.
        RegistroApelidos apelidos = new RegistroApelidos();
        GerenciadorSalas salas = new GerenciadorSalas();

        int porta = Config.PORTA_PADRAO;
        if (args.length > 0) {
            try {
                porta = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                Log.erro("Porta inválida: " + args[0] + ". Usando " + porta);
            }
        }

        try (ServerSocket serverSocket = new ServerSocket(porta)) {
            Log.info("HackRace no ar, escutando na porta " + porta
                    + " (máx. " + Limites.MAX_CLIENTES + " clientes, tempo limite de inatividade "
                    + Limites.TIMEOUT_OCIOSO_MS / 1000.0 + " s)");
            listarEnderecos(porta);

            while (true) {
                Socket socketCliente;
                try {
                    socketCliente = serverSocket.accept();
                } catch (IOException e) {
                    if (serverSocket.isClosed()) {
                        break;
                    }
                    Log.erro("Falha ao aceitar uma conexão (o servidor continua): " + e);
                    pausa(200);
                    continue;
                }

                if (clientesAtivos.get() >= Limites.MAX_CLIENTES) {
                    recusar(socketCliente);
                    continue;
                }

                int id = contadorClientes.incrementAndGet();
                int ativos = clientesAtivos.incrementAndGet();
                Log.info("Cliente #" + id + " conectado: "
                        + socketCliente.getRemoteSocketAddress()
                        + " (ativos: " + ativos + ")");


                AtendeCliente atendimento = new AtendeCliente(id, socketCliente, apelidos, salas, () -> {
                    int restantes = clientesAtivos.decrementAndGet();
                    Log.info("Cliente #" + id + " saiu (ativos: " + restantes + ")");
                });
                Thread thread = new Thread(atendimento, "cliente-" + id);
                thread.start();
            }
        } catch (IOException e) {
            Log.erro("Erro fatal no servidor: " + e);
            System.exit(1);
        }
    }

    private static void recusar(Socket socket) {
        Log.erro("Conexão recusada de " + socket.getRemoteSocketAddress() + ": servidor cheio");
        try (socket; PrintWriter saida = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8)) {
            saida.println(Protocolo.erro("servidor cheio"));
        } catch (IOException e) {
            // o cliente já foi embora; nada a fazer
        }
    }

    private static void pausa(long milissegundos) {
        try {
            Thread.sleep(milissegundos);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void listarEnderecos(int porta) {
        try {
            for (java.net.NetworkInterface placa : java.util.Collections.list(
                    java.net.NetworkInterface.getNetworkInterfaces())) {
                if (!placa.isUp() || placa.isLoopback()) {
                    continue;
                }
                for (java.net.InetAddress ip : java.util.Collections.list(placa.getInetAddresses())) {
                    if (ip instanceof java.net.Inet4Address) {      // IPv4: o que se digita no cliente
                        Log.info("Endereço para os clientes: " + ip.getHostAddress() + ":" + porta
                                + "  (placa " + placa.getDisplayName() + ")");
                    }
                }
            }
        } catch (java.net.SocketException e) {
            Log.erro("Não foi possível listar os endereços IP: " + e.getMessage());
        }
    }
}
