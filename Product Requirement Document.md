# Product Requirements Document (PRD) for Ecommerce Website

This is the target product and high-level design specification, not a description of features currently deployed. See the repository [README](README.md) for current service behavior and profiles, and [ECOMMERCE_ARCHITECTURE.md](ECOMMERCE_ARCHITECTURE.md) for the target design alongside implementation boundaries.

## Functional Requirements

### 1. User Management

1. **Registration:** Allow new users to create an account using their email or social media profiles.
2. **Login:** Users should be able to securely log in using their credentials.
3. **Profile Management:** Users should be able to view and modify their profile details.
4. **Password Reset:** Users must be able to reset their password through a secure link.

### 2. Product Catalog

1. **Browsing:** Users should be able to browse products by category.
2. **Product Details:** Display detailed product pages with product images, descriptions, specifications, and relevant information.
3. **Search:** Users must be able to search for products using keywords.

### 3. Cart and Checkout

1. **Add to Cart:** Users should be able to add products to their cart.
2. **Cart Review:** Users should be able to view selected items with price, quantity, and total details.
3. **Checkout:** Provide a seamless process to finalize a purchase, including delivery address and payment method selection.

### 4. Order Management

1. **Order Confirmation:** After a purchase, users should receive a confirmation with order details.
2. **Order History:** Users should be able to view their past orders.
3. **Order Tracking:** Provide users with a way to track their order's delivery status.

### 5. Payment

1. **Multiple Payment Options:** Support credit/debit cards, online banking, and other popular payment methods.
2. **Secure Transactions:** Facilitate secure payment transactions to build user trust.
3. **Payment Receipt:** Provide users with a receipt after a successful payment.

### 6. Authentication

1. **Secure Authentication:** Keep user data private and secure during login and throughout their session.
2. **Session Management:** Keep users logged in for a specified duration or until they log out.

## High-Level Design (HLD) for Ecommerce Website

### Architecture Components

- Load Balancers (LB)
- API Gateway
- Microservices
- Relational and NoSQL databases
- Kafka message broker
- Redis caching
- Elasticsearch search and analytics

### 1. Load Balancers

- **Function:** Distribute incoming user requests across multiple server instances to balance load and ensure high availability.
- **Tool:** Amazon Elastic Load Balancing (ELB).

### 2. API Gateway

- **Function:** Act as the client entry point, route requests to the appropriate microservices, handle rate limiting, and manage authentication.
- **Tool:** Kong.

### 3. Microservices Architecture

#### 3.1. User Management Service

- Handles user registration, login, profile management, and password reset.
- Uses MySQL as the primary database for structured user data.
- Uses Kafka to communicate user activity to other services. For example, a new-user registration event can trigger welcome emails or offers.

#### 3.2. Product Catalog Service

- Manages product listings, details, and categorization.
- Uses MySQL.
- Uses Elasticsearch for fast product search, including full-text search and typo correction.

#### 3.3. Cart Service

- Manages the user's shopping cart.
- Uses MongoDB for flexibility in cart structures.
- Uses Redis for fast, in-memory access to user carts.

#### 3.4. Order Management Service

- Handles order processing, history, and tracking.
- Uses MySQL.
- Communicates with the Payment and User Management services through Kafka for order status updates and payment verification.

#### 3.5. Payment Service

- Manages payment gateways and transaction logs.
- Uses MySQL.
- Produces a Kafka message after payment confirmation to notify the Order Management Service.

#### 3.6. Notification Service

- Manages email and potentially other notifications, such as SMS.
- Consumes Kafka messages for events that require user notifications, including registration confirmations and order updates.
- Integrates with third-party platforms such as Amazon SES for email delivery.

### 4. Databases

- **MySQL:** Stores structured data.
- **MongoDB:** Stores flexible, unstructured data.

### 5. Kafka

Acts as a central message broker for asynchronous communication between microservices, ensuring data consistency and serving as an event store for critical actions.

### 6. Redis

Primarily supports the Cart Service for faster response times.

### 7. Elasticsearch

Supports the Product Catalog Service with fast and relevant product searches.

## Typical Flow with Kafka and Elasticsearch

### Part 1: Login and Product Search

1. The user logs in and searches for a product.
2. The request reaches the load balancer and is passed to the API Gateway.
3. The API Gateway routes the search request to the Product Catalog Service.
4. The Product Catalog Service queries Elasticsearch for fast product search results.

### Part 2: Add to Cart

1. The user adds a product to the cart.
2. The Cart Service produces a Kafka message describing the action.

### Part 3: Checkout and Payment

1. The user checks out, triggering the Order Management Service.
2. The Order Management Service sends a Kafka message after the order is placed.
3. The Payment Service consumes the Kafka message and processes the payment.