package quickbite.shared;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;

public final class Http {
    public static final String FORM = "application/x-www-form-urlencoded";
    private static final HttpClient CLIENT = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(2)).build();

    public static class Problem extends RuntimeException {
        public final int status;
        public Problem(int status, String message) { super(message); this.status = status; }
    }

    public static void start(Service service, HttpHandler routes) throws IOException {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", service.port()), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/", exchange -> {
            try {
                if (route(exchange).equals("GET /health")) {
                    json(exchange, 200, Map.of("ok", true, "service", service.name().toLowerCase(Locale.ROOT)));
                } else routes.handle(exchange);
            } catch (Problem e) {
                if (path(exchange).startsWith("/internal/")) send(exchange, e.status, "text/plain", e.getMessage());
                else if (!path(exchange).startsWith("/api/") && wantsHtml(exchange)) Html.error(exchange, e);
                else json(exchange, e.status, Map.of("error", e.getMessage()));
            } catch (RuntimeException e) {
                e.printStackTrace();
                send(exchange, 500, "text/plain", "QuickBite could not complete the request.");
            } finally {
                exchange.close();
            }
        });
        server.start();
        System.out.println("[" + service.name().toLowerCase(Locale.ROOT) + "] " + service.url());
    }

    public static String path(HttpExchange exchange) { return exchange.getRequestURI().getPath(); }
    public static String route(HttpExchange exchange) { return exchange.getRequestMethod() + " " + path(exchange); }
    public static Map<String, String> query(HttpExchange exchange) { return Form.decode(exchange.getRequestURI().getRawQuery()); }
    public static Map<String, String> form(HttpExchange exchange) throws IOException { return Form.decode(body(exchange)); }

    public static String body(HttpExchange exchange) throws IOException {
        byte[] bytes = exchange.getRequestBody().readNBytes(32_769);
        if (bytes.length > 32_768) throw new Problem(413, "The request is too large.");
        return new String(bytes, StandardCharsets.UTF_8);
    }

    public static boolean wantsHtml(HttpExchange exchange) {
        var accept = exchange.getRequestHeaders().getFirst("Accept");
        return accept != null && accept.contains("text/html");
    }

    public static void redirect(HttpExchange exchange, String location) throws IOException {
        exchange.getResponseHeaders().set("Location", location);
        exchange.sendResponseHeaders(303, -1);
    }

    public static void json(HttpExchange exchange, int status, Object value) throws IOException {
        send(exchange, status, "application/json", Json.write(value));
    }

    public static void send(HttpExchange exchange, int status, String type, String body) throws IOException {
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        send(exchange, status, type.contains(";") ? type : type + "; charset=utf-8", body.getBytes(StandardCharsets.UTF_8));
    }

    public static void send(HttpExchange exchange, int status, String type, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }

    public static HttpResponse<String> request(Service service, String method, String path, String body,
                                               Map<String, String> headers, int timeout) {
        var request = HttpRequest.newBuilder(URI.create(service.url() + path)).timeout(Duration.ofSeconds(timeout))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        headers.forEach(request::header);
        try {
            return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unavailable(service);
        } catch (IOException e) {
            throw unavailable(service);
        }
    }

    public static Map<String, String> fields(Service service, String method, String path, Map<String, ?> data) {
        var response = request(service, method, path, method.equals("GET") ? null : Form.encode(data),
                Map.of("Content-Type", FORM, "Accept", FORM), 9);
        if (response.statusCode() >= 400) throw new Problem(response.statusCode(), response.body());
        return Form.decode(response.body());
    }

    private static Problem unavailable(Service service) {
        return new Problem(502, service.name() + " is unavailable. Please retry.");
    }
}
