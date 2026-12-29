# AgriConnect Farm

[![CI](https://github.com/BigLyonsTech/AgriConnect/actions/workflows/ci.yml/badge.svg)](https://github.com/BigLyonsTech/AgriConnect/actions/workflows/ci.yml)

Multi-tenant farm management and produce marketplace SaaS — MMS 4 final year project.

```
agriconnect-farm-project/
├── backend/            Spring Boot API — see backend/README.md
├── frontend/           React + Vite SPA — see frontend/README.md
└── docker-compose.yml  Runs Postgres + backend + frontend together
```

## Feature completeness

Every module from the original project brief is implemented end-to-end
(backend API + frontend UI), not just auth:

| Module | Backend | Frontend |
|---|---|---|
| Multi-tenant auth (register/login/JWT) | ✅ | ✅ Landing → Register/Login → Dashboard |
| Farm management | ✅ | ✅ Farms page |
| Crop & livestock tracking | ✅ | ✅ Crops & Livestock page |
| Weather insights per farm | ✅ (OpenWeatherMap) | ✅ Inline on Farms page |
| Inventory & yield tracking | ✅ | ✅ Inventory page |
| Expense & revenue tracking | ✅ | ✅ Finance page with live profit calc |
| Marketplace (cross-tenant listings) | ✅ | ✅ Marketplace page (browse + sell) |
| Orders | ✅ | ✅ Orders page |
| Escrow payments (Paystack) | ✅ (real API client + webhook) | ✅ Pay/fulfill/confirm delivery flow |
| Analytics dashboard | ✅ | ✅ Real numbers on Dashboard |

## Architecture highlight: two-tier multi-tenancy

Most data (Farm, Crop, Livestock, Inventory, Finance) is strictly isolated
per tenant via a Hibernate row-level filter — invisible to application code.
Marketplace data (Listing, Order) is a deliberate exception: it's designed to
be visible **across** tenants, with ownership checked explicitly instead of
filtered automatically. Both patterns are documented in code comments in
`backend/src/main/java/com/agriconnect/marketplace/` — worth highlighting in
your project defense as evidence of deliberate design, not an oversight.

## Running everything at once

```bash
cp .env.example .env   # optional: add API keys / change the Postgres port
docker-compose up --build
```

| Service | Port |
|---|---|
| `postgres` | 5432 (or `POSTGRES_HOST_PORT`) |
| `backend` | 8080 |
| `frontend` | 5173 |

All three containers have healthchecks (the backend uses `/actuator/health`),
and each one starts only after the service it depends on is healthy. Open
`http://localhost:5173`.

## External services

Two features need real API keys to actually function: **Paystack** (payments)
and **OpenWeatherMap** (weather). Set `PAYSTACK_SECRET_KEY` and
`WEATHER_API_KEY` in your shell or in the root `.env`; docker-compose passes
them to the backend. Without them, those endpoints return 502 and everything
else still works.

## Deploying

Backend and database on Render, frontend on Vercel: see [`docs/DEPLOYMENT.md`](docs/DEPLOYMENT.md).

## Running each half separately

```bash
# backend
cd backend && mvn spring-boot:run
cd backend && mvn clean test

# frontend
cd frontend && npm install && cp .env.example .env && npm run dev
```

## Known limitation from this build environment

The project was originally written in a sandbox without Maven, Node, or
internet access. It has since been built and verified on a real machine
(Java 26, Maven 3.9, Node 26, PostgreSQL 16):

- `mvn clean test` — **32 tests pass**, including `TenantIsolationIT`, which
  proves a second org can't list, read, edit, delete or attach records to
  another org's farms, crops, livestock, inventory, finance or yield data
- `npm install && npm run build` — **passes**
- Full API smoke test (register → farm → crop → inventory → finance →
  marketplace listing → order → analytics) — **passes**

Two fixes were applied to make this work on **Java 26** (see `backend/pom.xml`):
Mockito was upgraded to 5.24.0 and ByteBuddy to 1.17.7 (the versions bundled
with Spring Boot 3.3.4 cannot instrument Java 26 class files). A
`TenantFilterInterceptor` ordering fix was also applied so the Hibernate
tenant filter runs after Spring's OpenEntityManagerInView interceptor.

## Registering as a BUYER

Registration now asks whether you're joining as a **Farmer / Cooperative**
(OWNER) or a **Buyer / Market trader** (BUYER). OWNER remains the default.
ADMIN and FARMER roles cannot be self-assigned at sign-up.

## Live demo, video and guided tour

On the landing page, **▶ Watch Demo** opens a popup with an animated video
walkthrough and a step-by-step guided tour. **Try as a farmer** and **Try as a
buyer** open a ready-made demo account with no sign-up (`POST /api/auth/demo`,
optionally `?as=buyer`). It is seeded on first use with farms, crops,
livestock, inventory, finance, marketplace listings, and a paid order whose
escrow is held, so you can go straight to *Mark Fulfilled* as the farmer, then *Confirm
Delivery* as the buyer.
Set `app.demo.enabled=false` to turn it off. To refresh the video and tour
images, see `frontend/public/demo/README.md`.

## Suggested demo script

Register an org as OWNER → add a farm → add a crop → check its weather →
record inventory and an expense → create a marketplace listing → register a
second org as BUYER (separate browser/incognito) → browse and order the
listing → pay → back in the OWNER account, mark fulfilled → as the BUYER, confirm
delivery to release the funds →
check the Dashboard numbers update throughout. This single flow demonstrates
multi-tenancy, RBAC, CRUD, cross-tenant marketplace logic, external API
integration, and payments in one pass — the exact "golden workflow" from the
original project pitch.
