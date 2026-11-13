package quickbite.catalog;

import com.sun.net.httpserver.HttpExchange;
import quickbite.shared.Form;
import quickbite.shared.Html;
import quickbite.shared.Http;
import quickbite.shared.Service;

import java.io.IOException;

public final class CatalogServer {
    private final CatalogService catalog = new CatalogService();

    public static void main(String[] args) throws IOException {
        Http.start(Service.CATALOG, new CatalogServer()::handle);
    }

    private void handle(HttpExchange exchange) throws IOException {
        switch (Http.route(exchange)) {
            case "GET /" -> Html.page(exchange, 200, "Food delivery in Tunis", CatalogPages.restaurants(catalog.restaurants), false);
            case "GET /menu" -> {
                var restaurant = catalog.find(Http.query(exchange).get("r"));
                Html.page(exchange, 200, restaurant.name(), CatalogPages.menu(restaurant), false);
            }
            case "GET /kitchen/menu" -> Html.page(exchange, 200, "Menu availability", CatalogPages.availability(catalog.restaurants), false);
            case "POST /kitchen/availability" -> {
                var form = Http.form(exchange);
                catalog.toggle(form.get("restaurant"), form.get("dish"));
                Http.redirect(exchange, "/kitchen/menu");
            }
            case "GET /api/catalog/restaurants" -> Http.json(exchange, 200, catalog.restaurants.stream().map(CatalogService.Restaurant::data).toList());
            case "POST /internal/quotes" -> Http.send(exchange, 200, Http.FORM, Form.encode(catalog.quote(Http.form(exchange)).fields()));
            default -> throw new Http.Problem(404, "Catalog route not found.");
        }
    }
}
