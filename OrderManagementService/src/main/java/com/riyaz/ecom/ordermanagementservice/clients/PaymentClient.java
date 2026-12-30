package com.riyaz.ecom.ordermanagementservice.clients;

import com.riyaz.ecom.ordermanagementservice.dtos.PaymentRequest;

public interface PaymentClient {
    String initiatePayment(PaymentRequest request);
}
