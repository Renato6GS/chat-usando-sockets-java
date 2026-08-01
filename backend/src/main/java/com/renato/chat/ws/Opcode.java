package com.renato.chat.ws;

/** Codigos de operacion de un frame WebSocket (RFC 6455, seccion 5.2). */
public enum Opcode {
    CONTINUATION(0x0),
    TEXT(0x1),
    BINARY(0x2),
    CLOSE(0x8),
    PING(0x9),
    PONG(0xA);

    private final int code;

    Opcode(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    /** Los opcodes 0x8-0xF son frames de control: nunca se fragmentan. */
    public boolean isControl() {
        return code >= 0x8;
    }

    public static Opcode from(int code) {
        return switch (code) {
            case 0x0 -> CONTINUATION;
            case 0x1 -> TEXT;
            case 0x2 -> BINARY;
            case 0x8 -> CLOSE;
            case 0x9 -> PING;
            case 0xA -> PONG;
            default -> throw new IllegalArgumentException("Opcode no soportado: 0x%X".formatted(code));
        };
    }
}
