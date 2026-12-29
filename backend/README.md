# AgriConnect Farm — Backend

Multi-tenant farm management and produce marketplace SaaS API (MMS 4 final year project).

Every feature from the original project brief is implemented: multi-tenancy,
farm/crop/livestock management, inventory and yield tracking, expense/revenue
tracking, a cross-tenant marketplace, Paystack escrow payments, live weather
lookups, and an analytics dashboard.

## Module map

```
com.agriconnect
├── common/
│   ├── base/BaseEntity.java              # every tenant-scoped entity extends this
│   ├── exception/                        # GlobalExceptionHandler, NotFoundException
│   └── security/SecurityUtils.java       # current tenant/user/role + role-guard helper
├── tenant/                                # TenantContext (ThreadLocal) + Hibernate filter interceptor
├── auth/                                  # Organization (tenant), User, Role, JWT, register/login
├── farm/                                  # Farm, Crop, Livestock — full CRUD, tenant-filtered
├── inventory/                             # InventoryItem, YieldRecord
├── finance/                               # Expense, Revenue — with tenant-wide totals
├── marketplace/                           # Listing, Order — deliberately NOT tenant-filtered (see below)
├── payment/                               # EscrowTransaction, PaystackClient, webhook handling
├── weather/                               # WeatherClient (OpenWeatherMap), per-farm lookup
├── analytics/                             # DashboardSummary — aggregates every module above
└── config/                                # Security, CORS, JWT filter, web config
```

## Multi-tenancy: the one deliberate exception

Farm, Crop, Livestock, InventoryItem, YieldRecord, Expense, and Revenue all
extend `BaseEntity`, which carries a Hibernate `@Filter` restricting every
query to `tenant_id = :tenantId` — enabled automatically per request by
`TenantFilterInterceptor`. This is invisible to service code: `repository.findAll()`
is already tenant-scoped.

