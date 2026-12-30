package com.riyaz.ecom.ordermanagementservice.controllers;

import com.riyaz.ecom.ordermanagementservice.dtos.OrderStatusUpdateRequest;
import com.riyaz.ecom.ordermanagementservice.models.OrderStatus;
import com.riyaz.ecom.ordermanagementservice.services.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class OrderControllerTest {
    private final OrderService orderService = mock(OrderService.class);

    @Test
    void deliveryStatusUpdatesRequireTheConfiguredKey() {
        OrderController controller = new OrderController(orderService, "operator-secret");

        assertThrows(ResponseStatusException.class, () -> controller.updateDeliveryStatus(
                7L, new OrderStatusUpdateRequest(OrderStatus.SHIPPED), "wrong-secret"
        ));
        verifyNoInteractions(orderService);
    }

    @Test
    void deliveryStatusUpdatesAreDisabledWithoutAKey() {
        OrderController controller = new OrderController(orderService, "");

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () ->
                controller.updateDeliveryStatus(7L, new OrderStatusUpdateRequest(OrderStatus.SHIPPED), "secret"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatusCode());
        verifyNoInteractions(orderService);
    }
}
