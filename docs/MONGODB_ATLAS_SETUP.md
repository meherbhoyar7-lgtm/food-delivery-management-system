# MongoDB Atlas Setup Guide

This backend connects strictly to **MongoDB Atlas** (`food_delivery_db`) using the `MONGODB_URI` environment variable. No database credentials or connection strings are hardcoded in Java code or configuration files.

## 1. Security Rules

- Keep real credentials out of `application.yml`, `README.md`, Java sources, and any Git-tracked file.
- Store only placeholder values in [`backend/.env.example`](../backend/.env.example).
- `.env` and `.env.*` (except `.env.example`) are ignored by [`.gitignore`](../.gitignore).
- **Important**: Spring Boot does **not** automatically load `.env` files. Always export `MONGODB_URI` in your terminal session (or IDE run configuration) before starting the backend.

## 2. Configure `MONGODB_URI` in macOS (`zsh`)

Retrieve your Atlas SRV connection string from MongoDB Atlas (`Cluster0` -> **Connect** -> **Drivers** -> **Java**), using database user `food_app_user` and database `food_delivery_db`.

Use **single quotes** in `zsh` so special characters (`$`, `@`, `!`, `&`) in your password are not expanded by the shell (and URL-encode reserved URI characters such as `@`, `:`, `/`, `#`, `%` if present in the password):

```bash
export MONGODB_URI='mongodb+srv://food_app_user:<YOUR_URL_ENCODED_PASSWORD>@<YOUR_CLUSTER_HOST>.mongodb.net/food_delivery_db?retryWrites=true&w=majority'
export MONGODB_DATABASE=food_delivery_db
```

If you store your variables locally in an untracked `backend/.env` file, load them into your current shell session right before starting Spring Boot:

```bash
cd backend
set -a
source .env
set +a
```

## 3. Run & Verify

```bash
cd backend
./mvnw test
./mvnw spring-boot:run
```

Then verify live MongoDB Atlas ping and OpenAPI documentation:

- Health check: `curl -i http://localhost:8080/api/health`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`
