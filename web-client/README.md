<!--
  ============================================================================
   Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
   Module     : web-client
   File       : README.md
   Author     : Shaamil
   Created    : 2026-12-10
   Purpose    : How to run, test and build the web client. Also stands in
                for the header box of package.json and package-lock.json,
                which are JSON and cannot contain comments.
   Design ref : TRD Section 12
   Traces to  : FR14
  ============================================================================
-->
# web-client

React 19 + TypeScript 5.9 (strict) + Vite 8 + Tailwind CSS 4 + React Router 8. It talks only to the API gateway (`VITE_API_BASE`, default `http://localhost:8080`).

## Run

| How | Command | URL |
|---|---|---|
| With the whole system | `docker compose up --build` (repository root) | http://localhost:5173 |
| Dev mode (hot reload) | `npm ci` then `npm run dev` (gateway must be running) | http://localhost:5173 |

Demo accounts are listed in `PRD.md` Section 9 (for example `admin` / `Admin@123`).

## Check

```bash
npm run typecheck   # tsc -b, strict mode
npm run lint        # ESLint, no explicit any
npm test            # Vitest + Testing Library (component and unit tests)
npm run build       # production build into dist/
```

On Windows Git Bash, start from `cd F:/Projects/ims/web-client` (upper-case drive letter). Starting from `/f/...` makes Vitest load itself twice and every test file fails with "failed to find the current suite".

## Layout

| Folder | Contents |
|---|---|
| `src/api` | `http.ts` (axios instance: JWT on every request, 401 signs out, errors as `ApiError`) and one module per service |
| `src/auth` | `AuthProvider`, `useAuth`, `ProtectedRoute`, role rules (`roles.ts`) |
| `src/components` | layout, nav bar, toasts, dialogs, form fields, history timeline |
| `src/pages` | one component per route (see TRD Section 12) |
| `src/types` | TypeScript types mirroring the services' DTOs |
| `nginx` | nginx site template used by the Docker image |
