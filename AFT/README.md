# Ecommerce Automated Functional Tests (AFT)

AFT is a standalone Maven project for exercising the running ecommerce services over HTTP. It creates a unique user for each run, tests registration/profile/password-reset-request/login/token/logout behavior, checks product browse/search and service readiness, then deletes the test user. Payment-link creation is opt-in because it calls an external payment provider.

The AFT project is intentionally not a module in the root Maven reactor: `mvn verify` for backend development should not require a separately running stack or create integration-test data. Run it explicitly from the repository root.

## Run the services

The simplest supported environment is the repository's Docker Compose stack. From the repository root, start it with:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\start-apps.ps1 -Profile uat
```

The launcher creates a stable JWT key in the ignored root `.env` when needed. Wait for the services and Eureka registrations to become available, then run AFT:

```powershell
.\mvnw.cmd -f AFT\pom.xml test
```

Compose exposes the services on the host as Eureka `8761`, User Auth `9010`, Product Catalog `9020`, Payment `9030`, Notification `9040`, Cart `9050`, and Order Management `9060`. The ports are configurable as described in the root README. AFT currently waits up to 60 seconds for and checks four services (Auth, Catalog, Payment, and Notification); it does not yet exercise Cart or Order Management. Override endpoints or the wait time with properties or environment variables when using a different deployment:

| Property | Environment variable | Default |
| --- | --- | --- |
| `aft.auth.url` | `AFT_AUTH_URL` | `http://localhost:9010` |
| `aft.catalog.url` | `AFT_CATALOG_URL` | `http://localhost:9020` |
| `aft.payment.url` | `AFT_PAYMENT_URL` | `http://localhost:9030` |
| `aft.notification.url` | `AFT_NOTIFICATION_URL` | `http://localhost:9040` |
| `aft.cart.url` | `AFT_CART_URL` | `http://localhost:9050` |
| `aft.order.url` | `AFT_ORDER_URL` | `http://localhost:9060` |
| `aft.eureka.url` | `AFT_EUREKA_URL` | `http://localhost:8761` |
| `aft.eureka.wait-seconds` | `AFT_EUREKA_WAIT_SECONDS` | `60` |
| `aft.product.id` | `AFT_PRODUCT_ID` | Not set; product-details test is skipped |

Use the full suite by default. Run an individual suite with JUnit tags, for example:

```powershell
.\mvnw.cmd -f AFT\pom.xml test "-Dgroups=user-management"
.\mvnw.cmd -f AFT\pom.xml test "-Dgroups=product-catalog"
.\mvnw.cmd -f AFT\pom.xml test "-Dgroups=service-readiness"
.\mvnw.cmd -f AFT\pom.xml test "-Dgroups=cart-orders"
```

## Use-case coverage and boundaries

| Area | Automated coverage |
| --- | --- |
| User management | Creates a fresh user; verifies duplicate signup, profile read/update, password-reset request responses for known/unknown emails, login, token validation, logout invalidation, and rejected credentials; removes its user afterward. |
| Product catalog | Verifies listing/paged browsing and keyword-search response contracts. Product details run when `AFT_PRODUCT_ID` identifies a seeded product. |
| Service readiness | Verifies Eureka, checks that Auth rejects missing tokens, exercises the catalog listing endpoint, confirms the Payment route rejects GET with `405`, checks Notification's HTTP server, and waits for Auth, Product, Payment, and Notification registrations. |
| Payment | Creates a payment link only when explicitly enabled with `AFT_PAYMENT_SANDBOX_ENABLED=true`. Use sandbox-only credentials; never enable against production payment credentials. |
| Notifications | Verifies that Notification registers in Eureka. User registration/password-reset can enqueue notification events, but the current service has no delivery-status API or test-mailbox hook, so AFT cannot assert delivery. |
| Cart and orders | Uses an authenticated test user to create a saved address, add a catalog product, checkout with COD, read history, and verify tracking. |
| Saved addresses, cart, and COD checkout | Creates a saved address, adds a catalog product to the cart, completes cash-on-delivery checkout, reads order history, and verifies tracking. |

The password-reset confirmation flow cannot be automated end-to-end until the emailed reset token is exposed to a safe test inbox. Social login and verified payment completion callbacks require provider test credentials and are not enabled by default.

## Safe test data and external effects

The user suite generates a random address at the reserved `.invalid` domain, uses an AFT-only password, and deletes the account it creates. Run AFT against a disposable test stack/database, not production. Do not configure production email credentials for AFT: the current signup and password-reset flows publish Kafka events that Notification may try to send. The current notification implementation has no controllable fake-mail transport.

Payment link creation is skipped unless explicitly enabled. If enabled, configure the Payment service with sandbox credentials and set `AFT_PAYMENT_SANDBOX_ENABLED=true`; the service may create a provider-side sandbox payment link, but AFT does not complete or charge a payment.
