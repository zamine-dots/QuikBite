# QuickBite plain Java SOA blueprint

QuickBite lets a customer order food, a restaurant prepare it, and a courier deliver it. The gateway and services run in separate Java processes on loopback ports. Use JDK 17 or newer and compile with `javac`.

## Service boundaries

| Service | Default port | Interface and responsibility |
| --- | --- | --- |
| API Gateway | 8100 | Routes browser requests and public REST requests to the correct service. Serves static assets. |
| User | 8101 | Provides the three seeded classroom identities over REST. |
| Catalog | 8102 | Owns restaurant menus and availability. Supplies server-calculated quotes over REST. |
| Order | 8103 | Owns the order history and coordinates checkout and the order lifecycle. |
| Payment | 8104 | Owns payment records. Publishes a SOAP endpoint and WSDL for charges, invoices, history and refunds. |
| Delivery | 8105 | Owns courier assignments and latest GPS samples. Offers REST routes for tracking and the demo route. |
| Demo Bank | 8106 | Publishes a SOAP contract for simulated authorization and reversal. |

Every service has its own package under `src/main/java/quickbite/` and its own Java entry point. The services pass data through HTTP contracts. Public REST reads return JSON. Java callers use URL-encoded fields for the small internal REST messages. SOAP messages use XML and the WSDL files in `contracts/`. The JDK-only Delivery service uses REST for GPS updates.

## Implementation order

1. **Set up the project.** Define package boundaries, ports, shared HTTP helpers and a starter that runs `javac` and starts the Java entry points.
2. **Move users and catalog into their own processes.** Preserve the demo identities, restaurants, dishes, prices and availability. Publish REST routes for profiles and menu quotes.
3. **Separate Payment and Bank.** Publish both WSDLs and call the mock bank through SOAP. Keep a payment record per order ID and return SOAP Faults for refusals.
4. **Separate Delivery.** Create an assignment and accept a demo route over HTTP. Keep the latest GPS sample in the Delivery process and expose it to the Order service.
5. **Connect the Order service.** Ask Catalog for the quote, send the charge to Payment, read the courier profile from User, and create the assignment in Delivery. Keep role checks, price snapshots, order IDs and refunds in Order.
6. **Connect the Gateway and browser.** Route each path to the service that owns it. Keep the customer menu, kitchen, courier, order tracker and payment screens available from one browser URL.
7. **Test the boundaries.** Verify each service can start independently, exercise REST and SOAP, run the browser flow, and interrupt Delivery after payment to check retry behavior.
8. **Revise the handover.** Document the directory layout, ports, contracts, demo and presentation script. Render and inspect the revised PDF.

## Order rules

`CREATED` → `PAID` → `IN_PREPARATION` → `READY` → `OUT_FOR_DELIVERY` → `DELIVERED`

The demo bank can lead to `PAYMENT_FAILED` instead of approval. The customer can request a refund in `PAID` before kitchen preparation. Order snapshots store quoted prices as integer Tunisian millimes. Each order has a stable ID for charge and assignment retries. The classroom identities simulate roles, and the services store demo data in memory for the current run.

## Verification results

- `javac --release 17` compiled the packages. All seven Java entry points exposed their own `/health` endpoint.
- The browser walkthrough passed through the gateway with checkout, menu availability, kitchen handoff, delivery tracking and invoicing. The mobile layout worked at 390 pixels.
- REST GPS accepted a position from the assigned courier. Both WSDLs loaded, and a missing UsernameToken returned a SOAP Fault. Declines and refunds appeared in the payment history.
- An approved checkout stayed pending while Delivery was stopped. Restarting only Delivery let the same checkout finish. The bank log recorded one authorization for that order.
- The explanation PDF rendered in eight A4 pages.
