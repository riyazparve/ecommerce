package com.riyaz.ecom.userauthservice.configs;

import com.riyaz.ecom.userauthservice.models.Role;
import com.riyaz.ecom.userauthservice.models.Status;
import com.riyaz.ecom.userauthservice.models.User;
import com.riyaz.ecom.userauthservice.repositories.RoleRepository;
import com.riyaz.ecom.userauthservice.repositories.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Profile("local")
public class LocalDemoDataInitializer implements CommandLineRunner {

    private static final String DEMO_PASSWORD = "password123";
    private static final String USER_ROLE = "USER";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public LocalDemoDataInitializer(UserRepository userRepository, RoleRepository roleRepository,
                                    PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        Role role = roleRepository.findByName(USER_ROLE)
                .orElseGet(() -> roleRepository.save(createRole()));

        List<DemoUser> demoUsers = List.of(
                new DemoUser("Demo User One", "demo1@example.com", "555-0101"),
                new DemoUser("Demo User Two", "demo2@example.com", "555-0102"),
                new DemoUser("Demo User Three", "demo3@example.com", "555-0103")
        );

        for (DemoUser demoUser : demoUsers) {
            if (userRepository.findByEmail(demoUser.email()).isEmpty()) {
                userRepository.save(createUser(demoUser, role));
            }
        }
    }

    private Role createRole() {
        Role role = new Role();
        role.setName(USER_ROLE);
        role.setStatus(Status.ACTIVE);
        return role;
    }

    private User createUser(DemoUser demoUser, Role role) {
        User user = new User();
        user.setName(demoUser.name());
        user.setEmail(demoUser.email());
        user.setPhoneNumber(demoUser.phoneNumber());
        user.setPassword(passwordEncoder.encode(DEMO_PASSWORD));
        user.setRole(List.of(role));
        user.setStatus(Status.ACTIVE);
        return user;
    }

    private record DemoUser(String name, String email, String phoneNumber) {
    }
}
