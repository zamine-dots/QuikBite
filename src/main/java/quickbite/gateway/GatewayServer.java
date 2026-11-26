package quickbite.gateway;

import com.sun.net.httpserver.HttpExchange;
import quickbite.shared.Http;
import quickbite.shared.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

public final class GatewayServer {
    public static void main(String[] args) throws IOException {
        Http.start(Service.GATEWAY, GatewayServer::handle);
    }

    private static void handle(HttpExchange exchange) throws IOException {
        String path = Http.path(exchange);
        if (path.startsWith("/assets/") && exchange.getRequestMethod().equals("GET")) {
            asset(exchange, path.substring("/assets/".length()));
            return;
        }
        Service service = destination(path);
        String method = exchange.getRequestMethod();
        String input = method.equals("GET") || method.equals("HEAD") ? null : Http.body(exchange);
        var headers = Map.of("Accept", exchange.getRequestHeaders().getFirst("Accept") == null ? "*/*" : exchange.getRequestHeaders().getFirst("Accept"),
                "Content-Type", exchange.getRequestHeaders().getFirst("Content-Type") == null ? Http.FORM : exchange.getRequestHeaders().getFirst("Content-Type"));
        var reply = Http.request(service, method, exchange.getRequestURI().toASCIIString(), input, headers, 20);
        if (reply.statusCode() == 303) Http.redirect(exchange, reply.headers().firstValue("Location").orElse("/"));
        else Http.send(exchange, reply.statusCode(), reply.headers().firstValue("Content-Type").orElse("text/plain"), reply.body());
    }

    private static Service destination(String path) {
        if (path.equals("/") || path.equals("/menu") || path.equals("/kitchen/menu") || path.equals("/kitchen/availability")
                || path.equals("/api/catalog/restaurants")) return Service.CATALOG;
        if (path.equals("/api/users")) return Service.USERS;
        if (path.equals("/soap")) return Service.PAYMENT;
        if (path.startsWith("/api/deliveries/")) return Service.DELIVERY;
        if (path.equals("/api/orders") || path.startsWith("/api/orders/") || path.equals("/order") || path.startsWith("/order/")
                || path.equals("/orders") || path.equals("/kitchen") || path.equals("/kitchen/status")
                || path.equals("/courier") || path.startsWith("/courier/") || path.equals("/invoice") || path.equals("/payment")) return Service.ORDERS;
        throw new Http.Problem(404, "Page not found.");
    }

    private static void asset(HttpExchange exchange, String name) throws IOException {
        if (!name.matches("[a-z-]+\\.(css|webp|woff2)")) throw new Http.Problem(404, "File not found.");
        var file = Path.of("assets", name);
        if (!Files.isRegularFile(file)) throw new Http.Problem(404, "File not found.");
        String type = name.endsWith(".css") ? "text/css; charset=utf-8" : name.endsWith(".webp") ? "image/webp" : "font/woff2";
        Http.send(exchange, 200, type, Files.readAllBytes(file));
    }
}
