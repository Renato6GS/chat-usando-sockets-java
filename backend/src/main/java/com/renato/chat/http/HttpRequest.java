package com.renato.chat.http;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Peticion HTTP/1.1 minima leida directamente del socket.
 *
 * <p>Solo se parsea la linea de peticion y las cabeceras: es todo lo que se necesita
 * para decidir entre servir un archivo estatico o hacer el upgrade a WebSocket.
 * El cuerpo no se consume, porque el chat no recibe peticiones con cuerpo.
 */
public record HttpRequest(String method, String path, String version, Map<String, String> headers) {

    private static final int MAX_LINE_LENGTH = 8 * 1024;
    private static final int MAX_HEADERS = 64;

    /**
     * Lee una peticion desde el flujo de entrada.
     *
     * @return la peticion, o vacio si el cliente cerro la conexion sin enviar nada
     */
    public static Optional<HttpRequest> read(InputStream in) throws IOException {
        String requestLine = readLine(in);
        if (requestLine == null || requestLine.isEmpty()) {
            return Optional.empty();
        }

        String[] parts = requestLine.split(" ");
        if (parts.length != 3) {
            throw new IOException("Linea de peticion malformada: " + requestLine);
        }

        var headers = new HashMap<String, String>();
        for (int i = 0; i < MAX_HEADERS; i++) {
            String line = readLine(in);
            if (line == null) {
                throw new EOFException("Cabeceras incompletas");
            }
            if (line.isEmpty()) {
                // Linea en blanco: fin de cabeceras.
                return Optional.of(new HttpRequest(parts[0], parts[1], parts[2], Map.copyOf(headers)));
            }
            int colon = line.indexOf(':');
            if (colon > 0) {
                // Se normaliza a minusculas: los nombres de cabecera no distinguen mayusculas.
                headers.put(line.substring(0, colon).trim().toLowerCase(Locale.ROOT),
                        line.substring(colon + 1).trim());
            }
        }
        throw new IOException("Demasiadas cabeceras");
    }

    /** Devuelve el valor de una cabecera (nombre insensible a mayusculas). */
    public String header(String name) {
        return headers.get(name.toLowerCase(Locale.ROOT));
    }

    /** Indica si la peticion es un handshake de WebSocket segun RFC 6455. */
    public boolean isWebSocketUpgrade() {
        String upgrade = header("upgrade");
        String connection = header("connection");
        return upgrade != null
                && connection != null
                && upgrade.toLowerCase(Locale.ROOT).contains("websocket")
                && connection.toLowerCase(Locale.ROOT).contains("upgrade")
                && header("sec-websocket-key") != null;
    }

    /** Ruta sin query string, siempre comenzando con '/'. */
    public String pathOnly() {
        int q = path.indexOf('?');
        String clean = q >= 0 ? path.substring(0, q) : path;
        return clean.isEmpty() ? "/" : clean;
    }

    /**
     * Lee una linea terminada en CRLF byte a byte.
     *
     * <p>No se usa {@link java.io.BufferedReader} a proposito: despues del handshake el
     * mismo flujo se sigue leyendo en binario para los frames WebSocket, y un Reader
     * consumiria bytes de mas en su buffer interno.
     */
    private static String readLine(InputStream in) throws IOException {
        var buffer = new byte[MAX_LINE_LENGTH];
        int length = 0;
        int previous = -1;
        while (true) {
            int current = in.read();
            if (current == -1) {
                return length == 0 ? null : new String(buffer, 0, length, StandardCharsets.UTF_8);
            }
            if (previous == '\r' && current == '\n') {
                return new String(buffer, 0, length - 1, StandardCharsets.UTF_8);
            }
            if (length == MAX_LINE_LENGTH) {
                throw new IOException("Linea de cabecera demasiado larga");
            }
            buffer[length++] = (byte) current;
            previous = current;
        }
    }
}
