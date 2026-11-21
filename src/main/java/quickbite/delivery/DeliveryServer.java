package quickbite.delivery;

import com.sun.net.httpserver.HttpExchange;
import quickbite.contract.Tracking;
import quickbite.shared.Form;
import quickbite.shared.Http;
import quickbite.shared.Input;
import quickbite.shared.Service;

import java.io.IOException;

public final class DeliveryServer {
    private final DeliveryService delivery = new DeliveryService();

    public static void main(String[] args) throws IOException {
        Http.start(Service.DELIVERY, new DeliveryServer()::handle);
    }

    private void handle(HttpExchange exchange) throws IOException {
        String path = Http.path(exchange);
        String method = exchange.getRequestMethod();
        if (Http.route(exchange).equals("POST /internal/deliveries")) {
            var form = Http.form(exchange);
            fields(exchange, delivery.assign(Input.orderId(form.get("orderId")), form.get("courierId"), form.get("courier")));
            return;
        }
        if (path.startsWith("/api/deliveries/")) {
            var parts = path.substring("/api/deliveries/".length()).split("/", -1);
            String id = Input.orderId(parts[0]);
            if (method.equals("GET") && parts.length == 1) {
                Http.json(exchange, 200, delivery.tracking(id).fields());
                return;
            }
            if (method.equals("POST") && parts.length == 2 && parts[1].equals("position")) {
                var form = Http.form(exchange);
                var position = delivery.position(id, form.get("courierId"), coordinate(form.get("latitude")), coordinate(form.get("longitude")));
                Http.json(exchange, 200, position.fields());
                return;
            }
        }
        if (path.startsWith("/internal/deliveries/")) {
            var parts = path.substring("/internal/deliveries/".length()).split("/", -1);
            String id = Input.orderId(parts[0]);
            if (method.equals("GET") && parts.length == 1) {
                fields(exchange, delivery.tracking(id));
                return;
            }
            if (method.equals("POST") && parts.length == 2) {
                var form = Http.form(exchange);
                var tracking = switch (parts[1]) {
                    case "state" -> delivery.setActive(id, Boolean.parseBoolean(form.get("active")));
                    case "route" -> delivery.drive(id, form.get("courierId"));
                    default -> throw new Http.Problem(404, "Delivery route not found.");
                };
                fields(exchange, tracking);
                return;
            }
        }
        throw new Http.Problem(404, "Delivery route not found.");
    }

    private static void fields(HttpExchange exchange, Tracking tracking) throws IOException {
        Http.send(exchange, 200, Http.FORM, Form.encode(tracking.fields()));
    }

    private static double coordinate(String value) {
        try {
            if (value != null) return Double.parseDouble(value);
        } catch (NumberFormatException ignored) {
            // Return a normal validation error for malformed coordinates.
        }
        throw new Http.Problem(400, "Enter valid GPS coordinates.");
    }
}
