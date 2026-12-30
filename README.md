# Ecommerce Backend

This repository is a Maven multi-module workspace for ecommerce backend services and learning projects. The root project is an aggregator and dependency-parent POM; it does not start a server itself.

## Architecture

For the target architecture and a distinction between planned components and current implementation, see [ECOMMERCE_ARCHITECTURE.md](ECOMMERCE_ARCHITECTURE.md). The [Product Requirements Document](Product%20Requirement%20Document.md) is the target product specification.

```mermaid
flowchart TD
    Client[HTTP client]
    Parent["ecommerce (Maven parent / reactor)"]
    Catalog["ProductCatalog<br/>Product REST API"]
    Auth["UserAuthService<br/>Signup, login, JWT sessions"]
    Cart["CartService<br/>Cart REST API"]
    Orders["OrderManagementService<br/>Checkout, order history, tracking"]
    Payment["PaymentService<br/>Payment links"]
    Demo["jpa-demo<br/>JPA relationship and CRUD examples"]
    Store["H2 or MySQL<br/>product persistence"]
    FakeStore["FakeStore API<br/>optional product provider"]
    AuthDB["H2 or MySQL<br/>users, roles, sessions"]
    DemoDB["H2 or MySQL<br/>JPA demo entities"]

    Parent -. builds .-> Catalog
    Parent -. builds .-> Auth
    Parent -. builds .-> Cart
    Parent -. builds .-> Orders
    Parent -. builds .-> Payment
    Parent -. builds .-> Demo
    Client --> Catalog
    Client --> Auth
    Client --> Cart
    Client --> Orders
    Client --> Demo
    Catalog --> Store
    Catalog --> FakeStore
    Auth --> AuthDB
    Cart --> Catalog
    Cart --> CartDB["MySQL or H2<br/>cart persistence"]
    Orders --> Cart
    Orders --> Payment
    Orders --> OrderDB["MySQL or H2<br/>order snapshots"]
    Demo --> DemoDB
```

The Spring Boot applications are sibling modules with their own entry points, HTTP controllers, services, and persistence configuration. Clients can call their REST APIs directly; Cart and Order Management also call the catalog, cart, and payment APIs where needed. `ProductCatalog` can use either its JPA repositories or the FakeStore client, selected by configuration. User identity is supplied as a user ID in Cart and Order routes, so deployments must restrict these APIs to a trusted gateway that derives that ID from the authenticated session.

| Module | Responsibility | Main technologies |
| --- | --- | --- |
| [`ProductCatalog`](ProductCatalog/README.md) | Product CRUD, catalog search, paging, and sorting | Spring Web, Spring Data JPA, MySQL/H2, optional FakeStore integration |
| [`UserAuthService`](UserAuthService/README.md) | User signup/login, password hashing, JWT validation, and logout | Spring Web, Spring Data JPA, BCrypt, JJWT, MySQL/H2 |
| `CartService` | Persistent user carts, product price snapshots, quantities, and totals | Spring Web, Spring Data JPA, MySQL/H2 |
| `OrderManagementService` | Checkout, delivery address, payment initiation, order confirmation/history, and tracking status | Spring Web, Spring Data JPA, MySQL/H2 |
| `PaymentService` | Online payment link creation and provider callbacks | Spring Web, Stripe/Razorpay |
| `NotificationService` | Account email notifications | Spring Web, Kafka |
| [`jpa-demo`](jpa-demo/README.md) | Instagram-style CRUD and entity relationship examples, plus education-domain entities | Spring Web, Spring Data JPA, H2/MySQL, MapStruct |
| `ServiceDiscovery` | Eureka service registry | Spring Cloud Netflix Eureka Server |

