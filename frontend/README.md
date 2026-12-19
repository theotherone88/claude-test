# The Bank of Milk Snatcher Thatcher: frontend

React + TypeScript + Vite, talking to the Spring app's `/api`.

## Run it

Start the backend on :8080 (`mvn spring-boot:run` in the repo root), then:

```bash
npm install
npm run dev
```

Open http://localhost:5173. Vite proxies `/api` to the backend, so the browser sees one origin and the
session (`JSESSIONID`) and CSRF (`XSRF-TOKEN`) cookies work without CORS. Point it elsewhere with
`BACKEND_URL=http://host:port npm run dev`.

With the demo data on, log in as `waldi@bank.demo` (Maria Schneider), `jonas@bank.demo`, `lena@bank.demo` or `admin@bank.demo`
(password: see `DemoDataSeeder`).

## Run it in Docker

From the repo root, `docker compose up --build` starts the backend and this frontend; open
http://localhost:3000. The frontend image ([Dockerfile](Dockerfile)) builds the app with Node and serves it
with nginx, which proxies `/api` to `BACKEND_URL` (default `http://backend:8080`, the Compose service), so
the browser again sees one origin. The backend publishes no port of its own there.

## API types

`src/api/schema.d.ts` is generated from the backend's OpenAPI spec. Regenerate it after changing the API,
with the backend running:

```bash
npm run gen:api
```

`--properties-required-by-default` marks response fields as always present (springdoc does not mark record
components required). The generator still needs TypeScript 5, so the script runs it through `npx` with its own
TypeScript instead of the project's.

## How requests work

`src/api/client.ts` wraps [openapi-fetch](https://openapi-ts.dev/openapi-fetch/):

- POST/PUT/DELETE get the `X-XSRF-TOKEN` header from the `XSRF-TOKEN` cookie. Logout deletes that cookie, so
  when it is missing a `GET /api/me` fetches a fresh one first.
- Non-2xx responses are thrown as `ApiError`, carrying the backend's problem+json (`detail`, field `errors`).
- A 401 on any call clears the cached user, which sends the app back to the login page.

Server state lives in TanStack Query; `src/auth.ts` holds the login, logout and current-user hooks.
