package quickbite.shared;

public enum Service {
    GATEWAY, USERS, CATALOG, ORDERS, PAYMENT, DELIVERY, BANK;

    public int port() {
        return Integer.getInteger("quickbite.port", 8100) + ordinal();
    }

    public String url() {
        return "http://127.0.0.1:" + port();
    }
}
