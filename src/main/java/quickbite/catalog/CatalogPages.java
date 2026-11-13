package quickbite.catalog;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import static quickbite.shared.Html.*;

final class CatalogPages {
    static String restaurants(List<CatalogService.Restaurant> restaurants) {
        String cards = restaurants.stream().map(restaurant -> """
                <article class="panel restaurant"><img src="/assets/%s.webp" alt="">
                  <div><p class="muted">%s · %s · %d min</p><h3>%s</h3>
                  <a class="button secondary" href="/menu?r=%s">View menu <span class="sr-only">for %s</span> ↗</a></div>
                </article>
                """.formatted(restaurant.image(), escape(restaurant.cuisine()), escape(restaurant.area()), restaurant.minutes(),
                escape(restaurant.name()), restaurant.id(), escape(restaurant.name()))).collect(Collectors.joining());
        return """
                <section class="hero"><div><p>Tunis, Tunisia</p><h1>Good food.<br><em>Delivered.</em></h1>
                  <a class="button" href="#restaurants">Browse restaurants ↓</a></div>
                  <img src="/assets/hero.webp" alt=""></section>
                <section id="restaurants"><h2>Restaurants near you</h2><div class="restaurant-grid">%s</div></section>
                """.formatted(cards);
    }

    static String menu(CatalogService.Restaurant restaurant) {
        var dishes = new StringBuilder();
        for (var dish : restaurant.menu()) {
            String quantity = dish.available ? """
                    <label class="quantity"><span>Quantity</span><input type="number" name="qty_%s" aria-label="Quantity for %s"
                    min="0" max="20" value="0" required></label>
                    """.formatted(dish.id, escape(dish.name)) : "<span class=\"badge\">Sold out</span>";
            dishes.append("""
                    <article class="menu-line"><div><h3>%s</h3><p class="muted">%s</p><strong>%s</strong></div>%s</article>
                    """.formatted(escape(dish.name), escape(dish.description), money(dish.price), quantity));
        }
        return """
                <a class="back" href="/">‹ All restaurants</a>
                <div class="page-title"><p class="muted">%s · %s</p><h1>%s</h1></div>
                <form class="checkout-grid" method="post" action="/api/orders">
                  %s%s<section class="panel"><h2>Menu</h2>%s</section>
                  <section class="panel"><h2>Checkout</h2>
                    <label>Delivery address<input name="address" maxlength="120" required placeholder="Avenue Habib Bourguiba, Tunis"></label>
                    <label>Demo payment<select name="payment"><option value="approve">Approve payment</option>
                      <option value="decline">Decline payment</option></select></label>
                    <button type="submit">Place order</button>
                  </section>
                </form>
                """.formatted(escape(restaurant.cuisine()), escape(restaurant.area()), escape(restaurant.name()),
                hidden("restaurant", restaurant.id()), hidden("checkoutId", UUID.randomUUID()), dishes);
    }

    static String availability(List<CatalogService.Restaurant> restaurants) {
        var content = new StringBuilder("<a class=\"back\" href=\"/kitchen\">‹ Kitchen</a>"
                + "<div class=\"page-title\"><h1>Menu availability</h1></div><section class=\"panel\">");
        for (var restaurant : restaurants) {
            content.append("<details open><summary>").append(escape(restaurant.name())).append("</summary>");
            for (var dish : restaurant.menu()) {
                String fields = hidden("restaurant", restaurant.id()) + hidden("dish", dish.id);
                content.append("<div class=\"menu-line\"><span>").append(escape(dish.name)).append(" · ")
                        .append(dish.available ? "Available" : "Sold out").append("</span>")
                        .append(button("/kitchen/availability", dish.available ? "Mark sold out" : "Mark available", fields)).append("</div>");
            }
            content.append("</details>");
        }
        return content.append("</section>").toString();
    }
}
