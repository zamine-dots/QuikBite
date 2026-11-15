package quickbite.soap;

import com.sun.net.httpserver.HttpExchange;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;
import quickbite.shared.Html;
import quickbite.shared.Http;
import quickbite.shared.Service;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

public final class Soap {
    private static final String ENVELOPE = "http://schemas.xmlsoap.org/soap/envelope/";
    private static final String SECURITY = "http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd";
    private static final String PASSWORD_TYPE = "http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-username-token-profile-1.0#PasswordText";

    public record Contract(Service service, String ns, String wsdl, String username, String password) {}
    public static final Contract PAYMENT = new Contract(Service.PAYMENT, "urn:quickbite:payment", "payment.wsdl", "orders", "quickbite-payment-demo");
    public static final Contract BANK = new Contract(Service.BANK, "urn:quickbite:bank", "bank.wsdl", "payment", "quickbite-bank-demo");

    public interface Operation { String apply(String action, Element input); }

    public static final class Fault extends Http.Problem {
        public final String code;

        public Fault(String code, String message) {
            super(switch (code) {
                case "INVOICE_UNAVAILABLE", "PAYMENT_NOT_FOUND" -> 404;
                case "NOT_REFUNDABLE", "PAYMENT_MISMATCH" -> 409;
                case "PAYMENT_DECLINED" -> 402;
                default -> 502;
            }, message);
            this.code = code;
        }
    }

    public static void serve(HttpExchange exchange, Contract contract, Operation operations) throws IOException {
        if (Http.route(exchange).equals("GET /soap") && Http.query(exchange).containsKey("wsdl")) {
            String wsdl = Files.readString(Path.of("contracts", contract.wsdl));
            Http.send(exchange, 200, "text/xml", wsdl.replace("__SERVICE_URL__", contract.service.url() + "/soap"));
            return;
        }
        if (!Http.route(exchange).equals("POST /soap")) throw new Http.Problem(404, "Use POST /soap or GET /soap?wsdl.");
        try {
            var envelope = parse(Http.body(exchange));
            var token = child(child(child(envelope, ENVELOPE, "Header"), SECURITY, "Security"), SECURITY, "UsernameToken");
            if (!contract.username.equals(value(token, "Username")) || !contract.password.equals(value(token, "Password"))) {
                throw new Fault("AUTHENTICATION_FAILED", "The WS-Security UsernameToken is missing or invalid.");
            }
            var operation = operation(envelope);
            if (!contract.ns.equals(operation.getNamespaceURI())) throw new Fault("INVALID_REQUEST", "Use the service namespace from the WSDL.");
            String action = operation.getLocalName();
            Http.send(exchange, 200, "text/xml", message("", wrap(contract, action + "Response", operations.apply(action, operation))));
        } catch (Http.Problem e) {
            String code = e instanceof Fault fault ? fault.code : e.status >= 500 ? "SERVICE_UNAVAILABLE" : "INVALID_REQUEST";
            String fault = "<soap:Fault>" + field("faultcode", code.equals("SERVICE_UNAVAILABLE") ? "soap:Server" : "soap:Client")
                    + field("faultstring", e.getMessage()) + "<detail>" + wrap(contract, "QuickBiteFault", field("code", code)) + "</detail></soap:Fault>";
            Http.send(exchange, 500, "text/xml", message("", fault));
        }
    }

    public static Element call(Contract contract, String action, String fields) {
        String header = """
                <soap:Header><wsse:Security xmlns:wsse="%s"><wsse:UsernameToken>
                <wsse:Username>%s</wsse:Username><wsse:Password Type="%s">%s</wsse:Password>
                </wsse:UsernameToken></wsse:Security></soap:Header>
                """.formatted(SECURITY, contract.username, PASSWORD_TYPE, contract.password);
        var reply = Http.request(contract.service, "POST", "/soap", message(header, wrap(contract, action, fields)),
                Map.of("Content-Type", "text/xml; charset=utf-8", "SOAPAction", "\"" + contract.ns + "#" + action + "\""), 6);
        var result = operation(parse(reply.body()));
        if (ENVELOPE.equals(result.getNamespaceURI()) && "Fault".equals(result.getLocalName())) {
            var detail = child(child(result, null, "detail"), contract.ns, "QuickBiteFault");
            var reason = child(result, null, "faultstring");
            throw new Fault(value(detail, "code"), reason == null ? "The SOAP service returned a fault." : reason.getTextContent());
        }
        if (reply.statusCode() != 200 || !contract.ns.equals(result.getNamespaceURI()) || !(action + "Response").equals(result.getLocalName())) {
            throw new Http.Problem(502, "The SOAP service returned an unexpected response.");
        }
        return result;
    }

    public static String value(Element parent, String name) {
        if (parent == null) return "";
        var element = child(parent, parent.getNamespaceURI(), name);
        return element == null ? "" : element.getTextContent();
    }

    public static String field(String tag, Object value) {
        return "<" + tag + ">" + Html.escape(value.toString()) + "</" + tag + ">";
    }

    private static Element parse(String xml) {
        try {
            var factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            var parser = factory.newDocumentBuilder();
            parser.setErrorHandler(new DefaultHandler());
            var root = parser.parse(new InputSource(new StringReader(xml))).getDocumentElement();
            if ("Envelope".equals(root.getLocalName()) && ENVELOPE.equals(root.getNamespaceURI())) return root;
        } catch (IOException | SAXException | ParserConfigurationException ignored) {
            // Invalid SOAP requests get an XML fault.
        }
        throw new Fault("INVALID_XML", "Use a SOAP 1.1 envelope.");
    }

    private static Element operation(Element envelope) {
        var body = child(envelope, ENVELOPE, "Body");
        if (body != null) {
            for (var node = body.getFirstChild(); node != null; node = node.getNextSibling()) {
                if (node instanceof Element element) return element;
            }
        }
        throw new Fault("INVALID_XML", "Provide an operation in the SOAP Body.");
    }

    private static Element child(Element parent, String ns, String name) {
        if (parent == null) return null;
        for (var node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && name.equals(element.getLocalName()) && Objects.equals(ns, element.getNamespaceURI())) return element;
        }
        return null;
    }

    private static String message(String header, String body) {
        return "<soap:Envelope xmlns:soap=\"" + ENVELOPE + "\">" + header + "<soap:Body>" + body + "</soap:Body></soap:Envelope>";
    }

    private static String wrap(Contract contract, String operation, String fields) {
        return "<" + operation + " xmlns=\"" + contract.ns + "\">" + fields + "</" + operation + ">";
    }
}
