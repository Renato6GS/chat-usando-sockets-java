package com.renato.chat.json;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JSON minimo, sin dependencias externas.
 *
 * <p>Solo cubre lo que el protocolo del chat necesita: objetos, arreglos, cadenas,
 * numeros, booleanos y {@code null}. Se escribio a mano para mantener el proyecto
 * con cero dependencias en tiempo de ejecucion.
 */
public final class Json {

    private Json() {
    }

    // ------------------------------------------------------------------
    // Escritura
    // ------------------------------------------------------------------

    /** Punto de entrada para construir un objeto JSON de forma fluida. */
    public static Obj obj() {
        return new Obj();
    }

    /** Constructor fluido de objetos JSON. */
    public static final class Obj {
        private final StringBuilder sb = new StringBuilder("{");
        private boolean first = true;

        private Obj comma() {
            if (first) {
                first = false;
            } else {
                sb.append(',');
            }
            return this;
        }

        private Obj key(String key) {
            comma();
            writeString(sb, key);
            sb.append(':');
            return this;
        }

        public Obj put(String key, String value) {
            key(key);
            if (value == null) {
                sb.append("null");
            } else {
                writeString(sb, value);
            }
            return this;
        }

        public Obj put(String key, long value) {
            key(key).sb.append(value);
            return this;
        }

        public Obj put(String key, boolean value) {
            key(key).sb.append(value);
            return this;
        }

        /** Inserta un fragmento ya serializado (objeto o arreglo). */
        public Obj putRaw(String key, String rawJson) {
            key(key).sb.append(rawJson == null ? "null" : rawJson);
            return this;
        }

        public String build() {
            return sb.append('}').toString();
        }

        @Override
        public String toString() {
            return build();
        }
    }

    /** Serializa una lista de fragmentos JSON ya construidos como arreglo. */
    public static String rawArray(List<String> items) {
        return "[" + String.join(",", items) + "]";
    }

    /** Serializa una lista de cadenas como arreglo JSON. */
    public static String stringArray(List<String> values) {
        var sb = new StringBuilder("[");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            writeString(sb, values.get(i));
        }
        return sb.append(']').toString();
    }

    private static void writeString(StringBuilder sb, String value) {
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20 || c == 0x2028 || c == 0x2029) {
                        sb.append("\\u").append(String.format("%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
    }

    // ------------------------------------------------------------------
    // Lectura
    // ------------------------------------------------------------------

    /**
     * Parsea un documento JSON cuya raiz es un objeto.
     *
     * @throws JsonException si el texto no es JSON valido o la raiz no es un objeto
     */
    public static Map<String, Object> parseObject(String text) {
        var parser = new Parser(text);
        Object value = parser.parseValue();
        parser.skipWhitespace();
        if (!parser.atEnd()) {
            throw new JsonException("Contenido sobrante despues del valor JSON");
        }
        if (value instanceof Map<?, ?> map) {
            @SuppressWarnings("unchecked")
            var typed = (Map<String, Object>) map;
            return typed;
        }
        throw new JsonException("Se esperaba un objeto JSON en la raiz");
    }

    /** Lee una cadena del mapa, o {@code null} si no existe o no es cadena. */
    public static String string(Map<String, Object> map, String key) {
        return map.get(key) instanceof String s ? s : null;
    }

    /** Lee un booleano del mapa, con valor por defecto si falta. */
    public static boolean bool(Map<String, Object> map, String key, boolean fallback) {
        return map.get(key) instanceof Boolean b ? b : fallback;
    }

    /** Error de parseo de JSON. */
    public static final class JsonException extends RuntimeException {
        public JsonException(String message) {
            super(message);
        }
    }

    private static final class Parser {
        private final String src;
        private int pos;

        Parser(String src) {
            this.src = src;
        }

        boolean atEnd() {
            return pos >= src.length();
        }

        void skipWhitespace() {
            while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) {
                pos++;
            }
        }

        Object parseValue() {
            skipWhitespace();
            if (atEnd()) {
                throw new JsonException("JSON vacio");
            }
            char c = src.charAt(pos);
            return switch (c) {
                case '{' -> parseObj();
                case '[' -> parseArray();
                case '"' -> parseString();
                case 't', 'f' -> parseBoolean();
                case 'n' -> parseNull();
                default -> parseNumber();
            };
        }

        private Map<String, Object> parseObj() {
            expect('{');
            var result = new LinkedHashMap<String, Object>();
            skipWhitespace();
            if (peek() == '}') {
                pos++;
                return result;
            }
            while (true) {
                skipWhitespace();
                String key = parseString();
                skipWhitespace();
                expect(':');
                result.put(key, parseValue());
                skipWhitespace();
                char next = peek();
                pos++;
                if (next == '}') {
                    return result;
                }
                if (next != ',') {
                    throw new JsonException("Se esperaba ',' o '}' en la posicion " + (pos - 1));
                }
            }
        }

        private List<Object> parseArray() {
            expect('[');
            var result = new ArrayList<Object>();
            skipWhitespace();
            if (peek() == ']') {
                pos++;
                return result;
            }
            while (true) {
                result.add(parseValue());
                skipWhitespace();
                char next = peek();
                pos++;
                if (next == ']') {
                    return result;
                }
                if (next != ',') {
                    throw new JsonException("Se esperaba ',' o ']' en la posicion " + (pos - 1));
                }
            }
        }

        private String parseString() {
            expect('"');
            var sb = new StringBuilder();
            while (true) {
                if (atEnd()) {
                    throw new JsonException("Cadena sin cerrar");
                }
                char c = src.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c != '\\') {
                    sb.append(c);
                    continue;
                }
                if (atEnd()) {
                    throw new JsonException("Escape incompleto");
                }
                char esc = src.charAt(pos++);
                switch (esc) {
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case '/' -> sb.append('/');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'u' -> {
                        if (pos + 4 > src.length()) {
                            throw new JsonException("Escape unicode incompleto");
                        }
                        sb.append((char) Integer.parseInt(src.substring(pos, pos + 4), 16));
                        pos += 4;
                    }
                    default -> throw new JsonException("Escape desconocido: \\" + esc);
                }
            }
        }

        private Boolean parseBoolean() {
            if (src.startsWith("true", pos)) {
                pos += 4;
                return Boolean.TRUE;
            }
            if (src.startsWith("false", pos)) {
                pos += 5;
                return Boolean.FALSE;
            }
            throw new JsonException("Booleano invalido en la posicion " + pos);
        }

        private Object parseNull() {
            if (src.startsWith("null", pos)) {
                pos += 4;
                return null;
            }
            throw new JsonException("Literal invalido en la posicion " + pos);
        }

        private Double parseNumber() {
            int start = pos;
            while (pos < src.length() && "+-0123456789.eE".indexOf(src.charAt(pos)) >= 0) {
                pos++;
            }
            if (start == pos) {
                throw new JsonException("Token inesperado en la posicion " + pos);
            }
            try {
                return Double.valueOf(src.substring(start, pos));
            } catch (NumberFormatException e) {
                throw new JsonException("Numero invalido: " + src.substring(start, pos));
            }
        }

        private char peek() {
            if (atEnd()) {
                throw new JsonException("Fin inesperado del JSON");
            }
            return src.charAt(pos);
        }

        private void expect(char expected) {
            if (peek() != expected) {
                throw new JsonException("Se esperaba '" + expected + "' en la posicion " + pos);
            }
            pos++;
        }
    }
}
