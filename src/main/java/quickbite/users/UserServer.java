package quickbite.users;

import com.sun.net.httpserver.HttpExchange;
import quickbite.shared.Form;
import quickbite.shared.Http;
import quickbite.shared.Service;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public final class UserServer {
    private record Profile(String id, String name, String role) {
        Map<String, ?> data() { return Map.of("id", id, "name", name, "role", role); }
    }

    private final List<Profile> profiles = List.of(new Profile("amel", "Amel", "customer"),
            new Profile("sami", "Sami", "owner"), new Profile("youssef", "Youssef", "courier"));

    public static void main(String[] args) throws IOException {
        Http.start(Service.USERS, new UserServer()::handle);
    }

    private void handle(HttpExchange exchange) throws IOException {
        if (Http.route(exchange).equals("GET /api/users")) {
            Http.json(exchange, 200, profiles.stream().map(Profile::data).toList());
        } else if (exchange.getRequestMethod().equals("GET") && Http.path(exchange).startsWith("/internal/users/")) {
            String role = Http.path(exchange).substring("/internal/users/".length());
            var profile = profiles.stream().filter(user -> user.role.equals(role)).findFirst()
                    .orElseThrow(() -> new Http.Problem(404, "Demo profile not found."));
            Http.send(exchange, 200, Http.FORM, Form.encode(profile.data()));
        } else throw new Http.Problem(404, "User route not found.");
    }
}
