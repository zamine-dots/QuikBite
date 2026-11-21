package quickbite.delivery;

import quickbite.contract.Tracking;
import quickbite.shared.Http;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

final class DeliveryService {
    private static final double[][] ROUTE = {{36.7972, 10.1714}, {36.7989, 10.1743}, {36.8005, 10.1785},
            {36.8018, 10.1811}, {36.8042, 10.1830}, {36.8055, 10.1848}};
    private final Map<String, Assignment> assignments = new ConcurrentHashMap<>();

    Tracking assign(String orderId, String courierId, String courierName) {
        if (courierId == null || courierId.isBlank() || courierName == null || courierName.isBlank()) {
            throw new Http.Problem(400, "A courier ID and name are required.");
        }
        var previous = assignments.computeIfAbsent(orderId, id -> new Assignment(courierId, courierName));
        if (!previous.courierId.equals(courierId)) throw new Http.Problem(409, "This order already has a courier.");
        return previous.snapshot();
    }

    Tracking tracking(String orderId) { return find(orderId).snapshot(); }

    Tracking setActive(String orderId, boolean active) { return find(orderId).setActive(active); }

    Tracking position(String orderId, String courierId, double latitude, double longitude) {
        return find(orderId).record(courierId, latitude, longitude);
    }

    Tracking drive(String orderId, String courierId) {
        var assignment = find(orderId);
        assignment.begin(courierId);
        try {
            for (int i = 0; i < ROUTE.length; i++) {
                if (i > 0) Thread.sleep(850);
                if (!assignment.snapshot().active()) break;
                assignment.record(courierId, ROUTE[i][0], ROUTE[i][1]);
            }
            return assignment.snapshot();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new Http.Problem(502, "The route was interrupted. Send it again.");
        } finally {
            assignment.finish();
        }
    }

    private Assignment find(String id) {
        var assignment = assignments.get(id);
        if (assignment == null) throw new Http.Problem(404, "Delivery not found.");
        return assignment;
    }

    private static final class Assignment {
        final String courierId;
        private Tracking tracking;
        private boolean driving;

        Assignment(String courierId, String courierName) {
            this.courierId = courierId;
            tracking = new Tracking(courierName, false, 0, ROUTE.length, 0, 0, 0);
        }

        synchronized Tracking snapshot() { return tracking; }

        synchronized Tracking setActive(boolean active) {
            tracking = new Tracking(tracking.courier(), active, tracking.sample(), ROUTE.length,
                    tracking.latitude(), tracking.longitude(), tracking.eta());
            return tracking;
        }

        synchronized void begin(String courier) {
            checkCourier(courier);
            if (driving) throw new Http.Problem(409, "This route is already running.");
            driving = true;
            tracking = new Tracking(tracking.courier(), true, 0, ROUTE.length, 0, 0, 0);
        }

        synchronized void finish() { driving = false; }

        synchronized Tracking record(String courier, double latitude, double longitude) {
            checkCourier(courier);
            if (!Double.isFinite(latitude) || !Double.isFinite(longitude) || Math.abs(latitude) > 90 || Math.abs(longitude) > 180) {
                throw new Http.Problem(400, "Enter valid GPS coordinates.");
            }
            var end = ROUTE[ROUTE.length - 1];
            // Approximate the distance around Tunis and assume the courier moves at 20 km/h.
            double km = Math.hypot((latitude - end[0]) * 111, (longitude - end[1]) * 89);
            int sample = Math.min(tracking.sample() + 1, ROUTE.length);
            tracking = new Tracking(tracking.courier(), true, sample, ROUTE.length, latitude, longitude, (int) Math.ceil(km * 3));
            return tracking;
        }

        private void checkCourier(String courier) {
            if (!courierId.equals(courier)) throw new Http.Problem(403, "This courier is not assigned to the order.");
            if (!tracking.active()) throw new Http.Problem(409, "Pick up the order before sending GPS positions.");
        }
    }
}
