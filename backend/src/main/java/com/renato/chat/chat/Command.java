package com.renato.chat.chat;

import com.renato.chat.json.Json;

import java.util.Map;

/**
 * Mensajes que el navegador envia al servidor.
 *
 * <p>Jerarquia sellada: el compilador garantiza que el {@code switch} que los procesa
 * cubre todos los casos posibles.
 */
public sealed interface Command {

    /** El usuario entra a la sala con un nombre. */
    record Join(String username) implements Command { }

    /** El usuario envia un mensaje de texto. */
    record Say(String clientId, String text) implements Command { }

    /** El usuario empezo o dejo de escribir. */
    record Typing(boolean active) implements Command { }

    /** Latido del cliente para mantener viva la conexion. */
    record Heartbeat() implements Command { }

    /** Comando no reconocido o JSON invalido. */
    record Unknown(String reason) implements Command { }

    /** Parsea un mensaje JSON entrante hacia su comando correspondiente. */
    static Command parse(String rawJson) {
        Map<String, Object> root;
        try {
            root = Json.parseObject(rawJson);
        } catch (Json.JsonException e) {
            return new Unknown("JSON invalido: " + e.getMessage());
        }

        String type = Json.string(root, "type");
        if (type == null) {
            return new Unknown("Falta el campo 'type'");
        }

        return switch (type) {
            case "join" -> {
                String username = Json.string(root, "username");
                yield username == null ? new Unknown("Falta 'username'") : new Join(username);
            }
            case "say" -> {
                String text = Json.string(root, "text");
                yield text == null
                        ? new Unknown("Falta 'text'")
                        : new Say(Json.string(root, "clientId"), text);
            }
            case "typing" -> new Typing(Json.bool(root, "active", false));
            case "heartbeat" -> new Heartbeat();
            default -> new Unknown("Comando desconocido: " + type);
        };
    }
}
