# The Bank of Milk Snatcher Thatcher

A small online banking demo. Customers can:

- see their accounts and transactions, with search, sorting and paging;
- open accounts, and close them once they are empty;
- send money to their own accounts, to saved payees, to other customers by name or to any account number.
  Every transfer is confirmed in a dialog first, and payments to others have a daily limit;
- save payees under a nickname of their own;
- see insights: money in and out per month, balances over time and the payees they send most to;
- view the major stock market indices (S&P 500, DAX, FTSE 100, Nikkei 225 and more) by region, with each
  one's day change and a chart over 1 month to 1 year. These are **sample values** stored in the database,
  not real prices, until a market data provider is connected;
- manage their debit cards: freeze and unfreeze a card, report it lost and order a replacement;
- upload documents (PDF, PNG, JPEG or WebP, up to 10 MB) such as payslips or contracts, and give each a
  title, category, date and description; only the owner can see them;
- edit their profile (name, address, occupation) and change their email and password, which needs the
  current password;
- download PDF statements, for a whole period or for selected transactions only;
- read the privacy policy and download everything stored about them as one JSON file (GDPR).

The app is built mobile first. On phones a tab bar along the bottom replaces the sidebar and the header
links, transactions show as a list, and dialogs open as sheets from the bottom of the screen.

The repository holds two apps:

| Part | Where | What |
|---|---|---|
| Backend | repo root (`pom.xml`, `src/`) | Spring Boot REST API on port 8080 |
| Frontend | [`frontend/`](frontend/) | React single-page app, which calls the backend's `/api` |

## Tech stack

**Backend**
- Java 25, Spring Boot 4.2 (Spring MVC, Spring Data JPA, Bean Validation)
- Spring Security with session login (`JSESSIONID` cookie) and CSRF protection (`XSRF-TOKEN` cookie,
  sent back in the `X-XSRF-TOKEN` header)
- H2 **in-memory** database: all data is lost on restart, and demo data is loaded again at startup
- PDFBox 3 for PDF account statements
- springdoc-openapi: OpenAPI spec at `/v3/api-docs`, Swagger UI at `/swagger-ui.html`
- Errors are returned as RFC 9457 `application/problem+json`

**Frontend**
- React 19 and TypeScript, built with Vite
- Mantine 9 UI components, TanStack Query for server data, React Router
- `openapi-fetch` with types generated from the backend's OpenAPI spec (`src/api/schema.d.ts`)
- oxlint for linting

More detail on the frontend is in [frontend/README.md](frontend/README.md).

## Project layout

```
src/main/java/com/example/springapp/
  api/          REST controllers, request/response DTOs, error handling
  service/      business logic: accounts, transfers, cards, insights, documents, data export
  model/        JPA entities (Customer, Account, Transaction, Card, CustomerDocument, ...)
  repository/   Spring Data repositories
  security/     login, CSRF, access checks, first-admin bootstrap
  pdf/          PDF statement rendering and the logo
  demo/         demo data seeder
src/main/resources/application.yaml   configuration
src/test/                             tests (MockMvc integration and unit tests)
frontend/                             React app (has its own README)
Dockerfile, frontend/Dockerfile       container images
compose.yaml                          both apps together in Docker
render.yaml                           Render.com deployment
```

## Run locally without Docker

**Needs:** JDK 25 or newer, Maven 3.9+, and Node.js 22 or newer with npm.

1. Start the backend from the repo root. It listens on http://localhost:8080.

   ```bash
   mvn spring-boot:run
   ```

2. In a second terminal, start the frontend dev server. It listens on http://localhost:5173.

   ```bash
   cd frontend
   npm install
   npm run dev
   ```

3. Open http://localhost:5173. Vite forwards `/api` to the backend on port 8080, so the browser sees a
   single origin and the session and CSRF cookies work without CORS. To use a backend somewhere else,
   start the frontend with `BACKEND_URL=http://host:port npm run dev`.

The API documentation is at http://localhost:8080/swagger-ui.html while the backend runs.

## Run with Docker

**Needs:** Docker with Docker Compose. No Java or Node is needed on your machine.

From the repo root:

```bash
docker compose up --build
```

Then open http://localhost:3000. Stop with `Ctrl+C`, or run `docker compose down` if you started it with `-d`.

What runs:
- `backend` is built from [`Dockerfile`](Dockerfile): Maven builds the jar, which then runs on a slim
  Java 25 runtime as a non-root user. Its port is not published to your machine.
- `frontend` is built from [`frontend/Dockerfile`](frontend/Dockerfile): Node builds the app, and nginx
  serves it on port 3000 and forwards `/api` to the backend.

To also reach the backend directly, for example for Swagger UI, uncomment the `ports` lines for
`backend` in [`compose.yaml`](compose.yaml).

## Demo logins

With demo data on (the default), these users exist, all with the password `pass`:

| Email | Role |
|---|---|
| `test@email.com` | customer (Maria Schneider) |
| `jonas@bank.demo` | customer |
| `lena@bank.demo` | customer |
| `admin@bank.demo` | admin |

They come from [`DemoDataSeeder`](src/main/java/com/example/springapp/demo/DemoDataSeeder.java), together
with accounts and about three months of transactions. You can also create a new customer on the
sign-up page.

## Configuration

Set these as environment variables (all optional):

| Variable | Default | Purpose |
|---|---|---|
| `BANKAPP_DEMO_DATA` | `true` | Load the demo customers and transactions at startup. Turn it off anywhere the data matters. |
| `BANKAPP_SECURE_COOKIES` | `false` | Mark the session cookie `Secure`. Set to `true` when served over HTTPS. |
| `BANKAPP_MARKET_SAMPLE_DATA` | `true` | Load the sample stock market indices and a year of made-up daily values at startup. |
| `BANKAPP_DAILY_TRANSFER_LIMIT` | `5000` | Most a customer may send to *other* customers per day, per currency. Moving money between their own accounts does not count. |
| `BANKAPP_ADMIN_EMAIL`, `BANKAPP_ADMIN_PASSWORD` | not set | If both are set, an admin with these credentials is created at startup. |
| `SPRING_SERVLET_MULTIPART_MAXFILESIZE` | `10MB` | Largest document a customer may upload. Raise `SPRING_SERVLET_MULTIPART_MAXREQUESTSIZE` (`11MB`) with it. |
| `BACKEND_URL` (frontend only) | `http://localhost:8080` in dev, `http://backend:8080` in Docker | Where the frontend forwards `/api`. |

The daily limit starts over at midnight in the time zone set by `bankapp.statement.time-zone` (UTC by
default), the same zone used for dates on statements.

Other settings, such as the session timeout and that time zone, are in
[`application.yaml`](src/main/resources/application.yaml).

Uploaded documents are stored in the database, so with the default in-memory H2 they are lost on every
restart, like all other data. A real deployment would keep them in a persistent store (and scan them for
viruses).

## Tests and checks

Backend tests, from the repo root:

```bash
mvn test
```

Frontend type check, lint and production build, from `frontend/` (also check every UI change at phone
width, 375px, as well as on desktop; see [frontend/README.md](frontend/README.md#mobile-first)):

```bash
npm run lint
npm run build
```

After changing the API, regenerate the frontend's API types while the backend is running:

```bash
cd frontend
npm run gen:api
```

## Deployment

[`render.yaml`](render.yaml) deploys both containers to Render's free plan as a Blueprint. The comments in
that file explain the settings.
