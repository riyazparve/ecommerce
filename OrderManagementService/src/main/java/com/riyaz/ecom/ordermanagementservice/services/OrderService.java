package com.riyaz.ecom.ordermanagementservice.services;

import com.riyaz.ecom.ordermanagementservice.clients.CartClient;
import com.riyaz.ecom.ordermanagementservice.clients.PaymentClient;
import com.riyaz.ecom.ordermanagementservice.dtos.CartDto;
import com.riyaz.ecom.ordermanagementservice.dtos.CheckoutRequest;
import com.riyaz.ecom.ordermanagementservice.dtos.DeliveryAddress;
import com.riyaz.ecom.ordermanagementservice.dtos.OrderItemResponse;
import com.riyaz.ecom.ordermanagementservice.dtos.OrderResponse;
import com.riyaz.ecom.ordermanagementservice.dtos.OrderTrackingResponse;
import com.riyaz.ecom.ordermanagementservice.dtos.PaymentRequest;
import com.riyaz.ecom.ordermanagementservice.models.OrderItem;
import com.riyaz.ecom.ordermanagementservice.models.OrderStatus;
import com.riyaz.ecom.ordermanagementservice.models.PaymentMethod;
import com.riyaz.ecom.ordermanagementservice.models.PurchaseOrder;
import com.riyaz.ecom.ordermanagementservice.repositories.OrderRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.time.Instant;

@Service
public class OrderService {
    private final OrderRepository orderRepository;
    private final CartClient cartClient;
    private final PaymentClient paymentClient;

    public OrderService(OrderRepository orderRepository, CartClient cartClient, PaymentClient paymentClient) {
        this.orderRepository = orderRepository;
        this.cartClient = cartClient;
        this.paymentClient = paymentClient;
    }

