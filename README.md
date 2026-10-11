# Review Manager

Review Manager is a full-stack web app to keep track of music albums, ratings, genres, listening dates, and owned formats. It includes a Spring Boot backend, a simple web interface served by the same app, and CSV import/export features for bulk updates.


This project is designed as a personal music review archive with a practical workflow: add albums one by one, filter and sort them, edit genres, and perform maintenance operations such as CSV backup/restore and database reset from the UI.

At API level, the core endpoints are exposed under `/api/albums` and `/api/genres`, with built-in pagination and filtering for the album collection.

## Tech Stack

On the backend, the application uses Java 21, Spring Boot, Spring Web MVC, Spring Data JPA, and Spring Security (form login). Data is persisted on MySQL in the default runtime setup, while H2 is available for test scenarios.

The frontend is server-hosted static HTML + vanilla JavaScript, styled with TailwindCSS and Font Awesome from CDN.

Docker support is included through a multi-stage Dockerfile and a Docker Compose setup with three services: the app, MySQL, and phpMyAdmin.

## Run Locally (Maven)

From the project root:

```bash
./mvnw spring-boot:run
```

By default, the app listens on `http://localhost:8080`.

Default credentials come from environment variables in `application.properties`:

- `APP_ADMIN_USER` (default: `admin`)
- `APP_ADMIN_PASSWORD` (default value is configured in the project)

If MySQL is running on a different host or with custom credentials, override:

- `DB_URL`
- `DB_USER`
- `DB_PASSWORD`

## Run with Docker Compose

From the project root:

```bash
docker compose up --build
```

Services exposed by default:

- App: `http://localhost:8080`
- MySQL: `localhost:3306`
- phpMyAdmin: `http://localhost:8081`

You can customize ports and credentials via environment variables such as `APP_PORT`, `DB_PORT`, `PMA_PORT`, `DB_ROOT_PASSWORD`, `APP_ADMIN_USER`, and `APP_ADMIN_PASSWORD`.

## API Docs

Once the app is running, OpenAPI docs are available at:

- `http://localhost:8080/swagger-ui/index.html`

## Tests

Run tests with:

```bash
./mvnw test
```
