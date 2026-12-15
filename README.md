# Golden Sales

Sales, credit and stock management for small retail and wholesale shops. An Android app (Kotlin, Jetpack Compose) talks to four Spring Boot services.

| Service | Folder | Port | Owns |
|---|---|---:|---|
| Auth | `auth-service/` | 8081 | Users, roles, login (issues JWTs) |
| Product | `backend/` | 8080 | Products, prices, stock |
| Customer | `customer-service/` | 8082 | Customers |
| Sales | `sales-service/` | 8083 | Sales, payments, refunds, balances, reports |

Each service has its own PostgreSQL database and Flyway migrations. All four share one `JWT_SECRET` (HS256).

## Roles

| | Owner (`ADMIN`) | Salesperson (`USER`) |
|---|:---:|:---:|
| View products and customers | ✓ | ✓ |
| Create sales (with discount and amount paid now) | ✓ | ✓ |
| Take payments | Any sale | Own sales only |
| See sales and reports | Everyone's | Own only |
| Add or edit products and customers | ✓ | |
| Cancel sales, refund payments | ✓ | |
| Customer balances, CSV export, audit | ✓ | |
| Manage users and roles | ✓ | |

New registrations are salespeople. The first owner is created from `BOOTSTRAP_ADMIN_*` (below); after that, owners promote people in the app under **More → Manage users**.

## Run it locally

Needs Java 21 and Docker. On Windows use `gradlew.bat` instead of `./gradlew`.

```bash
# 1. Database (creates authdb, productdb, customerdb, salesdb)
docker compose up -d

# 2. Configuration
cp .env.example .env
#    set JWT_SECRET (openssl rand -base64 32) and BOOTSTRAP_ADMIN_PASSWORD
set -a; source .env; set +a

# 3. Services: one terminal each, with the same environment
./gradlew :auth-service:bootRun
./gradlew :backend:bootRun
./gradlew :customer-service:bootRun
./gradlew :sales-service:bootRun

# 4. Tests
./gradlew :auth-service:test :backend:test :customer-service:test :sales-service:test
```

The root build includes the Android app, which needs the Android SDK (Android Studio installs it). Without it, add `-PbackendOnly` to any of the commands above.

Then open the project in Android Studio and run the `app` module on an emulator. It reaches your computer at `10.0.2.2`. Sign in with the bootstrap owner account.

### Pointing the app at another server

Add to `local.properties` (or `gradle.properties`):

```properties
goldenSales.authUrl=https://auth.example.com/
goldenSales.productUrl=https://products.example.com/
goldenSales.customerUrl=https://customers.example.com/
goldenSales.salesUrl=https://sales.example.com/
```

Cleartext HTTP is only allowed for `10.0.2.2` (see `app/src/main/res/xml/network_security_config.xml`); real servers need HTTPS.

## Environment variables

| Variable | Used by | Notes |
|---|---|---|
| `JWT_SECRET` | all | Base64, at least 32 bytes. Must be identical everywhere. |
| `JWT_EXPIRATION_MS` | auth | Token lifetime, default 1 hour |
| `BOOTSTRAP_ADMIN_EMAIL`, `BOOTSTRAP_ADMIN_PASSWORD`, `BOOTSTRAP_ADMIN_NAME` | auth | Creates the first owner if that email doesn't exist. Never changes an existing account. |
| `AUTH_DATABASE_*` | auth | `_URL`, `_USERNAME`, `_PASSWORD` |
| `DATABASE_*` | product | |
| `CUSTOMER_DATABASE_*` | customer | |
| `SALES_DATABASE_*` | sales | |
| `PRODUCT_SERVICE_URL`, `CUSTOMER_SERVICE_URL` | sales | Defaults `http://localhost:8080` and `:8082` |
| `REPORT_TIME_ZONE` | sales | e.g. `Asia/Kolkata`; default `UTC`. Decides what "today" means in reports. |
| `DOWNSTREAM_TIMEOUT` | sales | Calls to product/customer services, default `5s` |
| `AUTH_PORT`, `PORT`, `SALES_PORT` | | Ports for auth, product/customer, sales. Don't set `PORT` when running product and customer on one machine. |
| `CORS_ALLOWED_ORIGINS` | auth | Only for a future web client |

## API overview

All endpoints except register, login and health need `Authorization: Bearer <token>`.

**Auth (8081)**: `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/auth/me`, `GET /api/auth/users` (owner), `PATCH /api/auth/users/{id}` with `{role, active}` (owner).

**Products (8080)**: `GET /api/products?search=&page=&size=&sort=`, `GET/PUT/DELETE /api/products/{id}`, `POST /api/products`. DELETE deactivates. `POST /api/products/stock/deduct|restore` accept only the sales service's internal `SERVICE` token.

**Customers (8082)**: `GET /api/customers?search=`, `GET /api/customers/phone/{phone}`, `GET/PUT/DELETE /api/customers/{id}`, `POST /api/customers`.

**Sales (8083)**:
- `POST /api/sales`:
  ```json
  { "customerId": 1,
    "items": [{ "productId": 2, "quantity": 3 }],
    "discountAmount": 20.00,
    "payment": { "amount": 100.00, "paymentMethod": "UPI", "reference": "optional" } }
  ```
  Prices come from the product service, never the client. Stock is deducted (409 if short). Whatever isn't paid becomes the customer's balance.
- `GET /api/sales?status=&customerId=&from=&to=`, `GET /api/sales/{id}`. Responses include `paidAmount` and `outstandingAmount`.
- `PATCH /api/sales/{id}/cancel` (owner): only once payments are fully refunded. Returns the stock.
- `POST|GET /api/sales/{id}/payments`; `POST|GET /api/payments/{id}/refunds` (owner)
- `GET /api/customers/{id}/debt`, `/api/customers/debts`, `/api/customers/{id}/payments`, `/api/customers/{id}/refunds` (owner)
- `GET /api/sales/reports/summary|daily?from=&to=`, `/audit` and `/export` (CSV, owner)

Errors: product, customer and auth return problem details (`detail`); sales returns `{status, error, message, path}`.

## Known limitations and next steps

- **No gateway.** The app calls four base URLs, and sales serves some `/api/customers/...` paths. A gateway needs path-based routing for those.
- **Stock and sales are separate transactions.** If saving a sale fails after stock was taken, the sales service puts it back; if that also fails, it logs an error for manual correction.
- **Role changes reach the other services on next login.** Those services trust the role inside the token until it expires (1 hour by default); the auth service checks the database on every request.
- **Shared HMAC secret.** Any service holding `JWT_SECRET` can mint tokens. Moving to asymmetric keys (auth signs, others verify) would tighten this.
- **Android:** session token in DataStore (not encrypted); lists load the first 50–100 rows with search instead of paging; no offline cache yet (Room and WorkManager are planned).
- Not built yet, from the handoff doc: SKU, category and reorder level, stock adjustments with reasons, customer ledger with running balance, owner-created staff accounts, password reset, OCR bill scanning, WhatsApp/SMS reminders.

See `PHASE-0.md` for the earlier product/customer stabilisation notes.
