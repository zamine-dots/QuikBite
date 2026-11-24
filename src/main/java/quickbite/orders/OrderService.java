package quickbite.orders;

import org.w3c.dom.Element;
import quickbite.contract.MenuQuote;
import quickbite.contract.Tracking;
import quickbite.orders.Order.Role;
import quickbite.orders.Order.Status;
import quickbite.shared.Http;
import quickbite.shared.Input;
import quickbite.shared.Service;
import quickbite.soap.Soap;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static quickbite.soap.Soap.field;

final class OrderService {
    record Step(Role role, Status next, String button) {}
    static final Map<Status, Step> STEPS = Map.of(
            Status.PAID, new Step(Role.OWNER, Status.IN_PREPARATION, "Start preparation"),
            Status.IN_PREPARATION, new Step(Role.OWNER, Status.READY, "Mark ready"),
            Status.READY, new Step(Role.COURIER, Status.OUT_FOR_DELIVERY, "Pick up order"),
            Status.OUT_FOR_DELIVERY, new Step(Role.COURIER, Status.DELIVERED, "Mark delivered"));

    record Checkout(Order order, boolean created) {}
    private final Map<String, Order> records = new ConcurrentHashMap<>();

    synchronized Checkout checkout(Map<String, String> form) {
        String id = form.containsKey("checkoutId") ? Input.orderId(form.get("checkoutId")) : UUID.randomUUID().toString();
        String restaurant = form.getOrDefault("restaurant", "");
        String address = form.getOrDefault("address", "").strip();
        String mode = form.getOrDefault("payment", "approve");
        if (address.isEmpty() || address.length() > 120) throw new Http.Problem(400, "Enter a delivery address of up to 120 characters.");
        if (!mode.equals("approve") && !mode.equals("decline")) throw new Http.Problem(400, "Choose a demo payment outcome.");

        var quantities = Input.quantities(form);
        var previous = records.get(id);
        if (previous != null) {
            if (!previous.quote.restaurantId().equals(restaurant) || !previous.address.equals(address)
                    || !previous.mode.equals(mode) || !previous.quantities.equals(quantities)) {
                throw new Http.Problem(409, "This checkout ID belongs to a different order.");
            }
            complete(previous);
            return new Checkout(previous, false);
        }

        var request = new LinkedHashMap<String, Object>();
        request.put("restaurant", restaurant);
        quantities.forEach((dish, quantity) -> request.put("qty_" + dish, quantity));
        var quote = MenuQuote.read(Http.fields(Service.CATALOG, "POST", "/internal/quotes", request));
        var order = new Order(id, address, mode, quote, quantities);
        records.put(order.id, order);
        complete(order);
        return new Checkout(order, true);
    }

    synchronized Order retry(String id) {
        var order = find(id);
        complete(order);
        return order;
    }

    private void complete(Order order) {
        if (order.status != Status.CREATED) return;
        try {
            Soap.call(Soap.PAYMENT, "Charge", field("orderId", order.id) + field("amountMillimes", order.quote.total()) + field("mode", order.mode));
        } catch (Soap.Fault e) {
            if (!e.code.equals("PAYMENT_DECLINED")) throw e;
            order.status = Status.PAYMENT_FAILED;
            return;
        }
        var courier = profile(Role.COURIER);
        Http.fields(Service.DELIVERY, "POST", "/internal/deliveries",
                Map.of("orderId", order.id, "courierId", courier.get("id"), "courier", courier.get("name")));
        order.courier = new Order.Courier(courier.get("id"), courier.get("name"));
        order.status = Status.PAID;
    }

    Order find(String id) {
        var order = records.get(Input.orderId(id));
        if (order == null) throw new Http.Problem(404, "Order not found.");
        return order;
    }

    List<Order> list(Role role) {
        return records.values().stream().filter(order -> switch (role) {
            case CUSTOMER -> true;
            case OWNER -> order.status != Status.CREATED && order.status != Status.PAYMENT_FAILED;
            case COURIER -> order.courier != null && order.status != Status.REFUNDED;
        }).sorted(Comparator.comparing((Order order) -> order.created).reversed()).toList();
    }

    synchronized void move(String id, Role role, String next) {
        var order = find(id);
        var step = STEPS.get(order.status);
        if (step == null || role != step.role || !step.next.name().equals(next)) {
            throw new Http.Problem(409, "This role cannot make that change at the current step.");
        }
        if (step.next == Status.OUT_FOR_DELIVERY || step.next == Status.DELIVERED) {
            Http.fields(Service.DELIVERY, "POST", deliveryPath(order) + "/state", Map.of("active", step.next == Status.OUT_FOR_DELIVERY));
        }
        order.status = step.next;
    }

    synchronized Order refund(String id) {
        var order = find(id);
        if (order.status == Status.REFUNDED) return order;
        if (order.status != Status.PAID) throw new Http.Problem(409, "Refunds are available before preparation.");
        Soap.call(Soap.PAYMENT, "Refund", field("orderId", order.id));
        order.status = Status.REFUNDED;
        return order;
    }

    void drive(String id) {
        var order = find(id);
        if (order.status != Status.OUT_FOR_DELIVERY) throw new Http.Problem(409, "Pick up the order before sending GPS positions.");
        Http.fields(Service.DELIVERY, "POST", deliveryPath(order) + "/route", Map.of("courierId", order.courier.id()));
    }

    Tracking tracking(Order order) {
        if (order.courier == null || order.status == Status.REFUNDED) return null;
        try {
            return Tracking.read(Http.fields(Service.DELIVERY, "GET", deliveryPath(order), Map.of()));
        } catch (Http.Problem e) {
            if (e.status == 404 || e.status >= 500) return null;
            throw e;
        }
    }

    Element receipt(Order order, boolean invoice) {
        return Soap.call(Soap.PAYMENT, invoice ? "GetInvoice" : "GetTransactions", field("orderId", order.id));
    }

    Map<String, String> profile(Role role) {
        return Http.fields(Service.USERS, "GET", "/internal/users/" + role.path(), Map.of());
    }

    private static String deliveryPath(Order order) { return "/internal/deliveries/" + order.id; }
}
