package quickbite.orders;

import quickbite.contract.MenuQuote;
import quickbite.contract.Tracking;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

final class Order {
    enum Role {
        CUSTOMER, OWNER, COURIER;
        String path() { return name().toLowerCase(Locale.ROOT); }
    }

    enum Status {
        CREATED("Checkout pending"), PAID("Payment confirmed"), IN_PREPARATION("In preparation"), READY("Ready for pickup"),
        OUT_FOR_DELIVERY("Out for delivery"), DELIVERED("Delivered"), PAYMENT_FAILED("Payment declined"), REFUNDED("Refunded");

        final String label;
        Status(String label) { this.label = label; }
    }

    record Courier(String id, String name) {}

    final String id, address, mode;
    final MenuQuote quote;
    final Map<String, Integer> quantities;
    final Instant created = Instant.now();
    volatile Status status = Status.CREATED;
    volatile Courier courier;

    Order(String id, String address, String mode, MenuQuote quote, Map<String, Integer> quantities) {
        this.id = id;
        this.address = address;
        this.mode = mode;
        this.quote = quote;
        this.quantities = Map.copyOf(quantities);
    }

    Map<String, ?> data(Tracking position) {
        var result = new LinkedHashMap<String, Object>();
        result.put("id", id);
        result.put("restaurantId", quote.restaurantId());
        result.put("restaurantName", quote.restaurantName());
        result.put("address", address);
        result.put("status", status.name());
        result.put("totalMillimes", quote.total());
        result.put("items", quote.items().stream().map(MenuQuote.Line::json).toList());
        result.put("courierName", courier == null ? null : courier.name());
        result.put("tracking", position == null || position.sample() == 0 ? null : position.fields());
        return result;
    }
}
