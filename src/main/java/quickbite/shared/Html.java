package quickbite.shared;

import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.util.Locale;

public final class Html {
    public static void page(HttpExchange request, int status, String title, String content, boolean refresh) throws IOException {
        String page = """
                <!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
                <title>%s · QuickBite</title><link rel="stylesheet" href="/assets/quickbite.css">%s</head><body>
                <header><div class="container topbar"><a class="brand" href="/"><span>Q</span>QuickBite.</a>
                  <nav aria-label="Demo views"><a href="/">Restaurants</a><a href="/orders">My orders</a>
                  <a href="/kitchen">Kitchen</a><a href="/courier">Courier</a></nav></div></header>
                <main class="container">%s</main><footer><div class="container">QuickBite · Food delivery demo</div></footer></body></html>
                """.formatted(escape(title), refresh ? "<meta http-equiv=\"refresh\" content=\"2\">" : "", content);
        Http.send(request, status, "text/html", page);
    }

    static void error(HttpExchange request, Http.Problem error) throws IOException {
        page(request, error.status, "QuickBite", """
                <section class="panel"><h1>That action could not be completed</h1><p>%s</p>
                <p><a class="button" href="/">Browse restaurants</a> <a class="secondary button" href="/orders">My orders</a></p></section>
                """.formatted(escape(error.getMessage())), false);
    }

    public static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    public static String money(int millimes) {
        return String.format(Locale.ROOT, "%d.%03d TND", millimes / 1000, millimes % 1000);
    }

    public static String hidden(String field, Object value) {
        return "<input type=\"hidden\" name=\"" + field + "\" value=\"" + escape(value.toString()) + "\">";
    }

    public static String button(String route, String label, String fields) {
        return "<form method=\"post\" action=\"" + route + "\">" + fields + "<button>" + label + "</button></form>";
    }
}
