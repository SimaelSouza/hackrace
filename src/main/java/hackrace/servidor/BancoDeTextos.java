package hackrace.servidor;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class BancoDeTextos {

    private static final List<String> TEXTOS = List.of(
            "ping -c 4 8.8.8.8 && traceroute google.com",
            "sudo nmap -sS -p 1-1024 192.168.0.1",
            "tcpdump -i eth0 port 4444 -w captura.pcap",
            "nc -lvnp 4444 | tee conexao.log",
            "ssh -i chave.pem admin@servidor.local",
            "netstat -tulpn | grep LISTEN",
            "iptables -A INPUT -p tcp --dport 22 -j DROP",
            "curl -s http://alvo.local/status | head -n 20",
            "dig +short MX example.com && whois example.com",
            "arp -a && ip route show default",
            "sudo ufw allow 4444/tcp && sudo ufw status",
            "while true; do ping -c 1 servidor; sleep 1; done"
    );

    private BancoDeTextos() {
    }

    public static String sortear() {
        return TEXTOS.get(ThreadLocalRandom.current().nextInt(TEXTOS.size()));
    }
}
