# Tallyy

Tallyy is a point-of-sale app with a React/Vite frontend and Spring Boot REST API. The frontend provides account sign-in and registration, store and branch setup, products, categories, inventory, customers, checkout, and order history.

## Prerequisites

- Java 21 or newer
- Node.js compatible with Vite 8 and npm
- MySQL running locally

Create the database once:

```powershell
mysql -u root -p -e "CREATE DATABASE tallyy;"
```

## Run the backend

In a PowerShell terminal:

```powershell
cd .\backend
$env:SPRING_DATASOURCE_URL = "jdbc:mysql://localhost:3306/tallyy"
$env:SPRING_DATASOURCE_USERNAME = "root"
$env:SPRING_DATASOURCE_PASSWORD = "your_mysql_password"
$env:JWT_SECRET = "replace-with-a-random-secret-at-least-32-characters-long"
.\mvnw.cmd spring-boot:run
```

Use your MySQL username and password. Keep the JWT secret private; it must contain at least 32 bytes. The API listens on `http://localhost:8080`.

## Run the frontend

Open a second PowerShell terminal:

```powershell
cd .\frontend
npm ci
npm run dev
```

Open the localhost URL printed by Vite (normally `http://localhost:5173`). The frontend uses `http://localhost:8080` as its API by default. To use another API URL, set `VITE_API_BASE_URL` before starting Vite.

## Verify

Backend tests use an in-memory H2 database and do not require MySQL:

```powershell
cd .\backend
.\mvnw.cmd test
```

Frontend checks:

```powershell
cd .\frontend
npm run lint
npm run build
```
