package com.renato.chat;

import com.renato.chat.server.ChatServer;

import java.io.IOException;
import java.net.BindException;
import java.net.Inet4Address;
import java.net.NetworkInterface;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Punto de entrada.
 *
 * <p>Uso: {@code java -jar chat-sockets.jar [puerto] [ruta-web]}
 * <br>Tambien se puede configurar con las variables {@code CHAT_PORT} y {@code CHAT_WEB_ROOT}.
 */
public final class Main {

    private static final int DEFAULT_PORT = 8090;

    public static void main(String[] args) throws IOException {
        int port = resolvePort(args);
        Path webRoot = resolveWebRoot(args);

        var server = new ChatServer(port, webRoot);
        // Ctrl+C cierra el ServerSocket para que el puerto quede libre de inmediato.
        Runtime.getRuntime().addShutdownHook(new Thread(server::close, "shutdown"));

        printBanner(port, webRoot);
        try {
            server.start();
        } catch (BindException e) {
            System.exit(1);
        }
    }

    private static int resolvePort(String[] args) {
        String value = args.length > 0 ? args[0] : System.getenv("CHAT_PORT");
        if (value == null || value.isBlank()) {
            return DEFAULT_PORT;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            System.err.println("Puerto invalido '" + value + "', usando " + DEFAULT_PORT);
            return DEFAULT_PORT;
        }
    }

    private static Path resolveWebRoot(String[] args) {
        String value = args.length > 1 ? args[1] : System.getenv("CHAT_WEB_ROOT");
        if (value != null && !value.isBlank()) {
            return Path.of(value.trim());
        }
        // Por defecto se busca la UI compilada, tanto si se lanza desde backend/ como
        // desde la raiz del proyecto.
        Path fromBackend = Path.of("..", "frontend", "dist");
        return Files.isDirectory(fromBackend) ? fromBackend : Path.of("frontend", "dist");
    }

    private static void printBanner(int port, Path webRoot) {
        var sb = new StringBuilder("""

                ┌───────────────────────────────────────────────┐
                │  Luis Renato Granados Ogaldez - 2692-19-4642  │
                │  Chat con sockets                             │
                └───────────────────────────────────────────────┘
                """);

        sb.append("\n  UI compilada en : ").append(webRoot.toAbsolutePath().normalize())
                .append(Files.isDirectory(webRoot) ? "  [ok]" : "  [no encontrada - usa 'npm run dev']")
                .append("\n\n  Chat en:\n")
                .append("Url: http://localhost:").append(port).append('\n');

        sb.append("\n  WebSocket     : ws://<host>:").append(port).append("/ws\n")
                .append("  Detener       : Ctrl+C\n");

        System.out.println(sb);
    }

    /** IPs IPv4 de red local, para poder conectar el telefono sin buscarlas a mano. */
    private static List<String> localAddresses() {
        var addresses = new ArrayList<String>();
        try {
            for (NetworkInterface nic : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!nic.isUp() || nic.isLoopback()) {
                    continue;
                }
                Collections.list(nic.getInetAddresses()).stream()
                        .filter(Inet4Address.class::isInstance)
                        .map(java.net.InetAddress::getHostAddress)
                        .forEach(addresses::add);
            }
        } catch (Exception e) {
            // Enumerar interfaces es solo una comodidad; si falla, el servidor sigue.
        }
        return addresses;
    }
}
