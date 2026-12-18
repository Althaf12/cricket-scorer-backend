# Cricket Scorer Backend

## Development

- Java 20
- Maven
- Port: `8083`
- MySQL database: dedicated `cricket_scorer`

```powershell
mvn test
mvn package
java -jar target/cricket-scorer-backend-0.0.1-SNAPSHOT.jar --spring.profiles.active=local
```

## Environment

The production profile requires `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET`. Do not commit secrets.
The local profile also requires `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET`; no repository defaults are provided for those values.

Local profile:

- `spring.datasource.*`
- `jwt.secret` must match Eternivity Auth.
- `app.cors.allowed-origins` should include the Cricket frontend origin.

## Database

Flyway migrations are under `src/main/resources/db/migration`. `ddl-auto=none`.

## API documentation

When the application is running, Springdoc UI is normally available at `/swagger-ui/index.html`.

## Health

`GET /api/health` is public.

## Production deployment checklist

- Create/use only a dedicated `cricket_scorer` MySQL database.
- Configure Flyway and run migrations before starting application traffic.
- Configure CORS only for the deployed Cricket frontend origin.
- Ensure SSE/proxy buffering is disabled or tuned for `/api/public/**/stream`.
- Terminate HTTPS at the approved reverse proxy and keep auth cookies `Secure`/appropriate `SameSite`.
- Do not enable production deployment or modify Cloudflare/Nginx/database infrastructure without approval.
