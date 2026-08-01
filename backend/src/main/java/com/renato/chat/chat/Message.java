package com.renato.chat.chat;

import com.renato.chat.json.Json;

import java.time.Instant;
import java.util.UUID;

/**
 * Un mensaje del chat.
 *
 * @param id       identificador asignado por el servidor
 * @param clientId identificador temporal que genero el emisor, para confirmar el envio
 * @param author   nombre visible del autor
 * @param text     contenido
 * @param sentAt   marca de tiempo en milisegundos epoch
 */
public record Message(String id, String clientId, String author, String text, long sentAt) {

    /** Limite de caracteres por mensaje. */
    public static final int MAX_LENGTH = 2000;

    public static Message create(String clientId, String author, String text) {
        return new Message(UUID.randomUUID().toString(), clientId, author, text, Instant.now().toEpochMilli());
    }

    /** Serializa el mensaje como objeto JSON. */
    public String toJson() {
        return Json.obj()
                .put("id", id)
                .put("clientId", clientId)
                .put("author", author)
                .put("text", text)
                .put("sentAt", sentAt)
                .build();
    }
}
