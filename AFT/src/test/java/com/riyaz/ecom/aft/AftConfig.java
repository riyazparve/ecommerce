package com.riyaz.ecom.aft;

import java.time.Duration;

final class AftConfig {
    static final String AUTH_URL = value("aft.auth.url", "AFT_AUTH_URL", "http://localhost:9010");
    static final String CATALOG_URL = value("aft.catalog.url", "AFT_CATALOG_URL", "http://localhost:9020");
    static final String PAYMENT_URL = value("aft.payment.url", "AFT_PAYMENT_URL", "http://localhost:9030");
    static final String NOTIFICATION_URL = value("aft.notification.url", "AFT_NOTIFICATION_URL", "http://localhost:9040");
    static final String CART_URL = value("aft.cart.url", "AFT_CART_URL", "http://localhost:9050");
    static final String ORDER_URL = value("aft.order.url", "AFT_ORDER_URL", "http://localhost:9060");
    static final String EUREKA_URL = value("aft.eureka.url", "AFT_EUREKA_URL", "http://localhost:8761");
    static final int EUREKA_WAIT_SECONDS = Integer.parseInt(
            value("aft.eureka.wait-seconds", "AFT_EUREKA_WAIT_SECONDS", "60"));
    static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(20);

    private AftConfig() {
    }

    static String value(String property, String environmentVariable, String defaultValue) {
        String configured = System.getProperty(property);
        if (configured == null || configured.isBlank()) {
            configured = System.getenv(environmentVariable);
        }
        return configured == null || configured.isBlank() ? defaultValue : configured;
    }
}
