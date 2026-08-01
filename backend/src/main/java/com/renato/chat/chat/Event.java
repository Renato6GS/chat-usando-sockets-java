package com.renato.chat.chat;

import com.renato.chat.json.Json;

import java.util.List;

/**
 * Mensajes que el servidor envia al navegador.
 *
 * <p>Todos comparten la forma {@code {"type": "...", ...}} y se serializan con un
 * unico {@code switch} con pattern matching sobre la jerarquia sellada.
 */
public sealed interface Event {

    /** Confirmacion de entrada: el servidor acepta el nombre y lo devuelve normalizado. */
    record Welcome(String username, String sessionId) implements Event { }

    /** Historial reciente que recibe quien acaba de entrar. */
    record History(List<Message> messages) implements Event { }

    /** Un mensaje del chat difundido a toda la sala. */
    record Chat(Message message) implements Event { }

    /** Aviso del sistema: alguien entro o salio. */
    record System(String text, long at) implements Event { }

    /** Lista actualizada de participantes conectados. */
    record Presence(List<String> users) implements Event { }

    /** Alguien esta escribiendo (o dejo de hacerlo). */
    record Typing(String username, boolean active) implements Event { }

    /** Error dirigido a un unico cliente. */
    record Error(String reason) implements Event { }

    /** Serializa el evento a JSON. */
    default String toJson() {
        return switch (this) {
            case Welcome(String username, String sessionId) -> Json.obj()
                    .put("type", "welcome")
                    .put("username", username)
                    .put("sessionId", sessionId)
                    .build();

            case History(List<Message> messages) -> Json.obj()
                    .put("type", "history")
                    .putRaw("messages", Json.rawArray(messages.stream().map(Message::toJson).toList()))
                    .build();

            case Chat(Message message) -> Json.obj()
                    .put("type", "chat")
                    .putRaw("message", message.toJson())
                    .build();

            case System(String text, long at) -> Json.obj()
                    .put("type", "system")
                    .put("text", text)
                    .put("at", at)
                    .build();

            case Presence(List<String> users) -> Json.obj()
                    .put("type", "presence")
                    .putRaw("users", Json.stringArray(users))
                    .build();

            case Typing(String username, boolean active) -> Json.obj()
                    .put("type", "typing")
                    .put("username", username)
                    .put("active", active)
                    .build();

            case Error(String reason) -> Json.obj()
                    .put("type", "error")
                    .put("reason", reason)
                    .build();
        };
    }
}
