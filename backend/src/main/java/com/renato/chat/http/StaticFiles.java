package com.renato.chat.http;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * Servidor de archivos estaticos sobre el mismo socket que atiende los WebSockets.
 *
 * <p>Gracias a esto el telefono solo necesita abrir {@code http://<ip-del-equipo>:8080}
 * y todo (UI y chat) viaja por el mismo puerto, sin CORS ni configuracion extra.
 */
public final class StaticFiles {

    private static final Map<String, String> CONTENT_TYPES = Map.ofEntries(
            Map.entry("html", "text/html; charset=utf-8"),
            Map.entry("js", "text/javascript; charset=utf-8"),
            Map.entry("mjs", "text/javascript; charset=utf-8"),
            Map.entry("css", "text/css; charset=utf-8"),
            Map.entry("json", "application/json; charset=utf-8"),
            Map.entry("svg", "image/svg+xml"),
            Map.entry("png", "image/png"),
            Map.entry("jpg", "image/jpeg"),
            Map.entry("jpeg", "image/jpeg"),
            Map.entry("webp", "image/webp"),
            Map.entry("ico", "image/x-icon"),
            Map.entry("woff2", "font/woff2"),
            Map.entry("webmanifest", "application/manifest+json"));

    private final Path root;

    public StaticFiles(Path root) {
        this.root = root.toAbsolutePath().normalize();
    }

    /** Atiende una peticion HTTP normal (no WebSocket). */
    public void serve(HttpRequest request, OutputStream out) throws IOException {
        if (!request.method().equals("GET") && !request.method().equals("HEAD")) {
            sendText(out, 405, "Method Not Allowed", "Solo se admiten GET y HEAD.");
            return;
        }

        if (!Files.isDirectory(root)) {
            sendText(out, 503, "Service Unavailable", """
                    El backend esta corriendo, pero no encuentra la UI compilada en:
                      %s

                    Opciones:
                      1) Compila el frontend:  cd frontend && npm install && npm run build
                      2) O usa el servidor de desarrollo de Vite: cd frontend && npm run dev
                         (en ese caso abre http://localhost:5173 y este puerto solo sirve el WebSocket)
                    """.formatted(root));
            return;
        }

        Path file = resolve(request.pathOnly());
        if (file == null) {
            sendText(out, 404, "Not Found", "Recurso no encontrado.");
            return;
        }

        byte[] body = Files.readAllBytes(file);
        var head = new StringBuilder();
        head.append("HTTP/1.1 200 OK\r\n")
                .append("Content-Type: ").append(contentTypeOf(file)).append("\r\n")
                .append("Content-Length: ").append(body.length).append("\r\n")
                .append("Cache-Control: no-cache\r\n")
                .append("Connection: close\r\n\r\n");

        out.write(head.toString().getBytes(StandardCharsets.UTF_8));
        if (!request.method().equals("HEAD")) {
            out.write(body);
        }
        out.flush();
    }

    /**
     * Traduce una ruta URL a un archivo dentro de la raiz web.
     *
     * @return el archivo a servir, o {@code null} si no existe
     */
    private Path resolve(String urlPath) {
        String relative = urlPath.equals("/") ? "index.html" : urlPath.substring(1);
        Path candidate = root.resolve(relative).normalize();

        // Defensa contra path traversal (../../etc/passwd): el resultado debe seguir
        // dentro de la raiz web.
        if (!candidate.startsWith(root)) {
            return null;
        }
        if (Files.isRegularFile(candidate)) {
            return candidate;
        }

        // Fallback tipo SPA: una ruta de navegacion (sin extension) devuelve index.html.
        // Un asset inexistente (.js, .css) debe seguir dando 404 y no HTML disfrazado.
        if (candidate.getFileName().toString().indexOf('.') >= 0) {
            return null;
        }
        Path index = root.resolve("index.html");
        return Files.isRegularFile(index) ? index : null;
    }

    private static String contentTypeOf(Path file) {
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String extension = dot >= 0 ? name.substring(dot + 1).toLowerCase(java.util.Locale.ROOT) : "";
        return CONTENT_TYPES.getOrDefault(extension, "application/octet-stream");
    }

    /** Envia una respuesta de texto plano con el codigo indicado. */
    public static void sendText(OutputStream out, int status, String reason, String body) throws IOException {
        byte[] payload = body.getBytes(StandardCharsets.UTF_8);
        String head = "HTTP/1.1 " + status + " " + reason + "\r\n"
                + "Content-Type: text/plain; charset=utf-8\r\n"
                + "Content-Length: " + payload.length + "\r\n"
                + "Connection: close\r\n\r\n";
        out.write(head.getBytes(StandardCharsets.UTF_8));
        out.write(payload);
        out.flush();
    }
}
