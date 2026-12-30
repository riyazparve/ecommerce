package com.riyaz.ecom.ordermanagementservice.services;

import com.riyaz.ecom.ordermanagementservice.clients.CartClient;
import com.riyaz.ecom.ordermanagementservice.clients.PaymentClient;
import com.riyaz.ecom.ordermanagementservice.dtos.CartDto;
import com.riyaz.ecom.ordermanagementservice.dtos.CartItemDto;
import com.riyaz.ecom.ordermanagementservice.dtos.CheckoutRequest;
import com.riyaz.ecom.ordermanagementservice.dtos.DeliveryAddress;
import com.riyaz.ecom.ordermanagementservice.dtos.OrderResponse;
import com.riyaz.ecom.ordermanagementservice.dtos.PaymentRequest;
import com.riyaz.ecom.ordermanagementservice.dtos.PaymentConfirmationRequest;
import com.riyaz.ecom.ordermanagementservice.dtos.ReceiptResponse;
import com.riyaz.ecom.ordermanagementservice.models.OrderStatus;
import com.riyaz.ecom.ordermanagementservice.models.PaymentMethod;
import com.riyaz.ecom.ordermanagementservice.models.PurchaseOrder;
import com.riyaz.ecom.ordermanagementservice.repositories.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {
    @Mock
    private OrderRepository orderRepository;
    @Mock
    private CartClient cartClient;
    @Mock
    private PaymentClient paymentClient;

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, cartClient, paymentClient);
        lenient().when(orderRepository.save(any(PurchaseOrder.class))).thenAnswer(invocation -> {
            PurchaseOrder order = invocation.getArgument(0);
            if (order.getId() == null) {
                order.setId(42L);
            }
            return order;
        });
    }

    @Test
    void checkoutCreatesOrderAndClearsCartForCashOnDelivery() {
        when(cartClient.getCart(7L)).thenReturn(cart());

        OrderResponse response = orderService.checkout(7L, checkout(PaymentMethod.CASH_ON_DELIVERY));

        assertEquals(42L, response.orderId());
        assertEquals(new BigDecimal("25.00"), response.total());
        assertEquals(OrderStatus.PROCESSING, response.status());
        assertEquals(2, response.items().get(0).quantity());
        verify(cartClient).refreshCart(7L);
        verify(cartClient).clearCart(7L);
        verifyNoInteractions(paymentClient);
    }

    @Test
    void onlineCheckoutInitiatesPaymentWithSmallestCurrencyUnit() {
        when(cartClient.getCart(7L)).thenReturn(cart());
        when(paymentClient.initiatePayment(any(PaymentRequest.class))).thenReturn("https://pay.example/order");

        OrderResponse response = orderService.checkout(7L, checkout(PaymentMethod.ONLINE));

        assertEquals(OrderStatus.AWAITING_PAYMENT, response.status());
        assertEquals("https://pay.example/order", response.paymentLink());
        verify(paymentClient).initiatePayment(argThat(request ->
                request.orderId().equals("42") && request.amount() == 2500L));
        verify(cartClient).clearCart(7L);
    }

    @Test
    void failedOnlinePaymentKeepsCartAndMarksOrderFailed() {
        when(cartClient.getCart(7L)).thenReturn(cart());
        when(paymentClient.initiatePayment(any(PaymentRequest.class)))
                .thenThrow(new ResourceAccessException("payment service unavailable"));

        assertThrows(ResponseStatusException.class, () -> orderService.checkout(7L, checkout(PaymentMethod.ONLINE)));

        verify(orderRepository, times(2)).save(any(PurchaseOrder.class));
        verify(cartClient, never()).clearCart(7L);
    }

    @Test
    void checkoutRejectsEmptyCart() {
        when(cartClient.getCart(7L)).thenReturn(new CartDto(7L, List.of(), BigDecimal.ZERO));

        assertThrows(ResponseStatusException.class,
                () -> orderService.checkout(7L, checkout(PaymentMethod.CASH_ON_DELIVERY)));
        verify(orderRepository, never()).save(any());
        verify(cartClient, never()).clearCart(7L);
    }

    @Test
    void trackingOnlyReturnsOrdersOwnedByTheRequestedUser() {
        when(orderRepository.findByIdAndUserId(42L, 7L)).thenReturn(Optional.empty());

        assertThrows(ResponseStatusException.class, () -> orderService.getTracking(7L, 42L));
    }

    @Test
    void deliveryStatusFollowsAllowedTrackingTransitions() {
        PurchaseOrder order = new PurchaseOrder(
                7L, new BigDecimal("25.00"), OrderStatus.PROCESSING, PaymentMethod.CASH_ON_DELIVERY,
                "1 Main St", null, "Springfield", "IL", "62701", "US"
        );
        order.setId(42L);
        when(orderRepository.findById(42L)).thenReturn(Optional.of(order));

        assertEquals(OrderStatus.SHIPPED, orderService.updateDeliveryStatus(42L, OrderStatus.SHIPPED).status());
        assertEquals(OrderStatus.SHIPPED, order.getStatus());
    }

    @Test
    void deliveryStatusRejectsInvalidTransitions() {
        PurchaseOrder order = new PurchaseOrder(
                7L, new BigDecimal("25.00"), OrderStatus.PROCESSING, PaymentMethod.CASH_ON_DELIVERY,
                "1 Main St", null, "Springfield", "IL", "62701", "US"
        );
        order.setId(42L);
        when(orderRepository.findById(42L)).thenReturn(Optional.of(order));

        assertThrows(ResponseStatusException.class,
                () -> orderService.updateDeliveryStatus(42L, OrderStatus.DELIVERED));
        verify(orderRepository, never()).save(any(PurchaseOrder.class));
    }

    @Test
    void confirmedPaymentMovesOnlineOrderToProcessingAndCreatesReceiptData() {
        PurchaseOrder order = new PurchaseOrder(
                7L, new BigDecimal("25.00"), OrderStatus.AWAITING_PAYMENT, PaymentMethod.ONLINE,
                "1 Main St", null, "Springfield", "IL", "62701", "US"
        );
        order.setId(42L);
        when(orderRepository.findById(42L)).thenReturn(Optional.of(order));
        when(orderRepository.save(order)).thenReturn(order);

        OrderResponse confirmed = orderService.confirmPayment(
                42L,
                new PaymentConfirmationRequest("RAZORPAY", "pay_test", null)
        );

        assertEquals(OrderStatus.PROCESSING, confirmed.status());
        assertEquals("RAZORPAY", order.getPaymentProvider());
        assertEquals("pay_test", order.getPaymentReference());
        assertEquals(OrderStatus.PROCESSING, order.getStatus());
    }

    @Test
    void receiptIsUnavailableUntilPaymentIsConfirmed() {
        PurchaseOrder order = new PurchaseOrder(
                7L, new BigDecimal("25.00"), OrderStatus.AWAITING_PAYMENT, PaymentMethod.ONLINE,
                "1 Main St", null, "Springfield", "IL", "62701", "US"
        );
        order.setId(42L);
        when(orderRepository.findByIdAndUserId(42L, 7L)).thenReturn(Optional.of(order));

        assertThrows(ResponseStatusException.class, () -> orderService.getReceipt(7L, 42L));
    }

    private CartDto cart() {
        return new CartDto(7L, List.of(new CartItemDto(5L, "Mug", new BigDecimal("12.50"), 2)),
                new BigDecimal("25.00"));
    }

    private CheckoutRequest checkout(PaymentMethod paymentMethod) {
        return new CheckoutRequest(
                new DeliveryAddress("1 Main St", null, "Springfield", "IL", "62701", "US"),
                paymentMethod,
                "Customer",
                "555-0100",
                "customer@example.com"
        );
    }
}
