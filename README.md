# Cricket Scorer Backend

Spring Boot 4.2 (compiled for Java 17), MariaDB, Flyway. Port 8083.

## Run it

```
mvn verify                                            # all tests, on a throwaway MariaDB
mvn spring-boot:run -Dspring-boot.run.profiles=local  # against the local-profile database
mvn spring-boot:test-run                              # on a throwaway database, for the frontend's e2e tests
```

The local profile reads credentials from `application-local-secrets.yml` in this folder. It is ignored by git:

```yaml
spring.datasource:
  username: ...
  password: ...
jwt.secret: ...   # must equal eternivity-auth's
```

## Database

Flyway runs at start-up. V1 describes tables that were created by hand, so on an existing database it is recorded as the baseline and not run. Never change a migration that has been applied.

## How scoring works

Every scoring call carries `X-Scorer-Session` and the version it expects. The server locks the match, checks owner, scorer lease and version, replays the innings through `scoring/`, saves, and returns the whole match. `409` means the caller is out of date or another device is scoring; `422` means the rules forbid it.

The same rules exist in the frontend's `src/engine`. `src/test/resources/scoring-fixtures/fixtures.json` is run by both.

## Production

Needs `db_url_cricketscorer`, `db_username`, `db_password` and `jwt_secret` (see `application-prod.yml`). Pushes to `master`
are tested and built on GitHub, then installed on the production server, which goes back to the previous release if the new
one does not start. Pushes to `develop` go to the test server.

- Run **one** instance: scorer leases, rate limits and live viewers are kept in memory.
- Set `app.cors.allowed-origins` to the frontend's address. It also decides who may send changes.
- Turn off proxy buffering for `/api/public/matches/*/stream`, and allow it to stay open.
- `GET /api/health` is public.
