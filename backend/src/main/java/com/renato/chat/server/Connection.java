package com.renato.chat.server;

import com.renato.chat.chat.ChatRoom;
import com.renato.chat.chat.Command;
import com.renato.chat.chat.Event;
import com.renato.chat.http.HttpRequest;
import com.renato.chat.http.StaticFiles;
import com.renato.chat.ws.Handshake;
import com.renato.chat.ws.WebSocketSession;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.net.Socket;
import java.util.Optional;

/**
 * Atiende un socket aceptado, de principio a fin, en su propio hilo virtual.
 *
 * <p>La misma conexion puede terminar siendo dos cosas distintas segun lo que pida el
 * cliente: una respuesta HTTP con un archivo de la UI, o un upgrade a WebSocket que
 * mantiene el socket abierto para el streaming de mensajes.
 */
final class Connection implements Runnable {

    private static final Logger LOG = System.getLogger(Connection.class.getName());

    /** Ruta reservada para el WebSocket del chat. */
    private static final String WEBSOCKET_PATH = "/ws";

    private final Socket socket;
    private final ChatRoom room;
    private final StaticFiles staticFiles;

    Connection(Socket socket, ChatRoom room, StaticFiles staticFiles) {
        this.socket = socket;
        this.room = room;
        this.staticFiles = staticFiles;
    }

    @Override
    public void run() {
        try (socket;
             var in = new BufferedInputStream(socket.getInputStream());
             var out = new BufferedOutputStream(socket.getOutputStream())) {

            // Sin Nagle: los mensajes de chat son pequenos y deben salir ya.
            socket.setTcpNoDelay(true);

            Optional<HttpRequest> maybeRequest = HttpRequest.read(in);
            if (maybeRequest.isEmpty()) {
                return;
            }
            HttpRequest request = maybeRequest.get();

            if (request.isWebSocketUpgrade()) {
                if (!request.pathOnly().equals(WEBSOCKET_PATH)) {
                    StaticFiles.sendText(out, 404, "Not Found",
                            "El WebSocket del chat esta en " + WEBSOCKET_PATH);
                    return;
                }
                handleWebSocket(request, in, out);
            } else {
                staticFiles.serve(request, out);
            }
        } catch (IOException e) {
            LOG.log(Level.DEBUG, () -> "Conexion terminada: " + e.getMessage());
        }
    }

    private void handleWebSocket(HttpRequest request, BufferedInputStream in, BufferedOutputStream out)
            throws IOException {

        Handshake.accept(request, out);

        try (var session = new WebSocketSession(socket, in, out)) {
            LOG.log(Level.INFO, () -> "WebSocket conectado desde " + session.remoteAddress());
            try {
                session.readLoop(raw -> dispatch(session, raw));
            } finally {
                // Pase lo que pase (cierre limpio, cable desconectado, error), la sala
                // debe quedar sin este participante.
                room.leave(session);
                LOG.log(Level.INFO, () -> "WebSocket desconectado: " + session.remoteAddress()
                        + " (quedan " + room.size() + ")");
            }
        }
    }

    /** Traduce un mensaje entrante a un comando y lo aplica sobre la sala. */
    private void dispatch(WebSocketSession session, String rawMessage) {
        switch (Command.parse(rawMessage)) {
            case Command.Join(String username) -> room.join(session, username);
            case Command.Say(String clientId, String text) -> room.say(session, clientId, text);
            case Command.Typing(boolean active) -> room.typing(session, active);
            case Command.Heartbeat() -> { } // Solo mantiene viva la conexion.
            case Command.Unknown(String reason) -> session.send(new Event.Error(reason).toJson());
        }
    }
}