    public OrderResponse checkout(Long userId, CheckoutRequest request) {
        validateUserId(userId);
        validateCheckoutRequest(request);
        cartClient.refreshCart(userId);
        CartDto cart = cartClient.getCart(userId);
        if (cart == null || cart.items() == null || cart.items().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot checkout an empty cart");
        }
        if (!userId.equals(cart.userId()) || cart.items().stream().anyMatch(item ->
                item == null || item.productId() == null || item.productId() <= 0
                        || item.productName() == null || item.productName().isBlank()
                        || item.unitPrice() == null || item.unitPrice().signum() < 0 || item.quantity() <= 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Cart service returned invalid cart details");
        }

        BigDecimal total = cart.items().stream()
                .map(item -> item.unitPrice().multiply(BigDecimal.valueOf(item.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        if (request.paymentMethod() == PaymentMethod.ONLINE && total.signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Online payment requires an order total greater than zero");
        }
        DeliveryAddress address = request.deliveryAddress();
        OrderStatus status = request.paymentMethod() == PaymentMethod.ONLINE
                ? OrderStatus.AWAITING_PAYMENT
                : OrderStatus.PROCESSING;
        PurchaseOrder order = new PurchaseOrder(
                userId,
                total,
                status,
                request.paymentMethod(),
                address.addressLine1().trim(),
                blankToNull(address.addressLine2()),
                address.city().trim(),
                address.state().trim(),
                address.postalCode().trim(),
                address.country().trim()
        );
        for (var item : cart.items()) {
            order.addItem(new OrderItem(item.productId(), item.productName(), item.unitPrice(), item.quantity()));
        }
        order = orderRepository.save(order);

        if (request.paymentMethod() == PaymentMethod.ONLINE) {
            try {
                long amountInPaise = total.movePointRight(2).longValueExact();
                String paymentLink = paymentClient.initiatePayment(new PaymentRequest(
                        order.getId().toString(),
                        amountInPaise,
                        request.customerPhone(),
                        request.customerName(),
                        request.customerEmail()
                ));
                if (paymentLink == null || paymentLink.isBlank()) {
                    throw new IllegalStateException("Payment service returned an empty payment link");
                }
                order.setPaymentLink(paymentLink);
                order.setPaymentProvider("STRIPE");
                order = orderRepository.save(order);
            } catch (RestClientException | IllegalStateException exception) {
                order.setStatus(OrderStatus.PAYMENT_FAILED);
                orderRepository.save(order);
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Unable to initiate payment for this order", exception);
            }
        }

        cartClient.clearCart(userId);
        return toResponse(order);
    }

    public List<OrderResponse> getOrderHistory(Long userId) {
        validateUserId(userId);
        return orderRepository.findAllByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    public OrderResponse getOrder(Long userId, Long orderId) {
        validateUserId(userId);
        validateOrderId(orderId);
        return toResponse(findOrder(userId, orderId));
    }

    public OrderTrackingResponse getTracking(Long userId, Long orderId) {
        PurchaseOrder order = findOrder(userId, orderId);
        return new OrderTrackingResponse(order.getId(), order.getStatus(), order.getUpdatedAt());
    }

    public OrderTrackingResponse updateDeliveryStatus(Long orderId, OrderStatus nextStatus) {
        validateOrderId(orderId);
        if (nextStatus == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Order status is required");
        }
        PurchaseOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        boolean validTransition = switch (order.getStatus()) {
            case PROCESSING -> nextStatus == OrderStatus.SHIPPED || nextStatus == OrderStatus.CANCELLED;
            case SHIPPED -> nextStatus == OrderStatus.OUT_FOR_DELIVERY;
            case OUT_FOR_DELIVERY -> nextStatus == OrderStatus.DELIVERED;
            default -> false;
        };
        if (!validTransition) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Order cannot move from " + order.getStatus() + " to " + nextStatus
            );
        }
        order.setStatus(nextStatus);
        order = orderRepository.save(order);
        return new OrderTrackingResponse(order.getId(), order.getStatus(), order.getUpdatedAt());
    }

    public OrderResponse confirmPayment(Long orderId, com.riyaz.ecom.ordermanagementservice.dtos.PaymentConfirmationRequest request) {
        validateOrderId(orderId);
        if (request == null || isBlank(request.provider()) || isBlank(request.paymentReference())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment confirmation details are required");
        }
        PurchaseOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (order.getStatus() != OrderStatus.AWAITING_PAYMENT
                && order.getStatus() != OrderStatus.PAYMENT_FAILED) {
            return toResponse(order);
        }
        order.setPaymentProvider(request.provider().trim());
        order.setPaymentReference(request.paymentReference().trim());
        order.setReceiptUrl(blankToNull(request.receiptUrl()));
        order.setPaidAt(Instant.now());
        order.setStatus(OrderStatus.PROCESSING);
        return toResponse(orderRepository.save(order));
    }

    public com.riyaz.ecom.ordermanagementservice.dtos.ReceiptResponse getReceipt(Long userId, Long orderId) {
        PurchaseOrder order = findOrder(userId, orderId);
        if (order.getPaidAt() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment has not been confirmed");
        }
        return new com.riyaz.ecom.ordermanagementservice.dtos.ReceiptResponse(
                order.getId(), order.getUserId(), order.getTotal(),
                order.getPaymentProvider(), order.getPaymentReference(),
                order.getPaidAt(), order.getReceiptUrl()
        );
    }

    private PurchaseOrder findOrder(Long userId, Long orderId) {
        validateUserId(userId);
        validateOrderId(orderId);
        return orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
    }

    private OrderResponse toResponse(PurchaseOrder order) {
        List<OrderItemResponse> items = order.getItems().stream()
                .map(item -> new OrderItemResponse(
                        item.getProductId(),
                        item.getProductName(),
                        item.getUnitPrice(),
                        item.getQuantity(),
                        item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())).setScale(2, RoundingMode.HALF_UP)))
                .toList();
        DeliveryAddress address = new DeliveryAddress(
                order.getAddressLine1(),
                order.getAddressLine2(),
                order.getCity(),
                order.getState(),
                order.getPostalCode(),
                order.getCountry()
        );
        return new OrderResponse(
                order.getId(),
                order.getUserId(),
                items,
                order.getTotal(),
                address,
                order.getPaymentMethod(),
                order.getStatus(),
                order.getPaymentLink(),
                order.getCreatedAt()
        );
    }

    private void validateCheckoutRequest(CheckoutRequest request) {
        if (request == null || request.paymentMethod() == null || request.deliveryAddress() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Delivery address and payment method are required");
        }
        DeliveryAddress address = request.deliveryAddress();
        if (isBlank(address.addressLine1()) || isBlank(address.city()) || isBlank(address.state())
                || isBlank(address.postalCode()) || isBlank(address.country())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Complete delivery address is required");
        }
        if (request.paymentMethod() == PaymentMethod.ONLINE
                && (isBlank(request.customerName()) || isBlank(request.customerPhone()) || isBlank(request.customerEmail()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Customer name, phone, and email are required for online payment");
        }
    }

    private void validateUserId(Long userId) {
        if (userId == null || userId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "User ID must be positive");
        }
    }

    private void validateOrderId(Long orderId) {
        if (orderId == null || orderId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Order ID must be positive");
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String blankToNull(String value) {
        return isBlank(value) ? null : value.trim();
    }
}
