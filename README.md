# Goodtime.today

Goodtime.today has a Vite single-page frontend backed by a Java 21 Spring Boot 3.5 API and PostgreSQL. The frontend reads the active visitor, profiles, location, Panchang, and timing windows through `/api/v1`.

## Run locally

Install Java 21, Maven, Node.js, and either PostgreSQL command-line tools or Docker with Compose. Run from the repository root.

```sh
npm ci
npm run dev
```

Open [Goodtime](http://127.0.0.1:5173/) after the launcher reports that it is ready. The launcher starts PostgreSQL, waits for Spring Boot to confirm the connection, and verifies the frontend proxy. The database stays available between runs and persists its records in `.goodtime/postgres` for native PostgreSQL or in the Compose volume. The launcher uses loopback port 55433 by default for its database. Set `GOODTIME_POSTGRES_PORT` to use another port, or set `DB_URL` to use an existing database. Set `GOODTIME_JAVA_HOME` if Java 21 is installed outside your standard path.

### Run services separately

For separate terminals, run:

```sh
docker compose up -d
docker compose ps
mvn spring-boot:run
```

Open [Swagger UI](http://localhost:8080/swagger-ui.html) or the [OpenAPI document](http://localhost:8080/v3/api-docs). Compose supplies a PostgreSQL 16 instance with a health check and persistent volume. PostgreSQL is bound to the loopback interface on port 5432. The default database is `goodtime_db`, with user `goodtime` and password `goodtime_pass` for local development.

| Variable | Purpose |
| --- | --- |
| `DB_URL` | PostgreSQL JDBC URL |
| `DB_USER`, `DB_PASSWORD` | PostgreSQL credentials |
| `CORS_ORIGINS` | Comma-separated allowed browser origins. Defaults cover local Vite development and preview. |
| `SECURE_COOKIE` | Set to `true` when serving the API behind HTTPS. |
| `SERVER_PORT` | Override the API port when needed. Defaults to 8080. |

Flyway applies the schema and reference data on startup. Hibernate validates the resulting schema. For a local PostgreSQL service already using port 5432, configure the app to connect to a dedicated database on that service or remap the Compose port and set `DB_URL`. Use distinct database credentials for a hosted environment.

In a second terminal, run `npm ci` and `npm run dev:ui`. Vite proxies `/api` to `http://127.0.0.1:8080`. If the API runs elsewhere, set `GOODTIME_API_TARGET` before starting Vite. For production, serve the SPA and proxy `/api` on the same origin so the browser can retain its visitor cookie.

A first visit shows the onboarding prompt. Choose a language, enter the birth date, and use browser location or enter coordinates and an IANA time zone. Birth-time windows come from the API. Saving the profile activates it in PostgreSQL. A failed request shows a Retry action.

## API examples

The first API request creates an anonymous visitor. Keep the `gt_visitor_id` cookie or send the returned token in the `X-Visitor-Id` header. A visitor token grants access to that visitor’s profiles, so keep it private. Browser requests using cookies across origins should send credentials. The first created profile becomes active, and a timeline request without `profileId` uses the active profile when present.

These examples use POSIX shell syntax. On Windows, use `curl.exe` and adapt the variable syntax or use Swagger UI.

```sh
API=http://localhost:8080/api/v1

# Initialize and retain the visitor session.
curl -i -c goodtime.cookies "$API/profiles"

# Resolve coordinates the visitor supplied.
curl -b goodtime.cookies -H 'Content-Type: application/json' \
  -d '{"lat":16.573,"lng":80.3575,"tz":"Asia/Kolkata"}' "$API/location/resolve"

curl -b goodtime.cookies \
  "$API/panchang/nakshatra-windows?dob=2000-06-15&lat=16.5730&lng=80.3575&tz=Asia%2FKolkata"

curl -b goodtime.cookies -H 'Content-Type: application/json' \
  -d '{"profileName":"My profile","languageCode":"en","birthNakshatra":"ANURADHA","location":{"lat":16.573,"lng":80.3575,"tz":"Asia/Kolkata","tradition":"TELUGU"}}' \
  "$API/profiles"

curl -b goodtime.cookies "$API/muhurat/now"
curl -b goodtime.cookies "$API/muhurat/timeline?startDate=2026-12-06&days=3&page=1"
curl -b goodtime.cookies -H 'Content-Type: application/json' \
  -d '{"startDate":"2026-12-06","days":1,"rules":{"rahu":"NOT_USED","yama":"OKAY"}}' \
  "$API/muhurat/timeline/preview"

curl -b goodtime.cookies "$API/calendar/2026/11?lang=hi"
curl "$API/meta/languages"
curl "$API/meta/nakshatras?lang=te"

curl -b goodtime.cookies -H 'Content-Type: application/json' \
  -d '{"email":"review@example.com","message":"Feedback for the Goodtime team."}' "$API/contact"
```

The cookie file contains an active session and can be deleted after trying the examples.

| Resource | Endpoints |
| --- | --- |
| Profiles | `GET /profiles`, `POST /profiles`, `PUT /profiles/{id}`, `POST /profiles/{id}/activate`, `DELETE /profiles/{id}` |
| Panchang and location | `GET /panchang/nakshatra-windows`, `POST /location/resolve`, `GET /location/search?q=Rajahmundry` |
| Muhurat | `GET /muhurat/now`, `GET /muhurat/timeline`, `POST /muhurat/timeline/preview` |
| Calendar | `GET /calendar/{year}/{month}` |
| Reference data | `GET /meta/languages`, `GET /meta/nakshatras`, `GET /meta/traditions`, `GET /meta/color-guide` |
| Feedback | `POST /contact` |

All paths in the table are relative to `/api/v1`. Timing calls require a saved profile or coordinates and a time zone. The timeline page size is 1–31 days. `startDate` anchors page 1. The response includes the returned page’s start date and its next date when that date is in range. `/muhurat/now` returns the current Tithi, Nakshatra, slot, next change, and fractional minutes remaining. Preview overrides apply to the request only. Profile deletion selects the oldest remaining profile if the deleted profile was active.

## Calculation conventions

- The engine supports civil dates from 1900 through 2100. Results use UTC instants with the selected IANA time zone provided separately. Slots cover the selected civil day in half-open intervals, including daylight-saving changes. At high latitudes, missing sunrise or sunset leaves dependent intervals unavailable and adds a warning.
- The engine uses NOAA/Meeus solar equations, the standard 0.833° apparent sunrise threshold, Meeus lunar longitude terms, and a J2000-based approximation to the Lahiri ayanamsha. The lunar coordinates are geocentric, so birth coordinates resolve the time zone and the local civil date. Rashi splits can occur inside the same Nakshatra. Calendar metadata follows an amanta lunar month and is anchored at sunrise when available. [NOAA solar equations](https://www.gml.noaa.gov/grad/solcalc/solareqns.PDF) · [Meeus lunar coefficients reference](https://github.com/architest/pymeeus/blob/master/pymeeus/Moon.py) · [Rashtriya Panchang](https://packolkata.imd.gov.in/panchang/en/preface)
- Durmuhurtham and Varjyam take precedence. Enabled adverse profile rules and adverse regional slots come next. A profile rule set to Okay limits the overlapping time to Okay. Amrutha, favorable Choghadiya or Gowri, and favorable slot-level Tarabala can elevate the remaining time. The rules can differ from an individual almanac. [Choghadiya reference](https://ssdspurohitmandal.org.za/wp-content/uploads/2025/07/PanchangChogadia2026Final.pdf) · [Gowri table](https://galaxyoftools.com/gowri-panchangam/) · [Lunar timing and Tarabala tables](https://udaya.app/method/)
- The JSONB cache stores shared astronomical and base Panchang results per civil date, two-decimal coordinate grid, time zone, and tradition. It contains no birth details or profile-specific decisions. Clear or version the stored rows through a migration when changing the calculation model.
- Location resolution requires coordinates and an IANA time zone. A visitor who denies browser location can explicitly choose the labeled Amaravati fallback, which is flagged on the saved profile. The calendar provides curated major observances for 2025–2027, including selected regional observances. Other years still show calculated daily data. Localized festival names fall back to English when a translation is missing. Nakshatra names are available in Hindi, Telugu, Tamil, and English. The color guide labels cover all 12 supported languages, with descriptions in English. [IMD festival reference](https://packolkata.imd.gov.in/panchang/en/festivals) · [2025 observances](https://www.drikpanchang.com/calendars/hindu/hinducalendar.html?year=2025) · [2027 observances](https://www.drikpanchang.com/calendars/hindu/hinducalendar.html?year=2027)

## Location data

Goodtime labels coordinates in India using the nearest listed town within 20 km in the detected state. Where no town is listed nearby, it displays the state. City search includes aliases such as Rajahmundry and matches the same catalog. The catalog is an India subset of GeoNames `cities500` combined with the GeoNames `admin1CodesASCII` catalog. It retains names and aliases, state, coordinates, and population under Creative Commons Attribution 4.0. PostgreSQL caches reverse results by a 0.001° coordinate grid and caches matching search queries. Coordinates stay on the Goodtime backend during location resolution. [GeoNames data and license](https://download.geonames.org/export/dump/readme.txt)

The bundled polygons are adapted from geoBoundaries India ADM1, originally from the DataMeet India community. The app retains state names and polygons and rounds boundary vertices to five decimal places. The dataset is licensed under Creative Commons Attribution 2.5 India. [DataMeet India state boundaries and license](https://projects.datameet.org/maps/states/) · [geoBoundaries source snapshot](https://www.geoboundaries.org/data/snapshots/1c423398df24ddf6e730b116567d2181c9782778d0459c3f3b76ca2f9f12b6bc/gbOpen/IND/ADM1/geoBoundaries-IND-ADM1_simplified.geojson)

Andhra Pradesh and Telangana default to Telugu Panchang. Profiles can choose another tradition or select **Automatic (based on location)** to restore the regional default.

## Tests

```sh
mvn test
```

Integration tests use a PostgreSQL 16 Testcontainer when Docker is available. Without Docker they run the Flyway migrations against the test-scoped H2 database in PostgreSQL mode. To run them against an isolated PostgreSQL database you manage, set `GOODTIME_TEST_DB_URL`, `GOODTIME_TEST_DB_USER`, and `GOODTIME_TEST_DB_PASSWORD`. Use a dedicated test database because the suite creates schema and records. Unit tests cover solar events, weekday timing windows, lunar boundaries, daylight-saving days, and rule precedence.
