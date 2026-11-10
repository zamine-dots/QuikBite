package quickbite.contract;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record MenuQuote(String restaurantId, String restaurantName, List<Line> items) {
    public MenuQuote { items = List.copyOf(items); }

    public record Line(String id, String name, int quantity, int price) {
        public Map<String, ?> json() {
            return Map.of("itemId", id, "name", name, "quantity", quantity, "priceMillimes", price);
        }
    }

    public int total() { return items.stream().mapToInt(line -> line.quantity * line.price).sum(); }

    public Map<String, ?> fields() {
        var data = new LinkedHashMap<String, Object>();
        data.put("restaurantId", restaurantId);
        data.put("restaurantName", restaurantName);
        data.put("itemCount", items.size());
        for (int i = 0; i < items.size(); i++) {
            var item = items.get(i);
            data.put("id" + i, item.id);
            data.put("name" + i, item.name);
            data.put("quantity" + i, item.quantity);
            data.put("price" + i, item.price);
        }
        return data;
    }

    public static MenuQuote read(Map<String, String> data) {
        var items = new ArrayList<Line>();
        int size = Integer.parseInt(data.get("itemCount"));
        for (int i = 0; i < size; i++) {
            items.add(new Line(data.get("id" + i), data.get("name" + i), Integer.parseInt(data.get("quantity" + i)),
                    Integer.parseInt(data.get("price" + i))));
        }
        return new MenuQuote(data.get("restaurantId"), data.get("restaurantName"), items);
    }
}
