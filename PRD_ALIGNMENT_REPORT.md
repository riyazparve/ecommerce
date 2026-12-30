# PRD Alignment Report

## Executive Summary

The repository contains a working backend foundation for most of the ecommerce domains: email-based authentication, product and category models, carts, checkout, orders, tracking, payment-link creation, notifications, Eureka discovery, Kafka, Docker Compose, and automated tests.

The implementation is **partially aligned** with the PRD. It does not yet provide the complete PRD experience:

- A Spring MVC/Thymeleaf customer UI is now included for account, catalog, cart, checkout, order, profile, and receipt flows.
- Google and Facebook social login integration is configured, but provider credentials are required.
- Email verification/registration confirmation is not fully implemented.
- Category browsing is not exposed as a dedicated catalog endpoint.
- Product search uses JPA/database queries, not Elasticsearch; typo correction, suggestions, and search analytics are absent.
- Cart and order endpoints trust a caller-supplied `userId` and do not enforce JWT authorization themselves.
- Redis and MongoDB are not used; carts use MySQL.
- Load balancing and Kong are not deployed.
- Payment completion reconciliation exists for Razorpay callbacks and a Stripe callback endpoint; Stripe webhooks are signature-verified but order reconciliation still needs provider event mapping.
- Stripe webhook handling is only logging; it has no signature verification or order/payment-state update.
- Payment receipts and notification of order/payment outcomes are missing.
- Kafka is used for signup and password-reset notifications, but not for the catalog, cart, order, or payment event flows described by the PRD.

**Overall: backend prototype / partial implementation; not PRD-complete.**

## Functional Alignment

| PRD area | Status | Repository evidence and gaps |
| --- | --- | --- |
| User registration | Implemented at backend level | Email signup, duplicate-user checks, BCrypt passwords, welcome Kafka email, and optional Google/Facebook OAuth2 login exist. Email verification is not yet confirmed. |
| Login and logout | Implemented at backend level | `/auth/login`, `/auth/validateToken`, `/auth/logout`, JWT sessions, and BCrypt credential checks exist. No login UI or service-level authorization middleware is present. |
| Profile management | Implemented at backend level | Profile read/update APIs and saved-address CRUD/primary-address behavior exist. The Spring UI includes profile and saved-address views. |
| Password reset | Implemented at backend level | Secure random reset tokens, SHA-256 token storage, 15-minute expiry, Kafka email, password update, and active-session invalidation exist. A reset UI and testable mail delivery are absent. |
| Category browsing | Missing | Category entities and category assignment exist, but no category-list or category-filter endpoint is exposed. `/search/all` provides paged catalog browsing, not category browsing. |
| Product details | Partial | Product detail responses include mapped product fields and category, and cart prices/names use the catalog. Image and specification support depend on the product model/data and are not guaranteed by a dedicated contract. |
| Keyword search | Partial | `/search` searches the product name through JPA repository paging. Elasticsearch, typo correction, suggestions, and relevance analytics are not implemented. |
| Add to cart | Implemented at backend level | Add-by-product, positive quantity validation, price/name/image refresh, and MySQL persistence exist. No Redis cache or Kafka cart event exists. |
| Cart review | Implemented at backend level | Cart reads return items, quantity, line totals, cart total, and remove/clear operations. |
| Checkout | Implemented at backend level | Checkout accepts address and `CASH_ON_DELIVERY` or `ONLINE`, refreshes cart prices, creates an immutable order snapshot, and clears the cart. The UI and frontend payment flow are absent. |
| Order confirmation | Implemented at backend level | Checkout returns order details and the UI includes order confirmation/history views. A receipt is available after verified online payment. |
| Order history | Implemented at backend level | `GET /orders/{userId}` and order-detail endpoints exist. |
| Order tracking | Implemented at backend level | Tracking returns the latest status, and a key-protected status API advances valid delivery transitions. No customer notification or full delivery event stream exists. |
| Payment methods | Partial | Stripe and Razorpay gateway implementations exist. The active implementation is Stripe; the PRD’s general card/debit/banking method coverage is not presented as a user-selectable payment-method system. |
| Secure payments | Partial | Razorpay callback signatures and Stripe checkout-session status are verified for redirects. Stripe webhook has no signature verification or state processing, callback URLs are hard-coded to an external ngrok hostname, and payment state is not returned to Order Management. |
| Payment receipt | Implemented at backend level | Verified online payments store payment provider/reference/time and expose a receipt endpoint and Spring UI receipt view. |
| Session management | Partial | Sessions are stored and active for one hour; login replaces an existing active session and logout/password reset invalidates sessions. Session/configuration behavior is not enforced by Spring Security on all protected APIs. |

## Technical Alignment

### Implemented and aligned

- Java 17 and Spring Boot 3.5.16 multi-module Maven workspace.
- Separate Spring Boot services for auth, catalog, cart, order, payment, notification, and discovery.
- Eureka service discovery and MySQL/H2 persistence profiles.
- Docker Compose with separate MySQL databases, Kafka, Eureka, and application containers.
- Kafka integration for signup and password-reset notification events.
- BCrypt password hashing and HMAC JWT signing with a 32-byte-or-more Base64 key requirement.
- Cart and order immutable snapshots.
- Stripe and Razorpay provider integrations.
- Unit and integration-style test suites plus a standalone AFT HTTP suite.

