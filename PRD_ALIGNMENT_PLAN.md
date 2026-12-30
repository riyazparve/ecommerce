# PRD Alignment Implementation Plan

## Objective

Align the existing ecommerce backend and add the missing product surfaces needed to satisfy the supplied PRD, with no implementation changes until this plan is approved.

## Scope

The implementation will cover:

1. Public gateway and authorization.
2. Complete authentication and account flows.
3. Catalog browsing, categories, product details, and search.
4. Cart and checkout.
5. Order and payment lifecycle.
6. Notifications and receipts.
7. Redis, Elasticsearch, Kafka, load balancing, and deployment integration where justified.
8. Customer-facing UI if a frontend implementation is in scope.
9. Automated functional, integration, security, and end-to-end tests.

## Phase 1: Baseline and contracts

- Confirm and freeze the target service contracts, data ownership, payment providers, UI framework, and production infrastructure.
- Resolve PRD ambiguities, especially:
  - Supported social providers.
  - Required payment methods.
  - MongoDB versus MySQL for cart storage.
  - ELB and Kong deployment target.
  - Redis cache requirements.
  - SES versus another notification provider.
- Create the final API and event schemas.
- Add a traceability matrix from each PRD requirement to implementation and test coverage.

**Exit criteria:** Approved contract decisions and a verified test baseline.

## Phase 2: Security and public entry point

- Add an enforced authentication/authorization boundary.
- Ensure cart and order operations derive the user identity from an authenticated session rather than trusting an arbitrary path ID.
- Protect profile and administrative operations by ownership or role.
- Protect product mutation operations for authorized roles.
- Replace direct public service exposure with Kong routing and an ELB/load-balancer deployment where available.
- Configure TLS and environment-specific secrets.
- Add rate limiting, CORS rules, and service-to-service trust controls.

**Exit criteria:** Unauthorized users cannot access protected APIs or act as another user.

## Phase 3: Account lifecycle

- Complete email registration and login flows.
- Add email verification if included in the approved scope.
- Add social identity-provider login for the approved providers.
- Complete profile and saved-address behavior.
- Harden password reset and verify reset-email delivery.
- Make session duration configurable and document logout/session behavior.

**Exit criteria:** Registration, verification/social login if approved, profile, password reset, and logout work end to end.

## Phase 4: Catalog and search

- Add category listing and category-filtered browsing.
- Preserve pagination and stable sorting.
- Improve product detail responses for images, specifications, description, price, and availability.
- Replace JPA-only keyword search with Elasticsearch.
- Add Elasticsearch indexing on product create/update/delete events.
- Add suggestions and typo correction if supported by the approved provider/configuration.
- Add Redis caching only for approved hot catalog or cart reads.

**Exit criteria:** Category, detail, search, pagination, and cache behavior are verified against the API contract.

## Phase 5: Cart and checkout

- Make cart operations consistently owned by the authenticated user.
- Validate product availability and quantity.
- Keep totals and item snapshots consistent.
- Refresh prices and names before checkout.
- Complete address selection/entry and payment-method selection.
- Define checkout retry and cart-clearing behavior.
- Add Redis-backed cart caching if Redis is approved, with MySQL as the source of truth.

**Exit criteria:** Cart and checkout flows remain consistent under normal, retry, and failure scenarios.

## Phase 6: Payment and order lifecycle

- Implement a provider-neutral payment initiation contract.
- Add an approved selectable method model across supported providers.
- Add signed, verified, and idempotent payment webhooks.
- Publish payment-confirmed, payment-failed, and payment-refunded events.
- Update Order Management asynchronously or through an approved reconciliation API.
- Transition online orders to processing only after verified payment.
- Implement payment receipt/invoice data and retrieval.
- Complete delivery status events and tracking updates.
- Preserve audit-safe order and payment state history.

**Exit criteria:** A completed payment results in a confirmed order exactly once and an available receipt.

## Phase 7: Notifications

- Add notification events for:
  - Registration confirmation or verification.
  - Password reset.
  - Order confirmation.
  - Payment success/failure.
  - Shipment and delivery updates.
- Add durable notification delivery records or retry state.
- Replace or abstract Gmail SMTP as required, with Amazon SES or the selected provider.
- Add a test-mail transport for automated environments.

