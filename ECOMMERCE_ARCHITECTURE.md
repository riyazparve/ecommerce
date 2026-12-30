# Ecommerce Architecture and Use Cases

## Purpose and scope

This document turns the supplied PRD/HLD into a high-level target design and relates it to the services currently present in this repository. The target includes the complete shopping experience; the repository is a partial implementation, so components marked **planned** are design recommendations rather than claims about running code.

## High-level architecture

```mermaid
flowchart LR
    Browser[Customer browser / web UI] -->|HTTPS :443| LB[Load balancer]
    LB -->|HTTP :8000 or HTTPS :8443| GW[Kong API Gateway]
    GW -->|service discovery / routed HTTP| Auth[User Management]
    GW -->|service discovery / routed HTTP| Catalog[Product Catalog]
    GW -->|service discovery / routed HTTP| Cart[Cart]
    GW -->|service discovery / routed HTTP| Order[Order Management]
    GW -->|service discovery / routed HTTP| Payment[Payment]

    Registry[Eureka :8761] -. service registration and lookup .- Auth
    Registry -. service registration and lookup .- Catalog
    Registry -. service registration and lookup .- Cart
    Registry -. service registration and lookup .- Order
    Registry -. service registration and lookup .- Payment
    Registry -. service registration and lookup .- Notify[Notification]

    Auth --> AuthDB[(User DB)]
    Catalog --> CatalogDB[(Catalog DB)]
    Cart --> CartDB[(Cart DB)]
    Order --> OrderDB[(Order DB)]
    Payment --> PaymentDB[(Payment DB)]
    Notify --> NotifyDB[(Notification DB)]

    Catalog --> Search[(Elasticsearch)]
    Catalog -. product change events .-> Kafka[Kafka]
    Cart -. cart events .-> Kafka
    Order -. order events .-> Kafka
    Payment -. payment events .-> Kafka
    Auth -. account events .-> Kafka
    Kafka --> Notify
    Kafka --> Order
    Kafka --> Payment
    Cart --> Cache[(Redis cart cache)]
    Notify --> Email[Email provider, e.g. Amazon SES]
    Payment --> PSP[Payment provider, e.g. Stripe / Razorpay]
```

The browser uses the load balancer and gateway as its public entry point in the target design. Kong applies routing, rate limits, and authentication checks before forwarding HTTP requests to a service. Eureka provides service registration and discovery; it is not itself the public API gateway. Services own their business data and database writes. They exchange immediate request/response data over HTTP where the user needs an answer, and publish business events to Kafka for asynchronous work and state changes.

## Services, ports, and database ownership

Ports below are the recommended local/development allocation. Existing configured ports are called out separately from ports proposed for services that are not yet in the repository. In production, expose only the load balancer publicly; keep service, broker, registry, and database ports on private networks.

| Component | Port(s) | Responsibility and database |
| --- | --- | --- |
| Load balancer (for example, AWS ELB) | Public `80` (redirect to TLS) and `443` | Terminates or forwards HTTPS and distributes traffic to Kong. No application database. |
| Kong API Gateway | Proxy `8000` (HTTP) / `8443` (HTTPS); admin API `8001` (keep private) | Routes client requests, applies rate limits, and enforces gateway policies. No business database. |
| User Management / Auth | `9010` (default; `USER_AUTH_SERVICE_PORT`) | Registration, login, profiles, password reset, and sessions. Own MySQL database/schema, e.g. `user_auth_db`. The current dev profile uses MySQL; the local profile uses in-memory H2. |
| Product Catalog | `9020` (default; `PRODUCT_SERVICE_PORT`) | Categories, products, and product details. Own MySQL database/schema, e.g. `product_catalog_db`. The `local` profile uses H2; `dev` and `uat` use MySQL; `aws` takes its JDBC URL and driver from environment configuration. |
| Cart | `9050` (default; `CART_SERVICE_PORT`) | Cart items, current product snapshots, quantities, and totals. Own MySQL database/schema (`cartservice`); local profile uses in-memory H2. Implemented in `CartService`. |
| Order Management | `9060` (default; `ORDER_MANAGEMENT_SERVICE_PORT`) | Checkout, immutable order-item and delivery-address snapshots, payment link, status, history, and tracking reads. Own MySQL database/schema (`ordermanagementservice`); local profile uses in-memory H2. Implemented in `OrderManagementService`. |
| Payment | `9030` (default; `PAYMENT_SERVICE_PORT`) | Payment attempts, provider references, status, and receipts. Own MySQL database/schema, e.g. `payment_db`, for the target design. The current service has provider integration configuration, but no database is configured in its application properties. |
| Notification | `9040` (default; `NOTIFICATION_SERVICE_PORT`) | Notification preferences/delivery records and retry state. Own MySQL database/schema, e.g. `notification_db`, for the target design. The current service consumes Kafka messages and integrates with email configuration, but no database is configured in its application properties. |
| Eureka Service Discovery | `8761` (default; `SERVICE_DISCOVERY_PORT`) | Service registry and dashboard. Registry metadata only; not a business-data database. |
| jpa-demo | `9070` (default; `JPA_DEMO_PORT`) | Standalone JPA learning application; not on the ecommerce request path. |
| Kafka broker | `9092` (typical local listener) | Durable asynchronous event transport. Configure broker listeners and credentials for the deployment environment. |
| Redis | `6379` | Optional low-latency cache; not currently used by CartService. |
| Elasticsearch | `9200` HTTP / `9300` transport | Product search index maintained from catalog data/events. It is a derived search index, not the catalog system of record. |
| MySQL | `3306` (typical) | Separate database/schema per owning service; never share tables or allow one service to write another service's data. |
| MongoDB | `27017` (typical) | Not currently used by the implemented services. |

