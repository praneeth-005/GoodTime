# Goodtime.today

## Install on a phone

Open [Goodtime](https://goodtime-seven.vercel.app/) on your phone. On Android, tap **Install Goodtime** or use the browser’s **Install app** menu. On iPhone, open the site in Safari and choose **Share**, then **Add to Home Screen**. Enable **Open as Web App** if Safari offers it.

The home-screen app uses the same account and API as the website. Live Panchang data and profiles require a connection. An offline screen gives the user a way to retry after reconnecting.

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

Guests send the token returned in `X-Visitor-Id`. The browser keeps that token in the current tab’s session storage. Refreshing keeps the same guest session, and a fresh tab starts a new one. Guest profiles are held in API memory and expire after 24 hours of inactivity or when the API process restarts. Google sign-in moves profiles to PostgreSQL and uses the `gt_visitor_id` cookie. Keep any visitor token private. The first created profile becomes active, and a timeline request without `profileId` uses the active profile when present.

These examples use POSIX shell syntax. On Windows, use `curl.exe` and adapt the variable syntax or use Swagger UI.

```sh
API=http://localhost:8080/api/v1

# Initialize a temporary guest session. Copy the X-Visitor-Id response header.
curl -i "$API/auth/session"
VISITOR_TOKEN='<X-Visitor-Id value>'

# Resolve coordinates the visitor supplied.
curl -H "X-Visitor-Id: $VISITOR_TOKEN" -H 'Content-Type: application/json' \
  -d '{"lat":16.573,"lng":80.3575,"tz":"Asia/Kolkata"}' "$API/location/resolve"

curl -H "X-Visitor-Id: $VISITOR_TOKEN" \
  "$API/panchang/nakshatra-windows?dob=2000-06-15&lat=16.5730&lng=80.3575&tz=Asia%2FKolkata"

curl -H "X-Visitor-Id: $VISITOR_TOKEN" -H 'Content-Type: application/json' \
  -d '{"profileName":"My profile","languageCode":"en","birthNakshatra":"ANURADHA","location":{"lat":16.573,"lng":80.3575,"tz":"Asia/Kolkata","tradition":"TELUGU"}}' \
  "$API/profiles"

curl -H "X-Visitor-Id: $VISITOR_TOKEN" "$API/muhurat/now"
curl -H "X-Visitor-Id: $VISITOR_TOKEN" "$API/muhurat/timeline?startDate=2026-12-06&days=3&page=1"
curl -H "X-Visitor-Id: $VISITOR_TOKEN" "$API/muhurat/finder?activity=TRAVEL&days=14"
curl -H "X-Visitor-Id: $VISITOR_TOKEN" -H 'Content-Type: application/json' \
  -d '{"startDate":"2026-12-06","days":1,"rules":{"rahu":"NOT_USED","yama":"OKAY"}}' \
  "$API/muhurat/timeline/preview"

curl -H "X-Visitor-Id: $VISITOR_TOKEN" "$API/calendar/2026/11?lang=hi"
curl "$API/meta/languages"
curl "$API/meta/nakshatras?lang=te"

curl -H "X-Visitor-Id: $VISITOR_TOKEN" -H 'Content-Type: application/json' \
  -d '{"email":"review@example.com","message":"Feedback for the Goodtime team."}' "$API/contact"
```

| Resource | Endpoints |
| --- | --- |
| Profiles | `GET /profiles`, `POST /profiles`, `PUT /profiles/{id}`, `POST /profiles/{id}/activate`, `DELETE /profiles/{id}` |
| Panchang and location | `GET /panchang/nakshatra-windows`, `POST /location/resolve`, `GET /location/search?q=Rajahmundry` |
| Muhurat | `GET /muhurat/now`, `GET /muhurat/timeline`, `POST /muhurat/timeline/preview`, `GET /muhurat/finder` |
| Calendar | `GET /calendar/{year}/{month}` |
| Reference data | `GET /meta/languages`, `GET /meta/nakshatras`, `GET /meta/traditions`, `GET /meta/color-guide` |
| Feedback | `POST /contact` |

All paths in the table are relative to `/api/v1`. Timing calls require a saved profile or coordinates and a time zone. The timeline page size is 1–31 days. `startDate` anchors page 1. The response includes the returned page’s start date and its next date when that date is in range. `/muhurat/now` returns the current Tithi, Nakshatra, slot, next change, and fractional minutes remaining. Preview overrides apply to the request only. Profile deletion selects the oldest remaining profile if the deleted profile was active.

## Calculation conventions

- The engine supports civil dates from 1900 through 2100. Results use UTC instants with the selected IANA time zone provided separately. Slots cover the selected civil day in half-open intervals, including daylight-saving changes. At high latitudes, missing sunrise or sunset leaves dependent intervals unavailable and adds a warning.
- The engine uses NOAA/Meeus solar equations, the standard 0.833° apparent sunrise threshold, Meeus lunar longitude terms, and a J2000-based approximation to the Lahiri ayanamsha. The lunar coordinates are geocentric, so birth coordinates resolve the time zone and the local civil date. Rashi splits can occur inside the same Nakshatra. Calendar metadata follows an amanta lunar month and is anchored at sunrise when available. [NOAA solar equations](https://www.gml.noaa.gov/grad/solcalc/solareqns.PDF) · [Meeus lunar coefficients reference](https://github.com/architest/pymeeus/blob/master/pymeeus/Moon.py) · [Rashtriya Panchang](https://packolkata.imd.gov.in/panchang/en/preface)
- Durmuhurtham and Varjyam take precedence. Enabled adverse profile rules and adverse regional slots come next. A profile rule set to Okay limits the overlapping time to Okay. Amrutha, favorable Choghadiya or Gowri, and favorable slot-level Tarabala can elevate the remaining time. The rules can differ from an individual almanac. [Choghadiya reference](https://ssdspurohitmandal.org.za/wp-content/uploads/2025/07/PanchangChogadia2026Final.pdf) · [Gowri table](https://galaxyoftools.com/gowri-panchangam/) · [Lunar timing and Tarabala tables](https://udaya.app/method/)
- The JSONB cache stores shared astronomical and base Panchang results per civil date, two-decimal coordinate grid, time zone, and tradition. It contains no birth details or profile-specific decisions. Clear or version the stored rows through a migration when changing the calculation model.
- Festival calculations cover 1900–2100 and use local tithi transitions, sunrise, evening, or approximate moonrise depending on the observance. Regional calendars can use additional rules. The 2025–2027 curated dates take precedence when a calculated occurrence matches the same observance within two days. [IMD festival reference](https://packolkata.imd.gov.in/panchang/en/festivals) · [2028 Delhi Diwali reference](https://www.drikpanchang.com/festivals/lakshmipuja/festivals-lakshmipuja-timings.html?geoname-id=1261481&year=2028)
- The finder uses the active profile’s Good intervals, splits them at Tithi and Nakshatra transitions, and ranks them by activity preferences, Amrutha Gadiyalu, and duration. The activity choices are `PURCHASE`, `JOB`, `TRAVEL`, `BUSINESS`, `MARRIAGE`, and `HOUSEWARMING`. The results are a planning shortlist. Wedding and housewarming traditions can require additional chart or ceremony rules.

## Location data

Goodtime labels coordinates in India using the nearest listed town within 20 km in the detected state, or displays the state. Elsewhere it uses the nearest listed place within 35 km. Remote locations can display coordinates and need an explicit IANA time zone if there is no match. Browser location always supplies the browser’s IANA zone. A visitor can explicitly select Amaravati when declining location permission.

The search catalog combines GeoNames `cities500` and `admin1CodesASCII`. It includes Indian aliases and worldwide place names and their ASCII spellings, administrative regions, country codes, coordinates, population, and time zones. The world subset retains places with at least 1,500 residents plus administrative centers and capitals. The dataset is distributed under Creative Commons Attribution 4.0. PostgreSQL caches reverse results by a 0.001° grid and caches successful search queries. Coordinates stay on the Goodtime backend during resolution. [GeoNames data and license](https://download.geonames.org/export/dump/readme.txt)

The bundled polygons are adapted from geoBoundaries India ADM1, originally from the DataMeet India community. The app retains state names and polygons and rounds boundary vertices to five decimal places. The dataset is licensed under Creative Commons Attribution 2.5 India. [DataMeet India state boundaries and license](https://projects.datameet.org/maps/states/) · [geoBoundaries source snapshot](https://www.geoboundaries.org/data/snapshots/1c423398df24ddf6e730b116567d2181c9782778d0459c3f3b76ca2f9f12b6bc/gbOpen/IND/ADM1/geoBoundaries-IND-ADM1_simplified.geojson)

Andhra Pradesh and Telangana default to Telugu Panchang. Profiles can choose another tradition or select **Automatic (based on location)** to restore the regional default.

## Planning and feedback

Use **Muhurat Finder** to rank the next 7–30 days for an activity. Good slots and festivals have calendar export actions. Good slots use UTC start and end times, and festivals use all-day dates. **Share daily summary** generates a PNG or copyable summary with the event location’s time and a recipient time zone. **Browser reminders** schedule the remaining Rahu Kalam and Varjyam periods for today and tomorrow. Allow notifications and keep that tab open.

The footer includes **Contact**, **About**, **FAQ**, **Privacy**, and the interface language selector. The 12 language catalogs are bundled with the app. Place names follow the location directory, and profile names are user-entered. Google sign-in moves guest profiles into the signed-in account and preserves that account’s active profile when it already has one.

## Production operations

- `GET /api/ready` checks database readiness. Configure a high-entropy `GOODTIME_ADMIN_STATS_TOKEN` as a server secret to enable `GET /api/admin/stats`. Send the token in the `Authorization: Bearer <token>` header. The endpoint returns aggregate visitor and Google account counts and Panchang cache size, hits, misses, and hit rate. The hit counters reset when the API process restarts.
- Each API instance enforces per-minute IP and visitor limits for contact, place search, Google sign-in, and the finder. Clients get HTTP 429 with `Retry-After` when either quota is exhausted. The IP limit uses the address resolved by the server’s trusted proxy configuration. Verify proxy forwarding before scaling or changing the ingress.
- `fly.toml` disables Fly Proxy autostop for `goodtime-api`. Always-on service still depends on the Fly organization’s billing and resource limits. A Fly organization admin can manage payment methods in its billing dashboard. [Fly autostop settings](https://fly.io/docs/launch/autostop-autostart/) · [Fly billing dashboard](https://fly.io/dashboard/personal/billing)

## Tests

```sh
mvn test
npm test
npx playwright install chromium
npm run test:e2e
```

Integration tests use a PostgreSQL 16 Testcontainer when Docker is available. Without Docker they run the Flyway migrations against the test-scoped H2 database in PostgreSQL mode. To run them against an isolated PostgreSQL database you manage, set `GOODTIME_TEST_DB_URL`, `GOODTIME_TEST_DB_USER`, and `GOODTIME_TEST_DB_PASSWORD`. Use a dedicated test database because the suite creates schema and records. Unit tests cover solar events, weekday timing windows, lunar boundaries, daylight-saving days, and rule precedence.

Vitest covers civil dates, geolocation, and API requests. Playwright runs against the local app via `npm run dev` and exercises the SPA in Chromium. Set `PLAYWRIGHT_BASE_URL` to use another running development instance.
