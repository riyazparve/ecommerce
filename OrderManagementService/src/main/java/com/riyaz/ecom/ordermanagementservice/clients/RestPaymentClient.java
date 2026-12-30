package com.riyaz.ecom.ordermanagementservice.clients;

import com.riyaz.ecom.ordermanagementservice.dtos.PaymentRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class RestPaymentClient implements PaymentClient {
    private final RestTemplate restTemplate;
    private final String paymentServiceUrl;

    public RestPaymentClient(RestTemplate restTemplate, @Value("${payment-service.url}") String paymentServiceUrl) {
        this.restTemplate = restTemplate;
        this.paymentServiceUrl = paymentServiceUrl;
    }

    @Override
    public String initiatePayment(PaymentRequest request) {
        return restTemplate.postForObject(paymentServiceUrl + "/payment", request, String.class);
    }
}
