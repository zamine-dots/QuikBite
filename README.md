# QuickBite SOA

QuickBite is a plain Java project by Koussay NEFZI and Amine ZOBAA. Its gateway and services run in separate processes and communicate over HTTP. Each service owns its data for the current demo run.

## Run it

Use JDK 17 or newer. The Bash starter compiles the source with `javac` and launches each Java service.

```bash
cd ~/Projects/quickbite
./run.sh
```

Open [the demo at 127.0.0.1:8100](http://127.0.0.1:8100). Press **Ctrl+C** to stop the starter and its services. An argument sets the first port, so `./run.sh 18100` uses ports 18100–18106.

## Source layout

The Java packages are under `src/main/java/quickbite/`.

| Package | Java entry point | Port | Responsibility |
| --- | --- | --- | --- |
| `gateway` | `GatewayServer.java` | 8100 | Routes requests and serves styles and images. |
| `users` | `UserServer.java` | 8101 | Returns seeded classroom profiles over REST. |
| `catalog` | `CatalogServer.java` | 8102 | Owns menus, availability and checkout quotes. |
| `orders` | `OrderServer.java` | 8103 | Coordinates checkout and controls status changes. |
| `payment` | `PaymentServer.java` | 8104 | Stores payment decisions, invoices and refunds. |
| `delivery` | `DeliveryServer.java` | 8105 | Owns courier assignments, GPS points and ETA. |
| `bank` | `BankServer.java` | 8106 | Simulates SOAP authorizations and reversals. |

Read `orders/OrderService.java` to follow checkout. The `*Server.java` files map routes to methods. `contract/` contains the quote and tracking data formats. `shared/` and `soap/` handle HTTP, HTML and SOAP for the services.

You can also start a single service. Run these commands from the project folder to try Catalog independently.

```bash
mkdir -p build/classes
find src/main/java -name '*.java' | sort > build/sources.txt
javac --release 17 -encoding UTF-8 -d build/classes @build/sources.txt
java -Dquickbite.port=18100 -cp build/classes quickbite.catalog.CatalogServer
```

Catalog then serves JSON at [127.0.0.1:18102/api/catalog/restaurants](http://127.0.0.1:18102/api/catalog/restaurants).

## Demo one order

1. In **Restaurants**, open **Bab El Medina**. Set **Chicken couscous** to `1`, enter `Avenue Habib Bourguiba, Tunis`, and choose **Place order**.
2. Open **Kitchen** in another tab. Select **Start preparation**, then **Mark ready**. **Manage menu availability** opens the Catalog page for the owner.
3. In a third tab, open **Courier**. Choose **Pick up order**, then **Send demo route**. Watch the customer page update. When the courier page returns, choose **Mark delivered**.
4. Open **View invoice** or **Payment history** on the customer order. Try a decline on another checkout, or request a refund on an approved order before kitchen preparation.

The role pages act as seeded demo users. The stores live in each service’s memory. The bank simulates its decisions, and the Delivery Service accepts GPS updates through REST using sample coordinates for the demo route.

- [HTTP endpoints and service contracts](contracts/HTTP.md)
- [SOA blueprint](docs/BLUEPRINT.md)
- [Explanation PDF and presentation guide](docs/QuickBite_Explanation.pdf)
- [Photo and font credits](docs/ASSETS.md)
