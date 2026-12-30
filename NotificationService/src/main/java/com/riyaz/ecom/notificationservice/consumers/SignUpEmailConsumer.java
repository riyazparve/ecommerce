package com.riyaz.ecom.notificationservice.consumers;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.riyaz.ecom.notificationservice.dtos.EmailDto;
import com.riyaz.ecom.notificationservice.utils.EmailUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import javax.mail.Authenticator;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import java.util.Properties;

@Component
@Slf4j
public class SignUpEmailConsumer {
    private final ObjectMapper objectMapper;

    @Value("${notification.email.fromEmail}")
    private String fromEmail;

    @Value("${notification.email.password}")
    private String password;

    private final String NOTIFICATION_SIGNUP_TOPIC = "user-signup";

    public SignUpEmailConsumer(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @KafkaListener(
            topics = {NOTIFICATION_SIGNUP_TOPIC, "password-reset", "order-events", "payment-events"},
            groupId = "sign-up-email-group"
    )
    public void sendEmail(String message) {
        EmailDto emailDto = null;
        try {
            emailDto = objectMapper.readValue(message, EmailDto.class);

            log.info("TLSEmail Start");
            Properties props = new Properties();
            props.put("mail.smtp.host", "smtp.gmail.com"); //SMTP Host
            props.put("mail.smtp.port", "587"); //TLS Port
            props.put("mail.smtp.auth", "true"); //enable authentication
            props.put("mail.smtp.starttls.enable", "true"); //enable STARTTLS

            //create Authenticator object to pass in Session.getInstance argument
            Authenticator auth = new Authenticator() {
                //override the getPasswordAuthentication method
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(fromEmail, password);
                }
            };
            Session session = Session.getInstance(props, auth);

            EmailUtil.sendEmail(session, emailDto.getTo(),emailDto.getSubject(), emailDto.getBody());

        } catch (JsonProcessingException e) {
            log.error("Error while deserializing message", e);
        }
    }
}
