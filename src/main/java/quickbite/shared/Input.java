package quickbite.shared;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class Input {
    public static int number(String value, int min, int max, String message) {
        try {
            int result = Integer.parseInt(value);
            if (result >= min && result <= max) return result;
        } catch (NumberFormatException ignored) {
            // Use the same message for malformed and out-of-range values.
        }
        throw new Http.Problem(400, message);
    }

    public static String orderId(String input) {
        try {
            if (input != null && input.length() == 36) return UUID.fromString(input).toString();
        } catch (IllegalArgumentException ignored) {
            // The checkout form supplies a UUID.
        }
        throw new Http.Problem(400, "Use a valid order ID.");
    }

    public static Map<String, Integer> quantities(Map<String, String> fields) {
        Map<String, Integer> quantities = new LinkedHashMap<>();
        for (var field : fields.entrySet()) {
            if (!field.getKey().startsWith("qty_")) continue;
            int quantity = number(field.getValue(), 0, 20, "Enter a quantity from 0 to 20.");
            if (quantity != 0) quantities.put(field.getKey().substring(4), quantity);
        }
        if (quantities.isEmpty()) throw new Http.Problem(400, "Choose at least one dish.");
        return quantities;
    }
}
