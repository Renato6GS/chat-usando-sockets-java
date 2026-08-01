package com.renato.chat.server;

import com.renato.chat.chat.ChatRoom;
import com.renato.chat.http.StaticFiles;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.file.Path;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Servidor de chat sobre sockets TCP.
 *
 * <p>El nucleo es el clasico bucle {@code accept()} de {@link ServerSocket}. Lo moderno
 * esta en el modelo de concurrencia: cada conexion corre en un <em>hilo virtual</em>
 * (Project Loom), asi que el codigo se escribe de forma bloqueante y directa pero
 * escala a miles de clientes sin un pool de hilos de plataforma.
 */
public final class ChatServer implements AutoCloseable {

    private static final Logger LOG = System.getLogger(ChatServer.class.getName());

    private final int port;
    private final StaticFiles staticFiles;
    private final ChatRoom room = new ChatRoom();
    private final ExecutorService connections = Executors.newVirtualThreadPerTaskExecutor();

    private volatile ServerSocket serverSocket;

    public ChatServer(int port, Path webRoot) {
        this.port = port;
        this.staticFiles = new StaticFiles(webRoot);
    }

    /** Abre el puerto y atiende conexiones hasta que se cierre el servidor. */
    public void start() throws IOException {
        try (var server = new ServerSocket()) {
            this.serverSocket = server;
            // Permite reiniciar el servidor de inmediato sin esperar a TIME_WAIT.
            server.setReuseAddress(true);
            // 0.0.0.0: escucha en todas las interfaces, no solo en loopback. Es lo que
            // permite que el telefono llegue por la IP de la red local.
            server.bind(new InetSocketAddress("0.0.0.0", port));

            LOG.log(Level.INFO, () -> "Servidor escuchando en el puerto " + port);

            while (!server.isClosed()) {
                try {
                    var socket = server.accept();
                    connections.submit(new Connection(socket, room, staticFiles));
                } catch (IOException e) {
                    if (server.isClosed()) {
                        break; // Cierre solicitado: salida normal.
                    }
                    LOG.log(Level.WARNING, "Fallo al aceptar una conexion", e);
                }
            }
        }
    }

    public int connectedClients() {
        return room.size();
    }

    @Override
    public void close() {
        ServerSocket server = serverSocket;
        if (server != null) {
            try {
                server.close();
            } catch (IOException ignored) {
                // Cerrando de todas formas.
            }
        }
        connections.shutdownNow();
    }
}
