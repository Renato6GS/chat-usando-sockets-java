package com.renato.chat;

import com.renato.chat.chat.Command;
import com.renato.chat.chat.Event;
import com.renato.chat.chat.Message;
import com.renato.chat.json.Json;
import com.renato.chat.ws.Frame;
import com.renato.chat.ws.Handshake;
import com.renato.chat.ws.Opcode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebSocketProtocolTest {

    @Test
    @DisplayName("El accept key coincide con el ejemplo del RFC 6455")
    void acceptKeyMatchesRfcExample() {
        assertEquals("s3pPLMBiTxaQ9kYGzzhZRbK+xOo=", Handshake.acceptKey("dGhlIHNhbXBsZSBub25jZQ=="));
    }

    @Test
    @DisplayName("Un frame de texto enmascarado se decodifica intacto")
    void decodesMaskedTextFrame() throws IOException {
        String original = "Hola desde el teléfono 📱";
        var input = new ByteArrayInputStream(maskedClientFrame(Opcode.TEXT, original));

        Frame frame = Frame.read(input);

        assertTrue(frame.fin());
        assertEquals(Opcode.TEXT, frame.opcode());
        assertEquals(original, frame.textPayload());
    }

    @Test
    @DisplayName("Payloads de 126 bytes y mas usan la longitud extendida")
    void handlesExtendedLength() throws IOException {
        String original = "x".repeat(70_000);
        Frame frame = Frame.read(new ByteArrayInputStream(maskedClientFrame(Opcode.TEXT, original)));
        assertEquals(original, frame.textPayload());
    }

    @Test
    @DisplayName("Los frames del servidor salen sin mascara y con FIN activo")
    void serverFramesAreUnmasked() throws IOException {
        var out = new ByteArrayOutputStream();
        Frame.write(out, Opcode.TEXT, "hola".getBytes(StandardCharsets.UTF_8));

        byte[] bytes = out.toByteArray();
        assertEquals((byte) 0x81, bytes[0], "FIN=1 y opcode=TEXT");
        assertEquals(4, bytes[1] & 0x7F, "longitud del payload");
        assertEquals(0, bytes[1] & 0x80, "el servidor nunca enmascara");
    }

    @Test
    @DisplayName("Se rechaza un frame de cliente sin mascara")
    void rejectsUnmaskedClientFrame() {
        byte[] unmasked = {(byte) 0x81, 0x02, 'h', 'i'};
        assertThrows(Frame.ProtocolException.class,
                () -> Frame.read(new ByteArrayInputStream(unmasked)));
    }

    @Test
    @DisplayName("Se rechaza un frame de control fragmentado")
    void rejectsFragmentedControlFrame() {
        byte[] fragmentedPing = {(byte) 0x09, (byte) 0x80, 0, 0, 0, 0};
        assertThrows(Frame.ProtocolException.class,
                () -> Frame.read(new ByteArrayInputStream(fragmentedPing)));
    }

    @Test
    @DisplayName("Los comandos entrantes se parsean a su tipo sellado")
    void parsesCommands() {
        assertInstanceOf(Command.Join.class, Command.parse("{\"type\":\"join\",\"username\":\"Renato\"}"));
        assertInstanceOf(Command.Say.class, Command.parse("{\"type\":\"say\",\"text\":\"hola\",\"clientId\":\"c1\"}"));
        assertInstanceOf(Command.Typing.class, Command.parse("{\"type\":\"typing\",\"active\":true}"));
        assertInstanceOf(Command.Unknown.class, Command.parse("{no es json}"));
        assertInstanceOf(Command.Unknown.class, Command.parse("{\"type\":\"say\"}"));

        assertEquals("hola", ((Command.Say) Command.parse("{\"type\":\"say\",\"text\":\"hola\"}")).text());
    }

    @Test
    @DisplayName("El JSON escapa comillas y saltos de linea")
    void escapesJsonStrings() {
        var message = new Message("id-1", "c-1", "Renato", "dijo \"hola\"\nadiós", 1_700_000_000_000L);
        String json = new Event.Chat(message).toJson();

        assertTrue(json.contains("\\\"hola\\\""));
        assertTrue(json.contains("\\n"));

        // El resultado debe poder volver a parsearse sin perder nada.
        var root = Json.parseObject(json);
        assertEquals("chat", Json.string(root, "type"));
    }

    @Test
    @DisplayName("Los eventos con listas se serializan como arreglos JSON")
    void serializesArrays() {
        assertEquals("{\"type\":\"presence\",\"users\":[\"Ana\",\"Renato\"]}",
                new Event.Presence(List.of("Ana", "Renato")).toJson());
    }

    /** Construye el frame tal como lo enviaria un navegador: siempre enmascarado. */
    private static byte[] maskedClientFrame(Opcode opcode, String text) throws IOException {
        byte[] payload = text.getBytes(StandardCharsets.UTF_8);
        var mask = new byte[4];
        new Random(42).nextBytes(mask);

        var out = new ByteArrayOutputStream();
        out.write(0x80 | opcode.code());

        int length = payload.length;
        if (length < 126) {
            out.write(0x80 | length);
        } else if (length <= 0xFFFF) {
            out.write(0x80 | 126);
            out.write((length >>> 8) & 0xFF);
            out.write(length & 0xFF);
        } else {
            out.write(0x80 | 127);
            for (int shift = 56; shift >= 0; shift -= 8) {
                out.write((int) (((long) length >>> shift) & 0xFF));
            }
        }

        out.write(mask);
        for (int i = 0; i < payload.length; i++) {
            out.write(payload[i] ^ mask[i & 3]);
        }
        return out.toByteArray();
    }
}