### PRD architecture gaps

| PRD requirement | Finding |
| --- | --- |
| Load balancer / AWS ELB | Not configured. Compose publishes services directly on host ports. |
| Kong API Gateway | Not configured. Eureka is present but is not an API gateway or gateway policy layer. |
| Microservices | Implemented, with some direct HTTP coupling and no gateway in front. |
| MySQL | Used for auth, catalog, cart, order, and learning/demo data in deployed profiles. |
| MongoDB | Not used. Cart data is stored in MySQL/JPA. |
| Kafka | Kafka exists for auth signup/reset notifications. Catalog, cart, order, and payment event flows are missing or incomplete. |
| Redis | No Redis dependency, container, or cart cache exists. |
| Elasticsearch | No Elasticsearch dependency or deployment exists. Search is JPA-based. |
| Amazon SES / notification provider | Notification uses Gmail SMTP, not Amazon SES or a configurable provider abstraction. |

## High-Priority Missing or Misaligned Areas

1. **Add an enforced public entry point and authorization boundary.**
   - No LB/Kong layer is configured.
   - Cart and order APIs use path `userId` values and do not validate JWT ownership.
   - User management CRUD APIs are unauthenticated at the application level.
   - Product mutation APIs also have no visible role-based authorization enforcement.

2. **Complete the online payment-to-order flow.**
   - Payment callbacks verify provider status but do not publish a payment confirmation event or call Order Management.
   - Online orders do not transition to `PROCESSING` or a payment-failed/confirmed state.
   - Stripe webhook endpoint is a logging stub and does not validate Stripe signatures.
   - Both payment callback providers rely on hard-coded external callback URLs.

3. **Implement PRD search and cache infrastructure.**
   - Replace or complement JPA name search with Elasticsearch.
   - Add category browsing/filtering and category listing endpoints.
   - Add Redis only if its cache invalidation and cart consistency behavior are defined.
   - Use MySQL for the cart while Redis is optional; do not use MongoDB unless replacing the PRD implementation choice is approved.

4. **Complete product and customer UX.**
   - No browser/mobile frontend or routing UI is included.
   - Add registration/login/password-reset/profile, category browsing, product detail, search, cart, checkout, confirmation, history, and tracking views.

5. **Complete notification and receipt behavior.**
   - Consume order and payment events.
   - Persist notification/delivery attempts and retries.
   - Emit confirmation and receipt data after verified payment.
   - Replace Gmail-only notification behavior with provider configuration or an abstraction.

## Security and Reliability Findings

- **User ID trust:** Cart and order endpoints accept caller-supplied user IDs and should not be exposed publicly without a trusted gateway deriving and validating identity.
- **Administrative authorization:** User and product mutation endpoints are not protected by visible role checks or Spring Security authorization rules.
- **Password reset enumeration:** The request endpoint intentionally does not reveal whether an account exists, which is good, but its Kafka/template behavior can be affected by broker failures.
- **Weak payment webhook validation:** The Stripe webhook accepts arbitrary request content and logs it without signature verification.
- **Payment failure consistency:** Online checkout creates the order and only changes it to `PAYMENT_FAILED` when link initiation fails. It does not clear the cart in that failure path, which is reasonable, but it has no verified payment reconciliation.
- **No idempotency:** Checkout, callback, Kafka delivery, and status update flows do not expose a verified idempotency key pattern for retries.
- **No distributed transaction handling:** Cross-service HTTP/Kafka failures can leave partial state, with no saga, outbox, compensation, or durable retry workflow.
- **No HTTPS or public gateway:** Docker Compose relies on direct HTTP service ports.
- **Secrets:** `.env` support exists and documentation warns against committing secrets, but production secret management and TLS are not deployed in the repository.
- **User profile update gaps:** Replace/patch can alter roles for some profile operations and does not authenticate that the caller owns the target account.

## Testing and Automation Gaps

The repository has useful unit and AFT coverage for auth, catalog, payment-link setup, and Eureka/readiness. It lacks end-to-end automated coverage for:

- Social login.
- Cart add/update/remove/clear and checkout.
- Order confirmation/history/tracking.
- Payment callback and payment-to-order state transition.
- Stripe webhook signature validation.
- Razorpay callback success/failure state reconciliation.
- Notification delivery and retry.
- Load balancer/gateway/rate limiting.
- Redis and Elasticsearch flows.
- Category browsing.

The standalone AFT README explicitly confirms cart, order, social login, and payment completion callback coverage are not currently included.

## Priority Roadmap

1. Put a gateway and auth policy in front of the APIs; authorize all user, cart, order, and product mutation routes.
2. Add verified payment completion events and update order state through an idempotent callback/webhook flow.
3. Add receipts, order confirmation notifications, and order/payment notification events.
4. Implement category browsing and Elasticsearch-backed search.
5. Add Redis cart caching with explicit consistency rules, or document MySQL as the intentional cart store.
6. Build the customer frontend for all PRD use cases.
7. Add social login and email verification.
8. Expand AFT coverage to cart, checkout, order, payment completion, notifications, and category/search flows.
