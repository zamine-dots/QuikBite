package quickbite.contract;

import java.util.Map;

public record Tracking(String courier, boolean active, int sample, int totalSamples, double latitude, double longitude, int eta) {
    public Map<String, ?> fields() {
        return Map.of("courier", courier, "active", active, "sample", sample, "totalSamples", totalSamples,
                "latitude", latitude, "longitude", longitude, "etaMinutes", eta);
    }

    public static Tracking read(Map<String, String> data) {
        return new Tracking(data.get("courier"), Boolean.parseBoolean(data.get("active")), Integer.parseInt(data.get("sample")),
                Integer.parseInt(data.get("totalSamples")), Double.parseDouble(data.get("latitude")),
                Double.parseDouble(data.get("longitude")), Integer.parseInt(data.get("etaMinutes")));
    }
}
