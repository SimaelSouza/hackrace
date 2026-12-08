package hackrace.cliente;

import hackrace.protocolo.Config;
import hackrace.protocolo.Protocolo;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class ClienteConsole {

    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : "localhost";
        int porta = args.length > 1 ? Integer.parseInt(args[1]) : Config.PORTA_PADRAO;

        try (Socket socket = new Socket(host, porta);
             PrintWriter saida = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
             BufferedReader entrada = new BufferedReader(
                     new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             BufferedReader teclado = new BufferedReader(
                     new InputStreamReader(System.in, StandardCharsets.UTF_8))) {

            socket.setTcpNoDelay(true);
            System.out.println("Conectado a " + host + ":" + porta);
            System.out.println("Comandos: NICK <apelido> | CRIAR | ENTRAR <codigo> | PRONTO"
                    + " | PROGRESSO <n> | FIM | PING | SAIR | QUIT");

            Thread escuta = new Thread(() -> {
                try {
                    String linha;
                    while ((linha = entrada.readLine()) != null) {
                        System.out.println("<- " + linha);
                        if (linha.startsWith(Protocolo.TEXTO + " ")) {
                            int total = linha.length() - (Protocolo.TEXTO.length() + 1);
                            System.out.println("   [dica] o texto tem " + total
                                    + " caracteres: PROGRESSO " + total + " e depois FIM");
                        }
                        if (linha.equals(Protocolo.ATE_LOGO)) {
                            break;
                        }
                    }
                } catch (IOException e) {
                    System.err.println("Conexão com o servidor perdida: " + e.getMessage());
                }

                System.out.println("Desconectado.");
                System.exit(0);
            }, "escuta-servidor");
            escuta.setDaemon(true);
            escuta.start();

            String digitado;
            while ((digitado = teclado.readLine()) != null) {
                saida.println(digitado);
                if (digitado.trim().equalsIgnoreCase(Protocolo.QUIT)) {
                    break;
                }
            }

            escuta.join(500);
        } catch (IOException e) {
            System.err.println("Erro ao conectar/comunicar com " + host + ":" + porta + " -> " + e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
