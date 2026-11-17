package quickbite.bank;

import org.w3c.dom.Element;
import quickbite.shared.Http;
import quickbite.shared.Input;
import quickbite.shared.Service;
import quickbite.soap.Soap;

import java.io.IOException;

import static quickbite.soap.Soap.field;
import static quickbite.soap.Soap.value;

public final class BankServer {
    public static void main(String[] args) throws IOException {
        Http.start(Service.BANK, exchange -> Soap.serve(exchange, Soap.BANK, BankServer::process));
    }

    private static String process(String action, Element input) {
        String id = Input.orderId(value(input, "orderId"));
        Input.number(value(input, "amountMillimes"), 1, 10_000_000, "Use a positive amount in millimes.");
        return switch (action) {
            case "Authorize" -> authorize(id, value(input, "mode"));
            case "Reverse" -> reverse(id, value(input, "bankReference"));
            default -> throw new Soap.Fault("UNKNOWN_OPERATION", "Unknown bank SOAP operation.");
        };
    }

    private static String authorize(String id, String mode) {
        if (!mode.equals("approve") && !mode.equals("decline")) throw new Soap.Fault("INVALID_MODE", "Choose approve or decline.");
        boolean approved = mode.equals("approve");
        System.out.println("[bank] " + (approved ? "Approved " : "Declined ") + id);
        return field("status", approved ? "APPROVED" : "DECLINED") + field("reference", (approved ? "auth-" : "decline-") + id);
    }

    private static String reverse(String id, String reference) {
        if (!reference.equals("auth-" + id)) throw new Soap.Fault("INVALID_REFERENCE", "The bank reference is unknown.");
        return field("reference", "refund-" + id);
    }
}
