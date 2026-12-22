# Smart Locker – PostgreSQL, Spring Data JPA and PC/SC

ZaloPay top-up integration: see [setup, API, reconciliation and test report](../docs/ZALOPAY_REPORT.md). V10 adds payment orders; confirmed payments await a PIN-authorized PC/SC credit to the original card.

The applet remains authoritative for card ID, PIN, profile, photo and balance. PostgreSQL stores the latest card snapshot, append-only snapshots when archived values change, card-operation records for reconciliation, locker configuration and the complete rental history. PIN values are never stored. A card mutation is journaled before its APDU is sent; its applet revision counter lets the backend resolve an interrupted operation after reconnecting.

## Database setup

Install PostgreSQL and create the application database, for example:

```sql
CREATE DATABASE smart_locker;
```

Configure the connection and admin password in `backend\application-local.properties`. The file is local-only and ignored by Git; do not commit or share it. A template is provided as `backend\application-local.properties.example`. Set a non-empty admin password before exposing the service.

Create the `smart_locker` database in PostgreSQL, copy the example to `application-local.properties` if needed, and replace the sample password values. When the frontend changes, build and sync it once:

```powershell
cd frontend
npm run build:backend
cd ..
```

The build copies the web app into Spring Boot's static resources. After that, start only the backend whenever needed:

```powershell
mvn -f backend\pom.xml spring-boot:run
```

The browser app is served at `http://localhost:7816` and the admin page at `/admin`; no Vite server or frontend rebuild is needed until the frontend changes. Spring Boot automatically loads the local properties file from the project root (or from `backend\` when launched there). Flyway applies `src/main/resources/db/migration`; Hibernate validates the resulting schema. The migration creates the 12 default lockers and their initial rates. Do not edit an applied migration; add a new versioned migration for future schema changes.

To create a standalone backend JAR containing the latest API and web app, first run `npm run build:backend` from `frontend\` if the frontend has changed, then build the backend:

```powershell
mvn -f backend\pom.xml package
java -jar backend\target\smart-locker-pcsc-1.0.jar
```

The JAR only needs Java 17+ and the configured PostgreSQL database at runtime. During frontend development, `npm run dev` serves port 5173 and proxies `/api` to port 7816.

## Importing existing JSON kiosk state

On first startup, the backend looks for `backend\data\kiosk.json` and then `data\kiosk.json` relative to the process working directory. Set `LOCKER_LEGACY_JSON_PATH` to an explicit file path if needed. Import runs once, guarded by a database import marker; it copies locker settings, the clock offset, active rentals and completed rental history. Old JSON files did not contain card PINs, card profiles or balances, so those cannot be imported. The importer refuses to run if PostgreSQL already contains rental or card data. Keep a backup of the JSON file and database before the first startup.

## Admin and user accounts

See [USER_CARD_FLOW.md](USER_CARD_FLOW.md) for the profile-first workflow, account login, real applet provisioning, activation, PIN validation and authenticated APIs for future Android clients.

Open `/admin` using the configured admin password. Create a user profile, create an account for that profile, then issue a blank applet from **Cấp phát thẻ**. Users sign in under **Tài khoản của tôi** to view only their own cards and synchronized balances/operations. PINs, live balances and money mutations remain controlled by the applet. Database-only legacy cards cannot authorize scanning.

The interface supports locker configuration, paginated rentals and card archives, profile/account creation and card issuance. Admin requests use an HTTP-only session and CSRF token. User clients use expiring, revocable bearer tokens. Loading, empty, error and unsaved-change states are handled separately.

## JCIDE / PC/SC setup

1. In JCIDE, build and run `jcide-applet\LockerCardApplet.java` with package AID `F0010203040506` and applet AID `F001020304050600`. Use the latest source and CAP from `jcide-applet`; edited source is not automatically loaded into an already running JCVM. See USER_CARD_FLOW.md before reinstalling an existing applet.
2. Enable **PCSC Interface** in JCIDE and start its JCVM.
3. Start Spring Boot with the database environment configured, then use the kiosk's **Đầu đọc** tab to connect the virtual reader.
4. For a physical card reader, install the applet on each card. Each card has its own persistent ID and state; the current backend connects to one card at a time.

Configure reader behavior with `locker.pcsc.aid`, `locker.pcsc.cla`, `locker.pcsc.protocol`, `locker.pcsc.reader-name` and `locker.pcsc.library` in `application.properties`. Use `locker.pcsc.protocol=*` to let PC/SC choose the protocol when required.

## Limitations

- The PC/SC connection is one active card at a time per backend process; this is separate from how many cards can be archived in PostgreSQL.
- A card can have up to two open locker rentals at once. This limit is enforced by the backend; the applet does not need to change.
- Card fields and balance remain controlled by the applet. PostgreSQL is an archive and operational ledger, not the source of truth for card funds.
- See USER_CARD_FLOW.md and the applet source for the current card protocol; older protocol descriptions in historical audit sections may no longer match the current applet.

## API coverage audit

See [API_AUDIT.md](API_AUDIT.md) for the original/current endpoint comparison, feature matrix, permissions, intentional behavior changes and verification scope.
