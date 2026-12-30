package com.riyaz.ecom.ui;

import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Controller
public class UiController {
    private final RestTemplate restTemplate = new RestTemplate();
    private final String authUrl;
    private final String catalogUrl;
    private final String cartUrl;
    private final String orderUrl;

    public UiController(
            @Value("${ecommerce.auth.url:http://localhost:9010}") String authUrl,
            @Value("${ecommerce.catalog.url:http://localhost:9020}") String catalogUrl,
            @Value("${ecommerce.cart.url:http://localhost:9050}") String cartUrl,
            @Value("${ecommerce.order.url:http://localhost:9060}") String orderUrl
    ) {
        this.authUrl = authUrl;
        this.catalogUrl = catalogUrl;
        this.cartUrl = cartUrl;
        this.orderUrl = orderUrl;
    }

    @GetMapping("/")
    public String home(Model model, HttpSession session,
                       @RequestParam(required = false) String q,
                       @RequestParam(defaultValue = "0") int page) {
        try {
            String url = q == null || q.isBlank()
                    ? catalogUrl + "/search/all?page=" + page + "&size=12"
                    : catalogUrl + "/search?q=" + java.net.URLEncoder.encode(q, java.nio.charset.StandardCharsets.UTF_8)
                    + "&page=" + page + "&size=12";
            Map<?, ?> response = restTemplate.getForObject(url, Map.class);
            model.addAttribute("products", response == null ? java.util.List.of() : response.get("content"));
        } catch (Exception exception) {
            model.addAttribute("error", "Catalog service is unavailable.");
            model.addAttribute("products", java.util.List.of());
        }
        model.addAttribute("q", q);
        model.addAttribute("userId", session.getAttribute("userId"));
        return "home";
    }

    @GetMapping("/auth")
    public String authPage() {
        return "auth";
    }

