package quickbite.payment;

import quickbite.soap.Soap;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import static quickbite.soap.Soap.field;
import static quickbite.soap.Soap.value;

final class PaymentService {
    private final Map<String, Payment> records = new LinkedHashMap<>();

    record Payment(String orderId, int amount, String mode, String status, String bankReference, String invoice,
                   String chargedAt, String refundReference, String refundedAt) {
        String xml() {
            return field("orderId", orderId) + field("amountMillimes", amount) + field("status", status)
                    + field("bankReference", bankReference) + field("invoiceNumber", invoice) + field("chargedAt", chargedAt)
                    + field("refundReference", refundReference) + field("refundedAt", refundedAt);
        }
    }

    synchronized Payment charge(String id, int amount, String mode) {
        if (!mode.equals("approve") && !mode.equals("decline")) throw new Soap.Fault("INVALID_MODE", "Choose approve or decline.");
        var payment = records.get(id);
        if (payment == null) {
            var bank = Soap.call(Soap.BANK, "Authorize", field("orderId", id) + field("amountMillimes", amount) + field("mode", mode));
            boolean approved = value(bank, "status").equals("APPROVED");
            payment = new Payment(id, amount, mode, approved ? "PAID" : "DECLINED", value(bank, "reference"),
                    approved ? "QB-" + id.toUpperCase(Locale.ROOT) : "", Instant.now().toString(), "", "");
            records.put(id, payment);
        }
        if (payment.amount != amount || !payment.mode.equals(mode)) throw new Soap.Fault("PAYMENT_MISMATCH", "Payment details changed.");
        if (payment.status.equals("DECLINED")) throw new Soap.Fault("PAYMENT_DECLINED", "The demo bank declined this payment.");
        if (payment.status.equals("REFUNDED")) throw new Soap.Fault("PAYMENT_REFUNDED", "This payment has been refunded.");
        return payment;
    }

    synchronized Payment history(String id) {
        var payment = records.get(id);
        if (payment == null) throw new Soap.Fault("PAYMENT_NOT_FOUND", "There is no payment for this order.");
        return payment;
    }

    synchronized Payment invoice(String id) {
        var payment = history(id);
        if (payment.invoice.isEmpty()) throw new Soap.Fault("INVOICE_UNAVAILABLE", "There is no invoice for this payment.");
        return payment;
    }

    synchronized Payment refund(String id) {
        var payment = history(id);
        if (payment.status.equals("REFUNDED")) return payment;
        if (!payment.status.equals("PAID")) throw new Soap.Fault("NOT_REFUNDABLE", "Only approved payments can be refunded.");
        var bank = Soap.call(Soap.BANK, "Reverse", field("orderId", id) + field("amountMillimes", payment.amount) + field("bankReference", payment.bankReference));
        var refunded = new Payment(id, payment.amount, payment.mode, "REFUNDED", payment.bankReference, payment.invoice,
                payment.chargedAt, value(bank, "reference"), Instant.now().toString());
        records.put(id, refunded);
        return refunded;
    }
}
