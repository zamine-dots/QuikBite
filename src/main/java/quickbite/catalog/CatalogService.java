package quickbite.catalog;

import quickbite.contract.MenuQuote;
import quickbite.shared.Http;
import quickbite.shared.Input;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class CatalogService {
    static final class Dish {
        final String id, name, description;
        final int price;
        volatile boolean available;

        Dish(String id, String name, String description, int price, boolean available) {
            this.id = id;
            this.name = name;
            this.description = description;
            this.price = price;
            this.available = available;
        }

        Map<String, ?> data() {
            return Map.of("id", id, "name", name, "priceMillimes", price, "available", available);
        }
    }

    record Restaurant(String id, String name, String cuisine, String area, int minutes, String image, List<Dish> menu) {
        Map<String, ?> data() {
            return Map.of("id", id, "name", name, "cuisine", cuisine, "area", area, "minutes", minutes,
                    "menu", menu.stream().map(Dish::data).toList());
        }
    }

    final List<Restaurant> restaurants = List.of(
            new Restaurant("medina", "Bab El Medina", "Tunisian", "La Médina", 25, "medina", List.of(
                    new Dish("couscous", "Chicken couscous", "Semolina, chickpeas, peppers and spiced chicken.", 19_500, true),
                    new Dish("brik", "Brik à l’œuf", "Crisp pastry with egg, tuna, parsley and lemon.", 7_500, true),
                    new Dish("salata", "Slata mechouia", "Roasted peppers, tomatoes and olives.", 9_000, false))),
            new Restaurant("pizza", "Oven & Olive", "Pizza", "Lafayette", 30, "pizza", List.of(
                    new Dish("margherita", "Margherita", "Tomato, mozzarella, basil and olive oil.", 16_000, true),
                    new Dish("knots", "Garlic knots", "Warm knots brushed with garlic butter.", 6_500, true))),
            new Restaurant("grill", "The Corner Grill", "Burgers", "Centre Ville", 20, "grill", List.of(
                    new Dish("burger", "Classic smash burger", "Beef, cheddar, pickles and house sauce.", 18_500, true),
                    new Dish("fries", "Seasoned fries", "Fries tossed with paprika and sea salt.", 5_500, true))));

    Restaurant find(String id) {
        return restaurants.stream().filter(r -> r.id.equals(id)).findFirst()
                .orElseThrow(() -> new Http.Problem(404, "Restaurant not found."));
    }

    synchronized MenuQuote quote(Map<String, String> form) {
        var restaurant = find(form.get("restaurant"));
        var quantities = Input.quantities(form);
        var lines = new ArrayList<MenuQuote.Line>();
        for (var dish : restaurant.menu) {
            var quantity = quantities.remove(dish.id);
            if (quantity == null) continue;
            if (!dish.available) throw new Http.Problem(409, dish.name + " is sold out.");
            lines.add(new MenuQuote.Line(dish.id, dish.name, quantity, dish.price));
        }
        if (!quantities.isEmpty()) throw new Http.Problem(400, "Choose dishes from the selected restaurant.");
        return new MenuQuote(restaurant.id, restaurant.name, lines);
    }

    synchronized void toggle(String restaurantId, String dishId) {
        var dish = find(restaurantId).menu.stream().filter(d -> d.id.equals(dishId)).findFirst()
                .orElseThrow(() -> new Http.Problem(404, "Dish not found."));
        dish.available = !dish.available;
    }
}
