package com.renato.chat.ws;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Un frame WebSocket, con su lectura y escritura binaria (RFC 6455, seccion 5).
 *
 * <p>Formato de la cabecera:
 * <pre>
 *  0               1               2               3
 *  0 1 2 3 4 5 6 7 8 9 0 1 2 3 4 5 6 7 8 9 0 1 2 3 4 5 6 7 8 9 0 1
 * +-+-+-+-+-------+-+-------------+-------------------------------+
 * |F|R|R|R| opcode|M| Payload len |    Extended payload length     |
 * |I|S|S|S|  (4)  |A|     (7)     |            (16/64)             |
 * |N|V|V|V|       |S|             |                                |
 * | |1|2|3|       |K|             |                                |
 * +-+-+-+-+-------+-+-------------+-------------------------------+
 * |               Masking-key (si MASK = 1)                        |
 * +---------------------------------------------------------------+
 * |                        Payload Data                            |
 * +---------------------------------------------------------------+
 * </pre>
 *
 * @param fin     si es el ultimo frame del mensaje
 * @param opcode  tipo de frame
 * @param payload datos ya desenmascarados
 */
public record Frame(boolean fin, Opcode opcode, byte[] payload) {

    /** Limite defensivo por frame (1 MiB): evita que un cliente agote la memoria. */
    public static final int MAX_PAYLOAD = 1024 * 1024;

    /** Tamano maximo del payload de un frame de control segun el RFC. */
    private static final int MAX_CONTROL_PAYLOAD = 125;

    public static Frame text(String message) {
        return new Frame(true, Opcode.TEXT, message.getBytes(StandardCharsets.UTF_8));
    }

    public String textPayload() {
        return new String(payload, StandardCharsets.UTF_8);
    }

    /**
     * Lee un frame completo del flujo de entrada.
     *
     * @throws EOFException si el par cierra la conexion a mitad del frame
     * @throws ProtocolException si el frame viola el RFC 6455
     */
    public static Frame read(InputStream in) throws IOException {
        int first = in.read();
        if (first == -1) {
            throw new EOFException("El cliente cerro la conexion");
        }

        boolean fin = (first & 0x80) != 0;
        if ((first & 0x70) != 0) {
            // RSV1-3 deben ser 0 porque no negociamos ninguna extension.
            throw new ProtocolException("Bits RSV activos sin extension negociada");
        }
        Opcode opcode;
        try {
            opcode = Opcode.from(first & 0x0F);
        } catch (IllegalArgumentException e) {
            throw new ProtocolException(e.getMessage());
        }

        int second = readByte(in);
        boolean masked = (second & 0x80) != 0;
        if (!masked) {
            // El RFC obliga al cliente a enmascarar todo lo que envia al servidor.
            throw new ProtocolException("Frame de cliente sin mascara");
        }

        long length = second & 0x7F;
        if (length == 126) {
            length = ((long) readByte(in) << 8) | readByte(in);
        } else if (length == 127) {
            length = 0;
            for (int i = 0; i < 8; i++) {
                length = (length << 8) | readByte(in);
            }
        }

        if (opcode.isControl()) {
            if (!fin) {
                throw new ProtocolException("Frame de control fragmentado");
            }
            if (length > MAX_CONTROL_PAYLOAD) {
                throw new ProtocolException("Frame de control demasiado grande: " + length);
            }
        }
        if (length < 0 || length > MAX_PAYLOAD) {
            throw new ProtocolException("Payload fuera de limite: " + length);
        }

        byte[] mask = readFully(in, 4);
        byte[] payload = readFully(in, (int) length);
        for (int i = 0; i < payload.length; i++) {
            payload[i] ^= mask[i & 3];
        }
        return new Frame(fin, opcode, payload);
    }

    /**
     * Escribe un frame hacia el cliente.
     *
     * <p>Los frames de servidor a cliente nunca llevan mascara (RFC 6455, 5.1).
     */
    public static void write(OutputStream out, Opcode opcode, byte[] payload) throws IOException {
        var header = new ByteArrayOutputStream(10);
        header.write(0x80 | opcode.code()); // FIN = 1, sin fragmentar

        int length = payload.length;
        if (length < 126) {
            header.write(length);
        } else if (length <= 0xFFFF) {
            header.write(126);
            header.write((length >>> 8) & 0xFF);
            header.write(length & 0xFF);
        } else {
            header.write(127);
            for (int shift = 56; shift >= 0; shift -= 8) {
                header.write((int) (((long) length >>> shift) & 0xFF));
            }
        }

        out.write(header.toByteArray());
        out.write(payload);
        out.flush();
    }

    /** Construye el payload de un frame CLOSE: codigo de 2 bytes + motivo UTF-8. */
    public static byte[] closePayload(int statusCode, String reason) {
        byte[] reasonBytes = reason.getBytes(StandardCharsets.UTF_8);
        var buffer = new byte[2 + reasonBytes.length];
        buffer[0] = (byte) ((statusCode >>> 8) & 0xFF);
        buffer[1] = (byte) (statusCode & 0xFF);
        System.arraycopy(reasonBytes, 0, buffer, 2, reasonBytes.length);
        return buffer;
    }

    private static int readByte(InputStream in) throws IOException {
        int value = in.read();
        if (value == -1) {
            throw new EOFException("Frame incompleto");
        }
        return value;
    }

    private static byte[] readFully(InputStream in, int length) throws IOException {
        var buffer = new byte[length];
        int read = 0;
        while (read < length) {
            int count = in.read(buffer, read, length - read);
            if (count == -1) {
                throw new EOFException("Frame incompleto: se esperaban " + length + " bytes");
            }
            read += count;
        }
        return buffer;
    }

    /** Violacion del protocolo WebSocket por parte del cliente. */
    public static final class ProtocolException extends IOException {
        public ProtocolException(String message) {
            super(message);
        }
    }
}