**Listing and Order do not extend `BaseEntity`.** A marketplace has to be
browsable across every tenant — a buyer in one organization needs to see
produce listed by farms in a completely different organization. Blanket
tenant filtering would break that by design. Instead:
- `Listing` carries `organizationId` (the seller's tenant) for ownership.
- `Order` carries both `buyerOrganizationId` and `sellerOrganizationId`.
- Ownership is checked explicitly in `MarketplaceService`/`EscrowService`
  (a plain equality check against `SecurityUtils.currentTenantId()`), not by
  a row-level filter.

This is worth stating plainly in your project defense: **multi-tenancy
isolates private operational data, not the public surface built on top of it.**

## Order lifecycle

```
PENDING_PAYMENT --payment webhook--> PAID --seller fulfils--> FULFILLED --buyer confirms, or 7 days pass--> escrow RELEASED
                                                                                       \--buyer reports a problem, seller approves--> escrow REFUNDED
       \--buyer or seller cancels--> CANCELLED (stock returns to the listing)
```

- Placing, cancelling and closing lock the listing row, so concurrent orders
  cannot oversell it. Every order status change locks the order row.
- The buyer releases escrow by confirming delivery of a `FULFILLED` order. If
  they do nothing, it is released `app.escrow.auto-release-days` (7) days after
  fulfilment. It is released only once, and the seller can never do it.
- "Report a problem" stops the automatic release. The funds then stay `HELD`
  until the buyer confirms delivery or the seller's `OWNER`/`ADMIN` approves a
  refund. If the two never agree, a platform admin settles it for either side.
  They must give a reason, which both sides see, and can only act on orders
  with a reported problem.

### Refunds

| Case | Who decides |
|---|---|
| Payment on a cancelled order, or a second payment for the same order | Automatic |
| Buyer reported a problem | The seller's `OWNER`/`ADMIN` or a platform admin approves (the approver is stored) |
| Refund refused by Paystack or with an unclear outcome (`REFUND_FAILED`) | The seller's `OWNER`/`ADMIN` or a platform admin retries; the reason is in `escrow_transactions.refund_note` |

`RefundService` sends refunds every 5 minutes: `HELD` → `REFUND_PENDING` →
`REFUNDED`. Before sending, it looks for an existing refund at Paystack, and it
never resends by itself after an unclear answer. Without `PAYSTACK_SECRET_KEY`
nothing is sent and the money stays `HELD`. `ESCROW_JOBS_ENABLED=false` turns
off both the automatic release and the refunds.

## Role-based access

Four roles inside an organization: `OWNER`, `ADMIN`, `FARMER`, `BUYER`. `SecurityUtils.requireRole(...)`
guards mutating operations — e.g. only `OWNER`/`ADMIN`/`FARMER` can create a
farm or a listing; only `BUYER` can place an order. Violations return `403`
via `GlobalExceptionHandler`.

`PLATFORM_ADMIN` stands outside the organizations and only settles disputes.
It cannot be chosen at sign-up: `PlatformAdminSetup` creates the account at
startup from `PLATFORM_ADMIN_EMAIL` and `PLATFORM_ADMIN_PASSWORD`, and never
promotes an existing account.

## API surface

| Module | Endpoints |
|---|---|
| Auth | `POST /api/auth/register`, `POST /api/auth/login` |
| Farms | `GET/POST /api/farms`, `PUT/DELETE /api/farms/{id}` |
| Crops | `GET/POST /api/crops`, `PUT/DELETE /api/crops/{id}` |
| Livestock | `GET/POST /api/livestock`, `PUT/DELETE /api/livestock/{id}` |
| Weather | `GET /api/farms/{id}/weather` |
| Inventory | `GET/POST /api/inventory`, `PUT/DELETE /api/inventory/{id}` |
| Yield | `GET/POST /api/yield-records`, `DELETE /api/yield-records/{id}` |
| Finance | `GET/POST /api/finance/expenses`, `GET/POST /api/finance/revenues`, `DELETE .../{id}` |
| Marketplace | `GET /api/marketplace/listings` (public), `POST .../listings`, `GET .../listings/mine`, `DELETE .../listings/{id}` |
| Orders | `POST /api/marketplace/orders`, `GET .../orders/mine`, `GET .../orders/against-my-listings`, `POST .../orders/{id}/fulfill`, `POST .../orders/{id}/cancel` |
| Payments | `POST /api/payments/initiate`, `POST /api/payments/webhook` (public), `POST /api/payments/orders/{id}/confirm-delivery`, `POST .../report-problem`, `POST .../approve-refund`, `POST .../retry-refund` |
| Disputes (platform admin) | `GET /api/admin/disputes`, `POST /api/admin/disputes/{orderId}/settle` |
| Analytics | `GET /api/analytics/dashboard` |

## External services (need real keys to actually work)

- **Paystack** — set `PAYSTACK_SECRET_KEY`. Get a free test-mode key at paystack.com.
- **OpenWeatherMap** — set `WEATHER_API_KEY`. Free tier key at openweathermap.org.

Both clients (`PaystackClient`, `WeatherClient`) are written against the real
APIs using Java's built-in `HttpClient` — no extra dependency — but this
sandbox has no internet access, so they were reviewed for correctness but not
exercised against the live services. Test with real test-mode keys before
your demo.

## Prerequisites

- Java 21 or newer (verified on Java 26), Maven 3.9+
- PostgreSQL 16 (or use Docker — see the project root `README.md`)

## Running locally

```bash
# from the project root
docker-compose up -d postgres

# from this backend/ folder
mvn spring-boot:run
```

Or the whole stack from the project root: `docker-compose up --build`.

## Database migrations

Flyway owns the schema (`src/main/resources/db/migration`); Hibernate runs with
`ddl-auto: validate` and refuses to start if an entity and the tables disagree.
The tests build their H2 schema from the same migrations, so drift fails CI.
CI runs the whole suite twice: on H2 and on PostgreSQL 16.

- To change the schema, add a new `V<n>__<description>.sql`. Never edit a
  migration that has already been applied anywhere: Flyway checksums them.
- `V1__baseline.sql` is the schema the old `ddl-auto: update` produced. A database
  created before Flyway is marked as version 1 on first start
  (`baseline-on-migrate`) and only receives `V2` onwards.
- Keep migrations to SQL that both PostgreSQL and H2 (PostgreSQL mode) accept.

## Running the tests

```bash
mvn clean test
```

12 tests from the original auth module, plus:

| Test class | Covers |
|---|---|
| `FarmServiceTest` | Role-guarded create, rejection for wrong role, not-found lookup |
| `MarketplaceServiceTest` | Listing creation, order total calculation, insufficient-stock rejection, sold-out transition |
| `OrderLifecycleIT` | Concurrent orders never oversell, cancel restores stock, only the buyer can release funds and only after fulfilment, late and duplicate payments |
| `ReleaseAndRefundIT` | Automatic release after 7 days, reported problems, automatic and approved refunds, lost replies and refusals from Paystack (local stand-in) |
| `PlatformAdminIT` | Admin account creation, access rules, settling a dispute either way |
| `PaystackClientTest` | HMAC-SHA512 webhook signature verification (valid / tampered / missing) |
| `AnalyticsServiceTest` | Cross-module aggregation and net-profit math |

## Build verification

`mvn clean test` runs **25 tests** and passes. Two compatibility fixes are in
`pom.xml` for Java 26: Mockito is pinned to 5.24.0 and ByteBuddy to 1.17.7.
`WebConfig` also registers the tenant interceptor after Spring's
OpenEntityManagerInView interceptor so the Hibernate tenant filter applies to
the request-scoped EntityManager.