    @PostMapping("/auth/login")
    public String login(@RequestParam String email,
                        @RequestParam String password,
                        HttpSession session,
                        Model model) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, String>> request = new HttpEntity<>(
                Map.of("email", email, "password", password), headers);
        try {
            ResponseEntity<Map> response = restTemplate.postForEntity(authUrl + "/auth/login", request, Map.class);
            String authorization = response.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
            if (authorization == null) {
                model.addAttribute("error", "Login failed.");
                return "auth";
            }
            session.setAttribute("token", authorization.substring("Bearer ".length()));
            session.setAttribute("userId", Long.valueOf(String.valueOf(response.getBody().get("id"))));
            return "redirect:/";
        } catch (Exception exception) {
            model.addAttribute("error", "Invalid email or password.");
            return "auth";
        }
    }

    @PostMapping("/auth/signup")
    public String signup(@RequestParam String name,
                         @RequestParam String email,
                         @RequestParam String phoneNumber,
                         @RequestParam String password,
                         Model model) {
        HttpEntity<Map<String, String>> request = new HttpEntity<>(
                Map.of("name", name, "email", email, "phoneNumber", phoneNumber, "password", password),
                jsonHeaders());
        try {
            restTemplate.postForEntity(authUrl + "/auth/signup", request, Map.class);
            model.addAttribute("message", "Account created. Please log in.");
            return "auth";
        } catch (Exception exception) {
            model.addAttribute("error", "Signup failed.");
            return "auth";
        }
    }

    @PostMapping("/auth/password-reset/request")
    public String requestPasswordReset(@RequestParam String email, Model model) {
        try {
            restTemplate.postForEntity(
                    authUrl + "/auth/password-reset/request",
                    new HttpEntity<>(Map.of("email", email), jsonHeaders()),
                    Void.class
            );
            model.addAttribute("message", "If the account exists, a reset link has been sent.");
        } catch (Exception exception) {
            model.addAttribute("error", "Password reset request failed.");
        }
        return "auth";
    }

    @GetMapping("/auth/social/callback")
    public String socialCallback(@RequestParam(required = false) String token,
                                 @RequestParam(required = false) String userId,
                                 @RequestParam(required = false) String error,
                                 HttpSession session,
                                 Model model) {
        if (error != null) {
            model.addAttribute("error", "Social login failed: " + error);
            return "auth";
        }
        if (token == null || userId == null) {
            model.addAttribute("error", "Social login did not return a session.");
            return "auth";
        }
        session.setAttribute("token", token);
        session.setAttribute("userId", Long.valueOf(userId));
        return "redirect:/";
    }

    @GetMapping("/cart")
    public String cart(HttpSession session, Model model) {
        Long userId = requireUser(session, model);
        if (userId == null) return "auth";
        HttpHeaders headers = bearerHeaders(session);
        ResponseEntity<Map> response = restTemplate.exchange(
                cartUrl + "/carts/" + userId, HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        model.addAttribute("cart", response.getBody());
        return "cart";
    }

    @PostMapping("/cart/items")
    public String addItem(@RequestParam Long productId,
                          @RequestParam(defaultValue = "1") int quantity,
                          HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        if (userId == null) return "redirect:/auth";
        HttpHeaders headers = bearerHeaders(session);
        restTemplate.postForEntity(cartUrl + "/carts/" + userId + "/items",
                new HttpEntity<>(Map.of("productId", productId, "quantity", quantity), headers),
                Map.class);
        return "redirect:/cart";
    }

    @GetMapping("/orders")
    public String orders(HttpSession session, Model model) {
        Long userId = requireUser(session, model);
        if (userId == null) return "auth";
        HttpHeaders headers = bearerHeaders(session);
        ResponseEntity<Object[]> response = restTemplate.exchange(
                orderUrl + "/orders/" + userId, HttpMethod.GET,
                new HttpEntity<>(headers), Object[].class);
        model.addAttribute("orders", response.getBody());
        return "orders";
    }

    @GetMapping("/profile")
    public String profile(HttpSession session, Model model) {
        Long userId = requireUser(session, model);
        if (userId == null) return "auth";
        HttpHeaders headers = bearerHeaders(session);
        ResponseEntity<Map> profile = restTemplate.exchange(
                authUrl + "/users/" + userId, HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        ResponseEntity<Object[]> addresses = restTemplate.exchange(
                authUrl + "/users/" + userId + "/addresses", HttpMethod.GET,
                new HttpEntity<>(headers), Object[].class);
        model.addAttribute("profile", profile.getBody());
        model.addAttribute("addresses", addresses.getBody());
        return "profile";
    }

    @PostMapping("/profile/addresses")
    public String addAddress(@RequestParam String label,
                             @RequestParam String addressLine1,
                             @RequestParam(required = false) String addressLine2,
                             @RequestParam String city,
                             @RequestParam String state,
                             @RequestParam String postalCode,
                             @RequestParam String country,
                             @RequestParam(defaultValue = "false") boolean primaryAddress,
                             HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        if (userId == null) return "redirect:/auth";
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("label", label);
        body.put("addressLine1", addressLine1);
        body.put("addressLine2", addressLine2 == null ? "" : addressLine2);
        body.put("city", city);
        body.put("state", state);
        body.put("postalCode", postalCode);
        body.put("country", country);
        body.put("primaryAddress", primaryAddress);
        restTemplate.postForEntity(
                authUrl + "/users/" + userId + "/addresses",
                new HttpEntity<>(body, bearerHeaders(session)),
                Map.class
        );
        return "redirect:/profile";
    }

    @GetMapping("/checkout")
    public String checkout(HttpSession session, Model model) {
        Long userId = requireUser(session, model);
        if (userId == null) return "auth";
        HttpHeaders headers = bearerHeaders(session);
        ResponseEntity<Map> cart = restTemplate.exchange(
                cartUrl + "/carts/" + userId, HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        model.addAttribute("cart", cart.getBody());
        ResponseEntity<Object[]> addresses = restTemplate.exchange(
                authUrl + "/users/" + userId + "/addresses", HttpMethod.GET,
                new HttpEntity<>(headers), Object[].class);
        model.addAttribute("addresses", addresses.getBody());
        return "checkout";
    }

    @GetMapping("/orders/{orderId}/receipt")
    public String receipt(@org.springframework.web.bind.annotation.PathVariable Long orderId,
                          HttpSession session,
                          Model model) {
        Long userId = requireUser(session, model);
        if (userId == null) return "auth";
        ResponseEntity<Map> response = restTemplate.exchange(
                orderUrl + "/orders/" + userId + "/" + orderId + "/receipt",
                HttpMethod.GET,
                new HttpEntity<>(bearerHeaders(session)),
                Map.class
        );
        model.addAttribute("receipt", response.getBody());
        return "receipt";
    }

    @PostMapping("/checkout")
    public String placeOrder(@RequestParam String addressLine1,
                             @RequestParam(required = false) String addressLine2,
                             @RequestParam String city,
                             @RequestParam String state,
                             @RequestParam String postalCode,
                             @RequestParam String country,
                             @RequestParam String paymentMethod,
                             @RequestParam(required = false) String customerName,
                             @RequestParam(required = false) String customerPhone,
                             @RequestParam(required = false) String customerEmail,
                             HttpSession session,
                             Model model) {
        Long userId = requireUser(session, model);
        if (userId == null) return "auth";
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("deliveryAddress", Map.of(
                "addressLine1", addressLine1,
                "addressLine2", addressLine2 == null ? "" : addressLine2,
                "city", city,
                "state", state,
                "postalCode", postalCode,
                "country", country
        ));
        body.put("paymentMethod", paymentMethod);
        body.put("customerName", customerName == null ? "" : customerName);
        body.put("customerPhone", customerPhone == null ? "" : customerPhone);
        body.put("customerEmail", customerEmail == null ? "" : customerEmail);
        HttpHeaders headers = bearerHeaders(session);
        restTemplate.postForEntity(
                orderUrl + "/orders/" + userId,
                new HttpEntity<>(body, headers),
                Map.class
        );
        return "redirect:/orders";
    }

    @GetMapping("/auth/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/";
    }

    private Long requireUser(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        if (userId == null) model.addAttribute("error", "Please log in.");
        return userId;
    }

    private HttpHeaders jsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private HttpHeaders bearerHeaders(HttpSession session) {
        HttpHeaders headers = jsonHeaders();
        String token = (String) session.getAttribute("token");
        if (token != null) {
            headers.set(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return headers;
    }
}
