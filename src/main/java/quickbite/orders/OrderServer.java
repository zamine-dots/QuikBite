package quickbite.orders;

import com.sun.net.httpserver.HttpExchange;
import quickbite.orders.Order.Role;
import quickbite.shared.Html;
import quickbite.shared.Http;
import quickbite.shared.Service;

import java.io.IOException;

public final class OrderServer {
    private final OrderService orders = new OrderService();

    public static void main(String[] args) throws IOException {
        Http.start(Service.ORDERS, new OrderServer()::handle);
    }

    private void handle(HttpExchange exchange) throws IOException {
        switch (Http.route(exchange)) {
            case "GET /api/orders" -> Http.json(exchange, 200, orders.list(Role.CUSTOMER).stream()
                    .map(order -> order.data(orders.tracking(order))).toList());
            case "POST /api/orders" -> checkout(exchange);
            case "GET /orders" -> workbench(exchange, Role.CUSTOMER, "My orders");
            case "GET /kitchen" -> workbench(exchange, Role.OWNER, "Kitchen");
            case "GET /courier" -> workbench(exchange, Role.COURIER, "Deliveries");
            case "GET /order" -> orderPage(exchange);
            case "GET /invoice" -> receipt(exchange, true);
            case "GET /payment" -> receipt(exchange, false);
            case "POST /kitchen/status" -> move(exchange, Role.OWNER, "/kitchen");
            case "POST /courier/status" -> move(exchange, Role.COURIER, "/courier");
            case "POST /courier/drive" -> {
                orders.drive(Http.form(exchange).get("id"));
                Http.redirect(exchange, "/courier");
            }
            case "POST /order/refund" -> Http.redirect(exchange, "/order?id=" + orders.refund(Http.form(exchange).get("id")).id);
            case "POST /order/retry" -> Http.redirect(exchange, "/order?id=" + orders.retry(Http.form(exchange).get("id")).id);
            default -> {
                if (exchange.getRequestMethod().equals("GET") && Http.path(exchange).startsWith("/api/orders/")) {
                    var order = orders.find(Http.path(exchange).substring("/api/orders/".length()));
                    Http.json(exchange, 200, order.data(orders.tracking(order)));
                } else throw new Http.Problem(404, "Order route not found.");
            }
        }
    }

    private void checkout(HttpExchange exchange) throws IOException {
        var result = orders.checkout(Http.form(exchange));
        if (Http.wantsHtml(exchange)) Http.redirect(exchange, "/order?id=" + result.order().id);
        else Http.json(exchange, result.created() ? 201 : 200, result.order().data(null));
    }

    private void workbench(HttpExchange exchange, Role role, String title) throws IOException {
        String name = orders.profile(role).get("name");
        Html.page(exchange, 200, title, OrderPages.workbench(role, name, title, orders.list(role)), false);
    }

    private void orderPage(HttpExchange exchange) throws IOException {
        var order = orders.find(Http.query(exchange).get("id"));
        boolean refresh = switch (order.status) {
            case PAID, IN_PREPARATION, READY, OUT_FOR_DELIVERY -> true;
            default -> false;
        };
        Html.page(exchange, 200, "Order details", OrderPages.order(order, orders.tracking(order)), refresh);
    }

    private void receipt(HttpExchange exchange, boolean invoice) throws IOException {
        var order = orders.find(Http.query(exchange).get("id"));
        String title = invoice ? "Invoice" : "Payment history";
        Html.page(exchange, 200, title, OrderPages.receipt(order, orders.receipt(order, invoice), title), false);
    }

    private void move(HttpExchange exchange, Role role, String page) throws IOException {
        var fields = Http.form(exchange);
        orders.move(fields.get("id"), role, fields.get("status"));
        Http.redirect(exchange, page);
    }
}
