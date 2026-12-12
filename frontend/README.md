# Tallyy frontend

The React/Vite frontend connects to the Spring Boot API at `http://localhost:8080` by default. To use a different backend URL, set `VITE_API_BASE_URL` before starting Vite.

## Run locally

In a terminal from the `frontend` directory:

```powershell
npm install
npm run dev
```

Open the localhost URL printed by Vite (normally `http://localhost:5173`). The backend must be running and configured with its database first.

Useful checks:

```powershell
npm run lint
npm run build
```

The app supports account sign-in and registration, initial store/branch setup, product and category management, branch inventory, customers, checkout, and order history. It sends authenticated requests using the JWT returned from `/auth/login` or `/auth/signup`.
