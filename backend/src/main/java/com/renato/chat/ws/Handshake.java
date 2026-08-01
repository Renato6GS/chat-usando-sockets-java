package com.renato.chat.ws;

import com.renato.chat.http.HttpRequest;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

/**
 * Handshake de apertura del WebSocket (RFC 6455, seccion 4.2).
 *
 * <p>El cliente envia una peticion HTTP normal con {@code Upgrade: websocket} y una
 * clave aleatoria. El servidor responde 101 con esa clave concatenada al GUID del
 * estandar, pasada por SHA-1 y codificada en Base64. Eso prueba que del otro lado hay
 * un servidor que entiende el protocolo y no un proxy reenviando bytes a ciegas.
 */
public final class Handshake {

    /** GUID fijo definido por el RFC 6455. */
    private static final String MAGIC_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";

    private Handshake() {
    }

    /** Responde 101 Switching Protocols y deja el socket listo para frames. */
    public static void accept(HttpRequest request, OutputStream out) throws IOException {
        String key = request.header("sec-websocket-key");
        String version = request.header("sec-websocket-version");

        if (version != null && !version.trim().equals("13")) {
            String body = "Version de WebSocket no soportada: " + version;
            out.write(("HTTP/1.1 426 Upgrade Required\r\n"
                    + "Sec-WebSocket-Version: 13\r\n"
                    + "Content-Length: " + body.getBytes(StandardCharsets.UTF_8).length + "\r\n"
                    + "Connection: close\r\n\r\n" + body).getBytes(StandardCharsets.UTF_8));
            out.flush();
            throw new IOException("Version de WebSocket no soportada: " + version);
        }

        String response = "HTTP/1.1 101 Switching Protocols\r\n"
                + "Upgrade: websocket\r\n"
                + "Connection: Upgrade\r\n"
                + "Sec-WebSocket-Accept: " + acceptKey(key) + "\r\n\r\n";
        out.write(response.getBytes(StandardCharsets.UTF_8));
        out.flush();
    }

    /** Calcula {@code Base64(SHA-1(key + GUID))}. */
    public static String acceptKey(String clientKey) {
        try {
            var sha1 = MessageDigest.getInstance("SHA-1");
            byte[] digest = sha1.digest((clientKey + MAGIC_GUID).getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 deberia estar disponible en toda JVM", e);
        }
    }
}
