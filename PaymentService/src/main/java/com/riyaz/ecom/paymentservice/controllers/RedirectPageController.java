package com.riyaz.ecom.paymentservice.controllers;

import com.riyaz.ecom.paymentservice.paymentgateways.RazorpayPaymentGateway;
import com.riyaz.ecom.paymentservice.paymentgateways.StripePaymentGateway;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("redirectUrl")
public class RedirectPageController {

    public static final String THANK_YOU_MESSAGE = "Thank you for your purchase on Riyaz Ecommerce.";
    private final RazorpayPaymentGateway razorpayPaymentGateway;
    private final StripePaymentGateway stripePaymentGateway;
    private final RestTemplate restTemplate = new RestTemplate();
    private final String orderServiceUrl;
    private final String orderStatusApiKey;

    @Autowired
    public RedirectPageController(
            RazorpayPaymentGateway razorpayPaymentGateway,
            StripePaymentGateway stripePaymentGateway,
            @Value("${order.service.url:http://localhost:9060}") String orderServiceUrl,
            @Value("${order.status.api-key:}") String orderStatusApiKey
    ) {
        this.razorpayPaymentGateway = razorpayPaymentGateway;
        this.stripePaymentGateway = stripePaymentGateway;
        this.orderServiceUrl = orderServiceUrl;
        this.orderStatusApiKey = orderStatusApiKey;
    }

    public RedirectPageController(RazorpayPaymentGateway razorpayPaymentGateway,
                                  StripePaymentGateway stripePaymentGateway) {
        this(razorpayPaymentGateway, stripePaymentGateway, "http://localhost:9060", "");
    }

    @GetMapping("/razorpay")
    public ResponseEntity<String> razorpayRedirect(@RequestParam Map<String, String> parameters) {
        String paymentId = parameters.get("razorpay_payment_id");
        String paymentLinkId = parameters.get("razorpay_payment_link_id");
        String referenceId = parameters.get("razorpay_payment_link_reference_id");
        String status = parameters.get("razorpay_payment_link_status");
        String signature = parameters.get("razorpay_signature");

        if (isBlank(paymentId) || isBlank(paymentLinkId) || isBlank(referenceId)
                || isBlank(status) || isBlank(signature)) {
            return ResponseEntity.badRequest().body("Incomplete Razorpay payment callback.");
        }

        if (!razorpayPaymentGateway.verifyPaymentLinkCallback(
                paymentId, paymentLinkId, referenceId, status, signature)) {
            log.warn("Razorpay payment callback signature verification failed");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Payment verification failed.");
        }

        if (!"paid".equalsIgnoreCase(status)) {
            return ResponseEntity.ok("Payment was not completed. Status: " + status);
        }
        log.info("Razorpay payment callback verified");
        confirmOrder(referenceId, "RAZORPAY", paymentId, null);
        return ResponseEntity.ok(THANK_YOU_MESSAGE);
    }

    @GetMapping("/stripe")
    public ResponseEntity<String> stripeRedirect(@RequestParam(name = "session_id") String stripeSessionId) {
        try {
            String paymentStatus = stripePaymentGateway.getCheckoutSessionPaymentStatus(stripeSessionId);
            if (!"paid".equalsIgnoreCase(paymentStatus)) {
                return ResponseEntity.ok("Payment was not completed. Status: " + paymentStatus);
            }
            log.info("Stripe checkout session payment verified");
            return ResponseEntity.ok(THANK_YOU_MESSAGE);
        } catch (IllegalStateException e) {
            log.error("Unable to verify Stripe checkout session", e);
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body("Unable to verify payment at this time.");
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private void confirmOrder(String orderId, String provider, String paymentReference, String receiptUrl) {
        if (orderId == null || orderId.isBlank() || orderStatusApiKey.isBlank()) {
            return;
        }
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("X-Order-Status-Key", orderStatusApiKey);
            Map<String, String> body = receiptUrl == null
                    ? Map.of("provider", provider, "paymentReference", paymentReference)
                    : Map.of("provider", provider, "paymentReference", paymentReference, "receiptUrl", receiptUrl);
            restTemplate.postForEntity(
                    orderServiceUrl + "/orders/" + orderId + "/payment-confirmed",
                    new HttpEntity<>(body, headers),
                    Map.class
            );
        } catch (Exception exception) {
            log.error("Could not reconcile confirmed payment with order {}", orderId, exception);
        }
    }
}
