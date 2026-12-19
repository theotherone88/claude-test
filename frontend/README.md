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

With the demo data on, log in as `test@email.com` (Maria Schneider), `jonas@bank.demo`, `lena@bank.demo` or `admin@bank.demo`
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

## Layout and navigation

Logged-in pages are wrapped in `AppLayout`: the top bar (`TopBar.tsx`), the sidebar (`Sidebar.tsx`) and the
page. The sidebar's links and the phone tab bar's tabs are both defined in `src/navItems.tsx`; a link without
a `to` is a placeholder shown as "soon".

## Mobile first

The app is designed for phones first and widened from there. "Phone" means below Mantine's `sm`
breakpoint (768px):

- `MobileNav.tsx` shows a tab bar along the bottom (Accounts, Insights, Payees, Documents, More) and a
  "More" sheet with the rest; the sidebar and the top bar's links are hidden.
- Tables that do not fit get a phone version: transactions become a list with a sort menu.
- Dialogs open as sheets from the bottom, and form fields use 16px text so iOS Safari does not zoom in.
- The layout leaves room for the iPhone notch and home indicator (`viewport-fit=cover`, `safe-area-inset`).

Use Mantine's responsive props (`w={{ base: '100%', sm: 300 }}`, `hiddenFrom` / `visibleFrom`) rather than
fixed widths. Check every change at 375px wide (for example with the browser's device toolbar):

- no sideways scrolling;
- nothing hidden behind the tab bar;
- tap targets of about 44px or more;
- then check desktop as well.
