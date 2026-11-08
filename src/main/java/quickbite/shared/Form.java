package quickbite.shared;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

public final class Form {
    public static Map<String, String> decode(String encoded) {
        Map<String, String> fields = new LinkedHashMap<>();
        if (encoded == null || encoded.isBlank()) return fields;
        try {
            for (String pair : encoded.split("&")) {
                String[] entry = pair.split("=", 2);
                fields.put(URLDecoder.decode(entry[0], StandardCharsets.UTF_8),
                        entry.length == 2 ? URLDecoder.decode(entry[1], StandardCharsets.UTF_8) : "");
            }
        } catch (IllegalArgumentException e) {
            throw new Http.Problem(400, "Invalid form data.");
        }
        return fields;
    }

    public static String encode(Map<String, ?> fields) {
        return fields.entrySet().stream().map(entry -> encode(entry.getKey()) + "=" + encode(entry.getValue().toString()))
                .collect(Collectors.joining("&"));
    }

    private static String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }
}
