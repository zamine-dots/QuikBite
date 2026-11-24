package quickbite.orders;

import org.w3c.dom.Element;
import quickbite.contract.Tracking;
import quickbite.orders.Order.Role;
import quickbite.orders.Order.Status;
import quickbite.soap.Soap;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import static quickbite.shared.Html.*;

final class OrderPages {
    static String workbench(Role role, String name, String title, List<Order> orders) {
        var page = new StringBuilder("<div class=\"page-title\"><p class=\"muted\">").append(escape(name))
                .append("</p><h1>").append(title).append("</h1></div>");
        if (role == Role.OWNER) page.append("<p class=\"back\"><a href=\"/kitchen/menu\">Manage menu availability</a></p>");
        page.append("<div class=\"work-list\">");
        if (orders.isEmpty()) page.append("<section class=\"panel\"><h2>No orders yet</h2><p><a href=\"/\">Browse restaurants</a></p></section>");
        for (var order : orders) {
            var step = OrderService.STEPS.get(order.status);
            String actions = "";
            if (step != null && step.role() == role) {
                String route = role == Role.OWNER ? "/kitchen/status" : "/courier/status";
                actions = button(route, step.button(), hidden("id", order.id) + hidden("status", step.next().name()));
            }
            if (role == Role.COURIER && order.status == Status.OUT_FOR_DELIVERY) {
                actions = button("/courier/drive", "Send demo route", hidden("id", order.id)) + actions;
            }
            String items = order.quote.items().stream().map(item -> item.quantity() + " × " + escape(item.name())).collect(Collectors.joining(" · "));
            page.append("""
                    <article class="panel work-order"><div class="spread"><h2>%s</h2><span class="badge">%s</span></div>
                    <p>%s</p><p class="muted">%s</p><div class="actions"><a class="button secondary" href="/order?id=%s">View order</a>%s</div></article>
                    """.formatted(escape(order.quote.restaurantName()), order.status.label, items, money(order.quote.total()), order.id, actions));
        }
        return page.append("</div>").toString();
    }

    static String order(Order order, Tracking tracking) {
        Status status = order.status;
        String items = order.quote.items().stream().map(line -> "<div class=\"spread total-line\"><span>" + line.quantity() + " × " + escape(line.name())
                + "</span><strong>" + money(line.quantity() * line.price()) + "</strong></div>").collect(Collectors.joining());
        String payment = status == Status.CREATED ? "" : "<a class=\"button secondary\" href=\"/payment?id=" + order.id + "\">Payment history</a>";
        if (status != Status.PAYMENT_FAILED && status != Status.CREATED) {
            payment += "<a class=\"button secondary\" href=\"/invoice?id=" + order.id + "\">View invoice</a>";
        }
        if (status == Status.PAID) payment += button("/order/refund", "Request refund", hidden("id", order.id));
        return """
                <a class="back" href="/orders">‹ My orders</a>
                <div class="page-title spread"><h1>%s</h1><span class="badge">%s</span></div>
                <div class="checkout-grid"><div class="detail-list">%s</div><section class="panel"><h2>Order summary</h2>%s
                  <div class="spread total-line"><span>Total</span><strong>%s</strong></div>
                  <dl><dt>Delivery address</dt><dd>%s</dd><dt>Order ID</dt><dd><code>%s</code></dd></dl>
                  <div class="actions">%s</div></section></div>
                """.formatted(escape(order.quote.restaurantName()), status.label, orderProgress(order, status, tracking), items,
                money(order.quote.total()), escape(order.address), order.id, payment);
    }

    private static String orderProgress(Order order, Status status, Tracking tracking) {
        if (status == Status.PAYMENT_FAILED) return "<section class=\"panel\"><h2>The bank declined this payment</h2>"
                + "<p><a href=\"/menu?r=" + order.quote.restaurantId() + "\">Return to the menu</a> to place a new order.</p></section>";
        if (status == Status.CREATED) return "<section class=\"panel\"><h2>Checkout pending</h2>"
                + button("/order/retry", "Retry checkout", hidden("id", order.id)) + "</section>";
        if (status == Status.REFUNDED) return "<section class=\"panel\"><h2>Refund complete</h2><p>See payment history for the refund reference.</p></section>";

        var steps = List.of(Status.PAID, Status.IN_PREPARATION, Status.READY, Status.OUT_FOR_DELIVERY, Status.DELIVERED);
        int current = steps.indexOf(status);
        var timeline = new StringBuilder("<section class=\"panel\"><h2>Order progress</h2><ol class=\"timeline\">");
        for (int i = 0; i < steps.size(); i++) {
            timeline.append(i <= current ? "<li class=\"reached\">" : "<li>").append(steps.get(i).label).append("</li>");
        }
        return timeline.append("</ol></section>").append(trackingPanel(order, tracking)).toString();
    }

    private static String trackingPanel(Order order, Tracking tracking) {
        String latest;
        if (tracking == null) latest = "<p>Tracking is temporarily unavailable.</p>";
        else if (tracking.sample() == 0) latest = "<p>Waiting for the courier’s GPS position.</p>";
        else latest = String.format(Locale.ROOT, """
                <progress aria-label="Demo route progress" max="%d" value="%d"></progress>
                <p><strong>%s</strong></p><p class="muted">GPS %.4f, %.4f</p>
                """, tracking.totalSamples(), tracking.sample(), tracking.eta() == 0 ? "At the drop-off point" : tracking.eta() + " min away",
                tracking.latitude(), tracking.longitude());
        return "<section class=\"panel tracking\"><h2>Delivery tracking</h2><p class=\"muted\">Courier "
                + escape(order.courier.name()) + "</p>" + latest + "</section>";
    }

    static String receipt(Order order, Element info, String title) {
        var details = new StringBuilder("<dt>Payment status</dt><dd>").append(escape(Soap.value(info, "status"))).append("</dd>");
        for (var field : List.of(List.of("invoiceNumber", "Invoice number"), List.of("bankReference", "Bank reference"),
                List.of("chargedAt", "Payment time"), List.of("refundReference", "Refund reference"))) {
            String value = Soap.value(info, field.get(0));
            if (!value.isEmpty()) details.append("<dt>").append(field.get(1)).append("</dt><dd><code>").append(escape(value)).append("</code></dd>");
        }
        return """
                <a class="back" href="/order?id=%s">‹ Order details</a><div class="page-title"><h1>%s</h1></div>
                <section class="panel receipt"><div class="spread"><h2>%s</h2><strong>%s</strong></div><dl>%s</dl></section>
                """.formatted(order.id, title, escape(order.quote.restaurantName()), money(order.quote.total()), details);
    }
}
