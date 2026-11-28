package com.riyaz.ecom.userauthservice.configs;

import com.riyaz.ecom.userauthservice.models.Status;
import com.riyaz.ecom.userauthservice.repositories.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "server.port=0",
        "eureka.client.enabled=false"
})
@ActiveProfiles("local")
@Transactional
class LocalDemoDataInitializerTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void seedsDemoUsersWithEncodedPasswords() {
        assertThat(userRepository.findAll()).hasSize(3);

        var user = userRepository.findByEmail("demo1@example.com").orElseThrow();
        assertThat(user.getName()).isEqualTo("Demo User One");
        assertThat(user.getStatus()).isEqualTo(Status.ACTIVE);
        assertThat(user.getRole()).extracting("name").containsExactly("USER");
        assertThat(passwordEncoder.matches("password123", user.getPassword())).isTrue();
    }
}
