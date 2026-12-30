# Deploying to Render

## Create the PostgreSQL database

Create a new, empty Render PostgreSQL database in the same region as the web service. Use its internal hostname and credentials; the startup migration expects Flyway to own the schema history.

## Create the web service

Connect the backend repository as a Docker web service and set the Dockerfile path to `./dockerfile` (the repository filename is lowercase). The service reads Render's `PORT` variable and binds to `0.0.0.0`.

Set these environment variables on the Render web service:

| Variable | Value |
| --- | --- |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://<INTERNAL_HOST>:5432/<DATABASE_NAME>` |
| `SPRING_DATASOURCE_USERNAME` | Render PostgreSQL username |
| `SPRING_DATASOURCE_PASSWORD` | Render PostgreSQL password |
| `SESSION_COOKIE_SECURE` | `true` |
| `SERVER_FORWARD_HEADERS_STRATEGY` | `framework` |
| `CLOUDINARY_CLOUD_NAME` | Cloudinary cloud name |
| `CLOUDINARY_API_KEY` | Cloudinary API key |
| `CLOUDINARY_API_SECRET` | Cloudinary API secret |
| `CLOUDINARY_FOLDER` | Optional folder, default `cafe-management/products` |

Do not set `PORT` manually; Render supplies it. Do not use Render's raw `postgres://` connection string as the JDBC URL.

Set the Render health check path to `/api/menu`. On first startup, Flyway creates the schema and Hibernate validates it; check the deploy logs for Flyway version 5 and a successful application startup.

## Operational notes

- The current servlet sessions are in memory. Run one instance initially; restarts invalidate active sessions. Multiple instances require a shared session store.
- The Android app must use the deployed HTTPS URL instead of the local emulator URL.
- Keep database credentials in Render environment settings, not in this repository.
