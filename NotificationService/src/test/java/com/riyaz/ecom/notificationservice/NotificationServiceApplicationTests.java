package com.riyaz.ecom.notificationservice;

import com.riyaz.ecom.notificationservice.consumers.SignUpEmailConsumer;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

@SpringBootTest
class NotificationServiceApplicationTests {

    @Test
    void contextLoads() {
    }

    @Test
    void emailConsumerListensForSignupAndPasswordResetMessages() throws NoSuchMethodException {
        KafkaListener listener = SignUpEmailConsumer.class
                .getMethod("sendEmail", String.class)
                .getAnnotation(KafkaListener.class);

        assertArrayEquals(
                new String[]{"user-signup", "password-reset", "order-events", "payment-events"},
                listener.topics()
        );
    }

}