Each application has a distinct default port, configurable through its documented environment variable; see [Run the services with Docker Compose](#run-the-services-with-docker-compose).

## Technology and repository layout

- Java 17 and Spring Boot 3.5.16
- Maven wrapper at the repository root (`mvnw.cmd` on Windows)
- Each module has its own `pom.xml`, application source, configuration, and tests.
- Root `pom.xml` aggregates the service modules and `jpa-demo`.

## Application profiles

Every Spring Boot module supports the same profile names and defaults to `local`:

| Profile | Purpose |
| --- | --- |
| `local` | Uses in-memory H2 for database-backed services and registers with Eureka on `localhost:8761`; NotificationService skips starting its Kafka listener. Data is temporary. The `start-apps.ps1` launcher starts Eureka before the clients. |
| `dev` | Uses MySQL on localhost (or supplied `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`), registers with local Eureka, and uses local Kafka where applicable. JDBC creates each service database if absent; the MySQL account needs permission to create databases. |
| `aws` | Uses externally supplied database, service-discovery, and service endpoint settings; configure values through environment variables or a secrets manager. |
| `uat` | Uses the MySQL, Kafka, and Eureka containers defined in `docker-compose.yml`; start with `docker compose up --build`. |

Select a profile with `SPRING_PROFILES_ACTIVE=dev` or Maven's `-Dspring-boot.run.profiles=dev`. Docker Compose explicitly uses `uat` and supplies its database, Kafka, and Eureka endpoints.

For `aws`, each database-backed service reads `DB_URL` and `DB_USERNAME`; provide `DB_PASSWORD` for password authentication. `DB_DRIVER` defaults to the MySQL driver, and `JPA_DDL_AUTO` defaults to `validate` so production schema changes are not applied automatically. Configure `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` for service clients, plus `PRODUCT_CATALOG_URL` for CartService and `CART_SERVICE_URL`/`PAYMENT_SERVICE_URL` for OrderManagementService. NotificationService also needs `SPRING_KAFKA_BOOTSTRAP_SERVERS` and mail settings when sending email. UserAuthService requires `JWT_SECRET` in every profile. The workspace launcher shares these environment variables across the app processes; for production deployments with a separate database per service, deploy each service with its own `DB_URL` and credentials rather than sharing one root `.env` database URL.

## Build and test

From the repository root in PowerShell:

```powershell
.\mvnw.cmd clean verify
```

To build or test an individual module:

```powershell
.\mvnw.cmd -pl ProductCatalog verify
.\mvnw.cmd -pl UserAuthService verify
.\mvnw.cmd -pl CartService verify
.\mvnw.cmd -pl OrderManagementService verify
.\mvnw.cmd -pl jpa-demo verify
```

## Automated functional tests

`AFT` is a standalone Maven project for end-to-end tests against running services. Start the Docker Compose stack first, then run `.\mvnw.cmd -f AFT\pom.xml test`. See [AFT/README.md](AFT/README.md) for service endpoints, use-case coverage, and sandbox payment settings.

## Run an application

Start the complete stack with a profile from PowerShell in the repository root:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\start-apps.ps1 -Profile local
```

The launcher supports `local`, `dev`, `aws`, and `uat`. `local`, `dev`, and `aws` open each ecommerce Spring Boot service in a separate PowerShell window; `jpa-demo` is intentionally excluded. `uat` starts the complete Docker Compose stack, which includes `jpa-demo`. Use `-Stop` to stop locally launched apps and bring down the UAT Compose stack. Close an individual app with Ctrl+C in its window. Use `-DryRun` to print the commands without starting or stopping services. Start commands:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\start-apps.ps1 -Profile dev
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\start-apps.ps1 -Profile aws
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\start-apps.ps1 -Profile uat
```

Stop all services started by the launcher or the UAT Compose stack:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\start-apps.ps1 -Stop
```

UserAuthService defaults to port `9010`. Its former `USER_AUTH_SERVER_PORT` compatibility override could select `9001` if that environment variable was set; it is no longer used. To override the port intentionally, set `USER_AUTH_SERVICE_PORT` in the environment or root `.env`.

Database-backed services default to the `local` profile and use in-memory H2. For local MySQL, run with `-Dspring-boot.run.profiles=dev`; the default MySQL connection uses root with an empty password, so set `DB_USERNAME` and `DB_PASSWORD` as appropriate for your installation. The database is created on first connection if the MySQL account is allowed to create schemas. Local applications register with Eureka; the launcher starts ServiceDiscovery automatically. Kafka is not started by the local profile, so Kafka-backed notification flows require a broker. Use `uat` through Docker Compose for the isolated containerized stack, or see [Application profiles](#application-profiles) for AWS configuration.

### PaymentService API keys

Copy `PaymentService/.env.example` to the ignored `PaymentService/.env`, then put your rotated API keys in that local file:

```powershell
if (-not (Test-Path PaymentService\.env)) {
    Copy-Item PaymentService\.env.example PaymentService\.env
}
```

Use Java properties format: one `NAME=value` per line, without `export` or shell-style quotes. PaymentService reads this file in `local` and `dev` profiles when launched from the repository root or its own directory; AWS deployments should supply secrets through the environment or a secrets manager. When launched from the root, `PaymentService/.env` takes precedence over a root-level `.env`; operating-system environment variables such as `STRIPE_API_KEY` take precedence over either file. Alternatively, set the variable in the same PowerShell window before starting the service:

```powershell
$env:STRIPE_API_KEY = 'your-new-stripe-secret-key'
```

Never commit `.env` or put real credentials in `.env.example` or application properties. Revoke and replace any API key that was previously exposed.

In `local` and `dev`, `NotificationService` also loads `.env` from the repository root or `NotificationService/.env` (the module file takes precedence). For `aws` and `uat`, supply `FROM_EMAIL`, `EMAIL_PASS`, and broker settings through the process environment or deployment secrets.

PaymentService handles callbacks at separate endpoints: `/redirectUrl/razorpay` validates Razorpay payment-link callback signatures, and `/redirectUrl/stripe?session_id=...` retrieves the Stripe Checkout Session. Each endpoint acknowledges success only after verifying that payment was paid.

### Run the services with Docker Compose

On Windows, start Docker Desktop, then double-click `start-docker.bat` or run it from a terminal in the repository. The script creates and saves a local JWT signing key in the ignored root `.env` file if one is not already configured, then builds and starts the complete stack:

```bat
start-docker.bat
```

You can also start everything directly with Docker Compose. Set `JWT_SECRET` first if it is not already present in the root `.env` file:

```powershell
$randomBytes = New-Object byte[] 32
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($randomBytes)
$env:JWT_SECRET = [Convert]::ToBase64String($randomBytes)
$rng.Dispose()
docker compose up --build -d
docker compose ps
```

Compose starts the ecommerce services and `jpa-demo` with the `uat` profile, Eureka, separate MySQL databases for ProductCatalog, UserAuthService, CartService, OrderManagementService, and jpa-demo, plus Kafka for auth/notification messages. All applications share the Compose network and register with Eureka; service-to-service Eureka URLs use `http://service-discovery:<SERVICE_DISCOVERY_PORT>/eureka/`. PaymentService does not require a database. The MySQL credentials default to development-only values; override them and provide `JWT_SECRET`, `FROM_EMAIL`, `EMAIL_PASS`, and payment API keys through environment variables for local use.

Each application listens on its own configurable port. Put these values in the root `.env` file to configure the Compose stack (the values shown are the defaults):

```dotenv
SERVICE_DISCOVERY_PORT=8761
USER_AUTH_SERVICE_PORT=9010
PRODUCT_SERVICE_PORT=9020
PAYMENT_SERVICE_PORT=9030
NOTIFICATION_SERVICE_PORT=9040
CART_SERVICE_PORT=9050
ORDER_MANAGEMENT_SERVICE_PORT=9060
JPA_DEMO_PORT=9070
```

Compose uses each configured value for both the app's listening port and its published host port, and adjusts internal service URLs accordingly. To run another Compose stack, use an env file with different, unused ports, its own `JWT_SECRET`, and a different project name, for example `docker compose --env-file .env.instance2 -p ecommerce-instance2 up --build -d`.

After changing ports in `.env`, rerun `start-docker.bat` or `docker compose up -d` to recreate the containers with the new settings.

Check the registry and registered applications:

```powershell
Invoke-RestMethod -Headers @{ Accept = 'application/json' } http://127.0.0.1:8761/eureka/apps
```

| Application | Environment variable | Default port |
| --- | --- | ---: |
| ServiceDiscovery | `SERVICE_DISCOVERY_PORT` | 8761 |
| UserAuthService | `USER_AUTH_SERVICE_PORT` | 9010 |
| ProductCatalog | `PRODUCT_SERVICE_PORT` | 9020 |
| PaymentService | `PAYMENT_SERVICE_PORT` | 9030 |
| NotificationService | `NOTIFICATION_SERVICE_PORT` | 9040 |
| CartService | `CART_SERVICE_PORT` | 9050 |
| OrderManagementService | `ORDER_MANAGEMENT_SERVICE_PORT` | 9060 |
| jpa-demo | `JPA_DEMO_PORT` | 9070 |

These are application HTTP ports; MySQL uses port `3306` and Kafka uses `9092` internally in the Compose network. The Eureka dashboard is at `http://127.0.0.1:8761` by default. Useful commands from the repository root:

```powershell
docker compose ps                 # Show container status
docker compose logs -f            # Follow logs from every container
docker compose logs -f user-auth  # Follow one service
docker compose down               # Stop containers; keep database volumes
```

The generated JWT key stays in the ignored `.env` file so restarts use the same signing key. Keep that file private and do not commit it.

### Cart and order APIs

Cart routes use `/carts/{userId}`: `GET` reads the cart, `POST /items` adds `{ "productId": 1, "quantity": 2 }`, `PUT /items/{productId}` sets a quantity, and `DELETE /items/{productId}` removes an item. `DELETE /carts/{userId}` clears it. Prices and names are loaded from ProductCatalog; checkout refreshes prices before taking an order snapshot.

Checkout is `POST /orders/{userId}` with a delivery address and either `CASH_ON_DELIVERY` or `ONLINE`, for example:

```json
{
  "deliveryAddress": {
    "addressLine1": "1 Main Street",
    "city": "Springfield",
    "state": "IL",
    "postalCode": "62701",
    "country": "US"
  },
  "paymentMethod": "CASH_ON_DELIVERY"
}
```

The response contains the order ID, item/price snapshot, total, status, and address. `GET /orders/{userId}` lists history, `GET /orders/{userId}/{orderId}` returns confirmation details, and `GET /orders/{userId}/{orderId}/tracking` returns the latest delivery status. A trusted fulfillment system can advance cash-on-delivery orders with `PATCH /orders/{orderId}/status` and the `X-Order-Status-Key` header; set `ORDER_STATUS_API_KEY` before enabling that endpoint. Valid transitions are `PROCESSING` → `SHIPPED` → `OUT_FOR_DELIVERY` → `DELIVERED` (or cancel from `PROCESSING`). Online checkout requires PaymentService credentials and customer name, phone, and email; it returns a payment link and remains `AWAITING_PAYMENT` until verified payment-result integration is added. Cart/order APIs currently identify a user by the `userId` path segment and do not validate a JWT themselves; expose them only behind a trusted gateway that derives this ID from the authenticated user.

## Authentication signing key

Set `JWT_SECRET` for `UserAuthService` to the Base64 encoding of at least 32 cryptographically random bytes. Keep the same value across restarts and application instances, and provide it through the runtime environment or a secrets manager—not in source control or committed application settings. For example, generate a key in PowerShell:

```powershell
$randomBytes = New-Object byte[] 32
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($randomBytes)
[Convert]::ToBase64String($randomBytes)
$rng.Dispose()
```

Changing the key invalidates tokens signed with the previous key. The local profile uses an in-memory database, so its user/session data is lost when the process stops.
