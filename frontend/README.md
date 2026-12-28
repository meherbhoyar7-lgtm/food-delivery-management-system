# CraveRoute Frontend (`food-delivery-system/frontend`)

React + TypeScript + Vite + Tailwind CSS frontend for the Food Delivery Order Management System.

## Environment Configuration

Copy `.env.example` to `.env` (never commit `.env`):

```bash
cp .env.example .env
```

Default configuration:

```env
VITE_API_BASE_URL=http://localhost:8080
```

## Development Commands

```bash
npm install
npm run dev      # Starts Vite dev server on http://localhost:5173
npm run build    # Runs TypeScript check (tsc -b) and Vite production build
npm run lint     # Runs oxlint checks
```

## Implemented Frontend Phases

- **Phase 1**: Vite + TypeScript + Tailwind CSS initialization, design tokens, reusable UI primitives, routing, and live `/api/health` status check.
- **Phase 2**: JWT authentication (`POST /api/auth/login`, `POST /api/auth/register`), session restoration (`GET /api/users/me`), React Hook Form + Zod validation, protected routes, and role-based routing (`CUSTOMER`, `RESTAURANT`, `DELIVERY_PARTNER`, `ADMIN`).
