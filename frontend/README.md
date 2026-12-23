# AI Website Builder — Frontend (`frontend/`)

Independently runnable React + Vite + TypeScript + Tailwind CSS web app connected to the Spring Boot backend API in `../backend/`.

## Features

- **Authentication:** Signup, login, logout, protected routes, automatic JWT access + refresh token rotation via centralized Axios client (`src/api/client.ts`).
- **Dashboard:** Search, create, rename, toggle public/private visibility, and soft-delete projects.
- **Workspace Editor (`/projects/:projectId`):**
  - AI Chat panel with session management, tool-call indicators, and token usage readouts.
  - File explorer with create, read, edit (`Ctrl/Cmd+S`), and delete operations.
  - Sandboxed live iframe preview rendered directly from project files (`index.html`, `styles.css`, `app.js`), plus Start/Stop Preview controls.
- **Team Collaboration (`/projects/:projectId/members`):** List members, invite `EDITOR`/`VIEWER`, update roles, remove members, or leave project.
- **Billing & Plans (`/billing`):** Live plans from `/api/plans`, current subscription status, checkout URL and customer portal actions.
- **Usage & Limits (`/usage`):** Real-time daily AI token and active preview meters from `/api/usage/today` and `/api/usage/limits`.

## Setup & Commands

```bash
npm install
npm run dev      # Starts Vite dev server at http://localhost:5173 (proxies /api -> http://localhost:8080)
npm run build    # Type-checks and builds production bundle into dist/
npm run preview  # Previews the production build locally
```

Configure a custom backend URL by setting `VITE_API_BASE_URL` (see `.env.example`).
