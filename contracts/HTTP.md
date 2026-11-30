# QuickBite service contracts

The services bind to `127.0.0.1`. All expose `GET /health`. These routes apply to the default starter ports.

## Public REST at port 8100

| Method and path | Request | Response |
| --- | --- | --- |
| `GET /api/users` | — | Demo profiles as JSON. |
| `GET /api/catalog/restaurants` | — | Restaurants and their menus as JSON. |
| `POST /api/orders` | Form fields `restaurant`, `address`, `qty_DISH_ID`, and optional `payment` and `checkoutId`. | Order as JSON. A new order returns `201`, and replaying a checkout returns `200` with the saved ID. Browser submissions redirect to the order page. |
| `GET /api/orders` | — | Saved orders and their statuses. |
| `GET /api/orders/{id}` | — | One order with its live tracking data when available. |
| `GET /api/deliveries/{id}` | — | Assignment and latest tracking sample. |
| `POST /api/deliveries/{id}/position` | Form fields `courierId`, `latitude`, `longitude`. | Updated tracking sample. The demo courier ID is `youssef`. The order must be picked up. |

Run a catalog read and place a sample order.

```bash
BASE=http://127.0.0.1:8100
curl -s "$BASE/api/catalog/restaurants"
curl -s "$BASE/api/orders" -d restaurant=medina \
  -d qty_couscous=1 -d 'address=Avenue Habib Bourguiba, Tunis'
```

## Internal REST

Java callers send and receive `application/x-www-form-urlencoded` fields on these routes.

| Service | Route | Purpose |
| --- | --- | --- |
| User | `GET /internal/users/{role}` | Read `id`, `name` and `role`. |
| Catalog | `POST /internal/quotes` | Receive `restaurant` and dish quantities. Return a `MenuQuote` with prices from the current menu. |
| Delivery | `POST /internal/deliveries` | Assign `courierId` and `courier` to `orderId`. |
| Delivery | `GET /internal/deliveries/{id}` | Return the latest `Tracking` snapshot. |
| Delivery | `POST /internal/deliveries/{id}/state` | Open or close GPS updates with the `active` flag. |
| Delivery | `POST /internal/deliveries/{id}/route` | Run the six sample points for `courierId`. |

`MenuQuote.java` and `Tracking.java` define the fields exchanged by these services. Each running process owns its own collections.

## SOAP over HTTP

| Service | Port | WSDL | Operations |
| --- | --- | --- | --- |
| Payment | 8104 | [payment.wsdl](payment.wsdl) | `Charge`, `GetInvoice`, `GetTransactions`, `Refund` |
| Bank | 8106 | [bank.wsdl](bank.wsdl) | `Authorize`, `Reverse` |

Both publish `GET /soap?wsdl` and receive SOAP 1.1 XML on `POST /soap`. Order calls Payment, and Payment calls Bank. Both SOAP endpoints expect a classroom WS-Security UsernameToken. The gateway also exposes the Payment WSDL at [127.0.0.1:8100/soap?wsdl](http://127.0.0.1:8100/soap?wsdl).
