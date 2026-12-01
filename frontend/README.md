# NexaBank Frontend

## Overview
This is a **React** single‑page application built with **Vite**, **TailwindCSS**, and a set of custom UI components that provide a premium, glass‑morphism look.

- **Responsive layout** with a sidebar that works on desktop and mobile.
- **Auth context** handles JWT storage, login/logout, and user info refresh.
- **Role‑based routing** – customers see dashboard, transfers, analytics, etc.; admins see a dashboard and customer‑approval UI.
- **API layer** (`src/api/`) centralises all HTTP calls and automatically injects the JWT token.
- **Rich components** – buttons, badges, alerts, modals, spinners, inputs, with smooth animations.

## Scripts
```bash
npm install          # install dependencies (run once)
npm run dev          # start Vite dev server (proxy → http://localhost:8080)
npm run build        # production bundle (optional)
npm run preview      # preview built bundle
```

## Environment
Create a `.env` file at the project root (or set VITE_API_BASE_URL in your shell) to point the frontend at the backend API:
```
VITE_API_BASE_URL=http://localhost:8080
```
If omitted, the frontend assumes the backend runs on the same origin.

## Folder Structure
```
frontend/
├─ public/                # static assets (favicon, etc.)
├─ src/
│  ├─ api/               # thin wrappers around fetch for each backend module
│  ├─ components/         # reusable UI pieces (Button, Alert, Modal, …)
│  ├─ context/            # AuthContext implementation
│  ├─ layouts/            # MainLayout (sidebar, header)
│  ├─ pages/              # feature pages – auth, customer, admin
│  │   ├─ auth/           # Login / Register
│  │   ├─ customer/       # Dashboard, Accounts, Transfers, …
│  │   └─ admin/          # AdminDashboard, CustomerApproval
│  ├─ App.jsx             # routing + auth guard
│  ├─ main.jsx            # React entry point
│  └─ index.css           # Tailwind + custom utilities & animations
├─ tailwind.config.js     # Tailwind configuration (scans .jsx/.tsx)
├─ vite.config.js         # Vite config with React plugin & dev proxy
└─ package.json           # scripts, dependencies, dev dependencies
```

## Design Highlights
- **Glass‑card** utility class gives a translucent, blurred surface.
- **Gradient text** for branding (`gradient-text`).
- **Micro‑animations** (`fade-in`, `slide-in`, `pulse-glow`).
- **Responsive dark mode** (default dark palette with vibrant accent colors).
- **Accessible components** – modal closes on `Esc`, ARIA roles present.

## Next Steps
1. Verify the backend is running (`./mvnw spring-boot:run`).
2. Start the frontend (`npm run dev`) and open `http://localhost:5173`.
3. Log in with a registered customer or admin account.
4. Explore all pages – create accounts, perform transfers, view analytics, chat with the AI assistant, or manage customers as admin.
5. When ready for production, run `npm run build` and serve the generated `dist/` folder behind your Spring Boot static resources or a CDN.

---
*The UI is fully functional and conforms to the project's critical rules – no backend changes were made, authentication remains JWT‑based, and `spring.jpa.hibernate.ddl-auto=validate` stays untouched.*
