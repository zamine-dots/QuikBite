package quickbite.payment;

import org.w3c.dom.Element;
import quickbite.shared.Http;
import quickbite.shared.Input;
import quickbite.shared.Service;
import quickbite.soap.Soap;

import java.io.IOException;

import static quickbite.soap.Soap.value;

public final class PaymentServer {
    private final PaymentService payments = new PaymentService();

    public static void main(String[] args) throws IOException {
        var server = new PaymentServer();
        Http.start(Service.PAYMENT, exchange -> Soap.serve(exchange, Soap.PAYMENT, server::process));
    }

    private String process(String action, Element input) {
        String id = Input.orderId(value(input, "orderId"));
        var payment = switch (action) {
            case "Charge" -> payments.charge(id, Input.number(value(input, "amountMillimes"), 1, 10_000_000,
                    "Use a positive amount in millimes."), value(input, "mode"));
            case "GetInvoice" -> payments.invoice(id);
            case "GetTransactions" -> payments.history(id);
            case "Refund" -> payments.refund(id);
            default -> throw new Soap.Fault("UNKNOWN_OPERATION", "Unknown payment SOAP operation.");
        };
        return payment.xml();
    }
}
