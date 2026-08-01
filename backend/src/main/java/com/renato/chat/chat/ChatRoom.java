package com.renato.chat.chat;

import com.renato.chat.ws.WebSocketSession;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * La sala de chat: registro de participantes e historial compartido.
 *
 * <p>Es el unico estado mutable que comparten todos los hilos de conexion, asi que
 * todo aqui es seguro para concurrencia.
 */
public final class ChatRoom {

    /** Cuantos mensajes recientes recibe quien entra. */
    private static final int HISTORY_SIZE = 100;

    private final Map<String, Participant> participants = new ConcurrentHashMap<>();
    private final Deque<Message> history = new ArrayDeque<>();

    /** Un cliente conectado con su nombre ya asignado. */
    private record Participant(String username, WebSocketSession session) { }

    /**
     * Registra a un participante y lo pone al dia.
     *
     * <p>Le envia bienvenida, historial y presencia; al resto le avisa de la entrada.
     *
     * @return el nombre finalmente asignado (puede llevar sufijo si estaba repetido)
     */
    public String join(WebSocketSession session, String requestedName) {
        // Asignar el nombre y registrarlo debe ser atomico: dos personas entrando a la
        // vez con el mismo nombre obtendrian el mismo sufijo si se hiciera por separado.
        String username;
        synchronized (participants) {
            username = uniqueName(sanitize(requestedName));
            participants.put(session.id(), new Participant(username, session));
        }

        session.send(new Event.Welcome(username, session.id()).toJson());
        session.send(new Event.History(snapshotHistory()).toJson());

        broadcast(new Event.System(username + " se unió al chat", Instant.now().toEpochMilli()));
        broadcast(new Event.Presence(usernames()));
        return username;
    }

    /** Da de baja a un participante y avisa al resto. */
    public void leave(WebSocketSession session) {
        Participant gone = participants.remove(session.id());
        if (gone == null) {
            return;
        }
        broadcast(new Event.System(gone.username() + " salió del chat", Instant.now().toEpochMilli()));
        broadcast(new Event.Presence(usernames()));
    }

    /**
     * Publica un mensaje en la sala.
     *
     * @return el mensaje creado, o {@code null} si la sesion no habia entrado o el texto era vacio
     */
    public Message say(WebSocketSession session, String clientId, String rawText) {
        Participant sender = participants.get(session.id());
        if (sender == null) {
            session.send(new Event.Error("Debes enviar 'join' antes de escribir").toJson());
            return null;
        }

        String text = rawText.strip();
        if (text.isEmpty()) {
            return null;
        }
        if (text.length() > Message.MAX_LENGTH) {
            text = text.substring(0, Message.MAX_LENGTH);
        }

        Message message = Message.create(clientId, sender.username(), text);
        remember(message);
        broadcast(new Event.Chat(message));
        return message;
    }

    /** Propaga el indicador de "escribiendo" a los demas participantes. */
    public void typing(WebSocketSession session, boolean active) {
        Participant sender = participants.get(session.id());
        if (sender == null) {
            return;
        }
        String payload = new Event.Typing(sender.username(), active).toJson();
        for (Participant participant : participants.values()) {
            if (!participant.session().id().equals(session.id())) {
                participant.session().send(payload);
            }
        }
    }

    /** Envia un evento a todos los participantes conectados. */
    public void broadcast(Event event) {
        String payload = event.toJson();
        for (Participant participant : participants.values()) {
            participant.session().send(payload);
        }
    }

    public int size() {
        return participants.size();
    }

    /** Nombres conectados, en orden alfabetico para que la UI no baile. */
    public List<String> usernames() {
        return participants.values().stream()
                .map(Participant::username)
                .sorted(Comparator.naturalOrder())
                .toList();
    }

    private void remember(Message message) {
        synchronized (history) {
            history.addLast(message);
            while (history.size() > HISTORY_SIZE) {
                history.removeFirst();
            }
        }
    }

    private List<Message> snapshotHistory() {
        synchronized (history) {
            return new ArrayList<>(history);
        }
    }

    /** Recorta, limita y sustituye por un valor por defecto si el nombre viene vacio. */
    private static String sanitize(String requested) {
        String clean = requested == null ? "" : requested.strip().replaceAll("\\s+", " ");
        if (clean.isEmpty()) {
            return "Anónimo";
        }
        return clean.length() > 24 ? clean.substring(0, 24) : clean;
    }

    /** Evita nombres duplicados anadiendo un sufijo numerico. */
    private String uniqueName(String base) {
        List<String> taken = usernames();
        if (!taken.contains(base)) {
            return base;
        }
        for (int suffix = 2; suffix < 1000; suffix++) {
            String candidate = base + " (" + suffix + ")";
            if (!taken.contains(candidate)) {
                return candidate;
            }
        }
        return base + " (" + java.util.UUID.randomUUID().toString().substring(0, 4) + ")";
    }
}
