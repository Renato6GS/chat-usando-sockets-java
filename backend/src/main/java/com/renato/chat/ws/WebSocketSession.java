package com.renato.chat.ws;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Una conexion WebSocket ya establecida.
 *
 * <p>Se encarga del bucle de lectura de frames (incluyendo reensamblado de mensajes
 * fragmentados y respuesta automatica a ping/pong) y expone un {@link #send(String)}
 * seguro para llamarse desde varios hilos, ya que las difusiones del chat llegan desde
 * el hilo de otro cliente.
 */
public final class WebSocketSession implements AutoCloseable {

    /** Codigo de cierre normal (RFC 6455, 7.4.1). */
    public static final int CLOSE_NORMAL = 1000;
    /** Codigo de cierre por violacion del protocolo. */
    public static final int CLOSE_PROTOCOL_ERROR = 1002;
    /** Codigo de cierre por mensaje demasiado grande. */
    public static final int CLOSE_TOO_BIG = 1009;

    private final String id = UUID.randomUUID().toString();
    private final Socket socket;
    private final InputStream in;
    private final OutputStream out;
    private final String remoteAddress;

    /** Serializa las escrituras: un frame nunca debe intercalarse con otro. */
    private final Object writeLock = new Object();
    private volatile boolean open = true;

    public WebSocketSession(Socket socket, InputStream in, OutputStream out) {
        this.socket = socket;
        this.in = in;
        this.out = out;
        this.remoteAddress = socket.getRemoteSocketAddress().toString();
    }

    public String id() {
        return id;
    }

    public String remoteAddress() {
        return remoteAddress;
    }

    public boolean isOpen() {
        return open && !socket.isClosed();
    }

    /**
     * Bucle de lectura. Bloquea hasta que la conexion se cierra.
     *
     * @param onMessage se invoca con cada mensaje de texto completo recibido
     */
    public void readLoop(Consumer<String> onMessage) throws IOException {
        var fragments = new ByteArrayOutputStream();
        boolean assembling = false;

        while (isOpen()) {
            Frame frame;
            try {
                frame = Frame.read(in);
            } catch (Frame.ProtocolException e) {
                closeWith(CLOSE_PROTOCOL_ERROR, e.getMessage());
                return;
            }

            switch (frame.opcode()) {
                case TEXT -> {
                    if (assembling) {
                        closeWith(CLOSE_PROTOCOL_ERROR, "Nuevo mensaje sin terminar el anterior");
                        return;
                    }
                    if (frame.fin()) {
                        onMessage.accept(frame.textPayload());
                    } else {
                        fragments.reset();
                        fragments.write(frame.payload());
                        assembling = true;
                    }
                }
                case CONTINUATION -> {
                    if (!assembling) {
                        closeWith(CLOSE_PROTOCOL_ERROR, "Continuacion sin mensaje inicial");
                        return;
                    }
                    if (fragments.size() + frame.payload().length > Frame.MAX_PAYLOAD) {
                        closeWith(CLOSE_TOO_BIG, "Mensaje fragmentado demasiado grande");
                        return;
                    }
                    fragments.write(frame.payload());
                    if (frame.fin()) {
                        assembling = false;
                        onMessage.accept(fragments.toString(StandardCharsets.UTF_8));
                        fragments.reset();
                    }
                }
                // El chat es de texto: se ignora cualquier binario en lugar de cortar.
                case BINARY -> { }
                case PING -> sendFrame(Opcode.PONG, frame.payload());
                case PONG -> { }
                case CLOSE -> {
                    closeWith(CLOSE_NORMAL, "");
                    return;
                }
            }
        }
    }

    /** Envia un mensaje de texto. Silencioso si la conexion ya murio. */
    public void send(String message) {
        if (!isOpen()) {
            return;
        }
        try {
            sendFrame(Opcode.TEXT, message.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            // El cliente se fue sin cerrar limpiamente; se descarta la sesion.
            open = false;
            closeQuietly();
        }
    }

    private void sendFrame(Opcode opcode, byte[] payload) throws IOException {
        synchronized (writeLock) {
            Frame.write(out, opcode, payload);
        }
    }

    /** Envia un frame CLOSE y marca la sesion como cerrada. */
    public void closeWith(int statusCode, String reason) {
        if (!open) {
            return;
        }
        open = false;
        try {
            sendFrame(Opcode.CLOSE, Frame.closePayload(statusCode, reason == null ? "" : reason));
        } catch (IOException ignored) {
            // La conexion ya no da para mas; no hay nada util que hacer.
        }
        closeQuietly();
    }

    @Override
    public void close() {
        closeWith(CLOSE_NORMAL, "");
    }

    private void closeQuietly() {
        try {
            socket.close();
        } catch (IOException ignored) {
            // Cerrar es lo ultimo que ocurre; un fallo aqui no cambia nada.
        }
    }
}