The applications use distinct default ports to allow concurrent local runs. Each port can be overridden with the environment variable listed in the table; Compose applies the configured port to both the container listener and host mapping.

### Database-per-service rule

Each business service is the sole owner of its database/schema and exposes data to other services through APIs or events, never by directly querying another service's tables. This isolates schema changes and lets services evolve independently. MySQL is used for structured user, catalog, cart, and order records. Redis and Elasticsearch are supporting cache/search stores, not substitutes for service-owned durable databases.

## Service communication and key flows

- **Client to services:** Browser → load balancer → Kong → destination service. Kong uses registered service locations (or equivalent configured upstreams) and can validate access tokens. Services must still authorize protected operations; gateway authentication alone should not be treated as service-level authorization.
- **Discovery:** Applications register with Eureka in the configured profiles; the local profile uses `http://localhost:8761/eureka/`. In the current implementation, Cart and Order Management call peer services through configured HTTP base URLs (`PRODUCT_CATALOG_URL`, `CART_SERVICE_URL`, and `PAYMENT_SERVICE_URL`), rather than resolving logical service names through Eureka. Use the registry's private network address instead of `localhost` between containers.
- **Account lifecycle:** Auth stores credentials/profile/session data in its own database and publishes account events to Kafka. Notification consumes relevant events (for example, registration confirmation) and sends email through an email provider.
- **Browse and search:** Catalog reads product data from its own database. Search requests query Elasticsearch; product create/update events update the search index. Catalog results and product details are returned through Kong to the UI.
- **Cart:** Cart persists user/product/quantity records in its own MySQL database. It fetches product details from Product Catalog when items are added and refreshes the price/name snapshot at checkout.
- **Checkout and order placement:** Order Management refreshes and reads the user's cart, records an immutable order-item/address snapshot, and initiates an online payment link through PaymentService when requested. Cash-on-delivery orders start in `PROCESSING`; online orders start in `AWAITING_PAYMENT`. The customer can poll order history, detail, and tracking endpoints.
- **Payment completion:** PaymentService verifies provider callbacks, but verified payment results are not yet propagated to Order Management. Online orders therefore remain `AWAITING_PAYMENT`; a browser redirect is not treated as proof of payment.
- **Notifications:** The current NotificationService consumes account-related Kafka messages and can send email; it does not currently consume order or payment events, expose delivery status, or persist delivery records. Order/payment notifications and delivery retries are target-design work.

Kafka topic names are implementation choices; a simple initial convention is `account-events`, `catalog-events`, `cart-events`, `order-events`, `payment-events`, and `notification-events`. Include event IDs, entity IDs, timestamps, and schema versions; consumers should handle duplicate delivery safely.

## Use cases and required UI pages

| Use case | Main services | Required UI pages / views |
| --- | --- | --- |
| Register with email or a supported social identity | User Management, Notification | Sign up; social sign-in/consent; email verification or registration confirmation |
| Log in, maintain a session, and log out | User Management | Login; session-expired state; account menu/logout |
| Request and complete a password reset | User Management, Notification | Forgot password; reset-link confirmation; set new password |
| View and update profile details | User Management | Account/profile details; edit profile; saved addresses |
| Browse products by category | Product Catalog | Home/landing page; category/product listing; pagination or filters |
| Search by keywords and discover products | Product Catalog, Elasticsearch | Search results; no-results state; search suggestions/filters |
| Inspect product information | Product Catalog | Product details with images, description, specifications, price, and availability |
| Add items and review/change cart quantities | Cart | Cart view/drawer; quantity controls; remove-item and empty-cart states |
| Choose delivery details and place an order | Cart, Order Management | Checkout; delivery-address selection/addition; order review |
| Select a payment method and complete payment | Payment, Order Management, external payment provider | Payment-method selection; secure provider/checkout view; processing, success, and failure states |
| See purchase confirmation and receipt | Order Management, Payment, Notification | Order confirmation; receipt/payment details |
| Review past purchases and delivery progress | Order Management | Order history; order details; order tracking/status timeline |

The UI pages above are product requirements, not pages implemented by the backend modules in this repository.

## Current repository coverage

The repository currently contains Spring Boot modules for `UserAuthService`, `ProductCatalog`, `CartService`, `OrderManagementService`, `PaymentService`, and `NotificationService`, plus `ServiceDiscovery` (Eureka) and `jpa-demo`. Their default HTTP ports are `9010`, `9020`, `9050`, `9060`, `9030`, `9040`, `8761`, and `9070`, respectively. Auth, Product Catalog, Cart, Order, Payment, and Notification register as Eureka clients; Product Catalog, Auth, Cart, Order, and jpa-demo use H2 locally and MySQL in dev/UAT, while Payment and Notification have no configured service-owned database. Notification includes a Kafka consumer, disabled on startup in the local profile.

The repository does not currently contain the target load balancer/Kong deployment, Redis, or Elasticsearch infrastructure. Kafka is present in Docker Compose for account/notification messages. Payment completion events do not yet update Order Management, so online orders remain `AWAITING_PAYMENT`; delivery status is currently exposed as a tracking read model. The `jpa-demo` module is a learning application and is not part of the ecommerce request path.

All Spring Boot modules use `local` as the default profile and provide matching `dev`, `aws`, and `uat` profiles. `dev` connects to local MySQL and creates service schemas when absent (the configured MySQL account must be allowed to create schemas); `aws` uses externally supplied AWS database/service settings; `uat` targets the container network and MySQL databases in `docker-compose.yml`.