**Exit criteria:** Each required notification is emitted once semantically and retried safely.

## Phase 8: Customer UI

- Build the UI pages identified by the PRD:
  - Sign up and social sign-in.
  - Login and session-expired state.
  - Forgot/reset password.
  - Profile and saved addresses.
  - Home/category browsing.
  - Search and product details.
  - Cart drawer/page.
  - Checkout/address/payment.
  - Payment processing/success/failure.
  - Order confirmation and receipt.
  - Order history and tracking timeline.
- Integrate UI flows with the gateway rather than calling services directly.
- Add loading, empty, error, and retry states.

**Exit criteria:** Every PRD use case is accessible through the UI and passes end-to-end tests.

## Phase 9: Infrastructure and reliability

- Define database migration strategy for every stateful service.
- Add health checks, readiness checks, logging, metrics, and tracing.
- Define Kafka topic schemas, partitions, retention, duplicate handling, and dead-letter behavior.
- Add retries and timeouts for cross-service HTTP calls.
- Add saga/outbox or reconciliation behavior for checkout and payment consistency.
- Document local, dev, UAT, AWS, and container deployment profiles.
- Move provider credentials and application secrets to runtime secret management.

**Exit criteria:** Services can be deployed, observed, recovered, and scaled according to the target design.

## Phase 10: Verification

- Expand unit tests around authorization, validation, state transitions, and provider callbacks.
- Expand AFT to cover:
  - Social/account flows.
  - Category and search.
  - Cart and checkout.
  - Order history and tracking.
  - Verified payment callback and receipt flow.
  - Notification events and delivery state.
- Add contract tests for service-to-service and event schemas.
- Run the full Maven reactor and Docker Compose stack.
- Run security checks on auth, authorization, secrets, callbacks, and public endpoints.
- Re-run the PRD traceability matrix and address remaining gaps.

**Exit criteria:** All approved PRD requirements have automated coverage or an explicitly approved manual acceptance test.

## Delivery sequence

The recommended implementation order is:

1. Baseline contracts and infrastructure decisions.
2. Authentication and authorization.
3. Catalog/search/category foundation.
4. Cart and checkout.
5. Payment/order state reconciliation.
6. Notifications and receipts.
7. Customer UI.
8. Reliability, observability, and full acceptance tests.

This order prioritizes security and state consistency before UI integration.

## Recommended approval decisions

Please approve or amend:

1. **Frontend:** Add a customer-facing UI, and choose framework or confirm that backend alignment alone is desired. - Use Spring Framework for UI development.
2. **Social login:** Specify providers, such as Google and Facebook. - Implement both Google and Facebook.
3. **Payments:** Confirm Stripe, Razorpay, or both as providers and list supported methods. - Implement both Stripe and Razorpay.
4. **Cart storage:** Confirm MySQL plus optional Redis, as opposed to MongoDB as the PRD originally suggests. - Use MySQL for cart storage.
5. **Search:** Confirm Elasticsearch is required. - this is optional.
6. **Public infrastructure:** Confirm Kong and an external load balancer as deployment requirements. - optional for now will pick this up later
7. **Notifications:** Confirm Amazon SES or select another provider. Amazon SES or Gmail anyone will be fine
8. **Scope:** Confirm whether payment banking and card options, receipts, and saved addresses are required in the same implementation. - payment receipts and saved addresses are required.

## Approval status

**Approved implementation decisions**

1. Use Spring Framework and Thymeleaf for the customer-facing UI.
2. Implement Google and Facebook social login.
3. Implement both Stripe and Razorpay integrations.
4. Use MySQL for cart persistence.
5. Elasticsearch is optional and not required for the initial alignment implementation.
6. Kong and an external load balancer are deferred.
7. Gmail or Amazon SES are acceptable notification providers; the existing Gmail SMTP integration will remain configurable.
8. Payment receipts and saved addresses are required.

## Approval gate

**No implementation changes will be made until the plan is approved.**

After approval, implementation should begin with Phase 1 contract decisions and Phase 2 authorization/gateway work. This gate can be documented with: `Approved as written` or `Approved with changes: ...`.
