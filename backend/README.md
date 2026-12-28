# Smart Locker – PostgreSQL, Spring Data JPA and PC/SC

Cấu trúc source/build cập nhật 24/12/2026: [kiến trúc](../docs/ARCHITECTURE.md). Build toàn bộ bằng `./scripts/verify.ps1 -Database -Android -Package -CardKit C:/JavaCardKit` tại root; applet là module Maven riêng, web được đóng gói từ `frontend/dist`.

Current card protocol: [applet v5, KIOSK IDs, initial PIN change, recovery and migration](../docs/APPLET_V5.md). V11/V12 preserve legacy IDs while enabling new 20-byte card identifiers and reporting unusable cards.

SePay Sandbox uses Merchant ID, Secret Key and public URL from local configuration. See [setup](../docs/SEPAY_SANDBOX.md). Confirmed payments await a PIN-authorized PC/SC credit to the original card; return URLs never confirm payment.

The applet remains authoritative for card ID, PIN, profile, photo and balance. PostgreSQL stores the latest card snapshot, append-only snapshots when archived values change, card-operation records for reconciliation, locker configuration and the complete rental history. PIN values are never stored. A card mutation is journaled before its APDU is sent; its applet revision counter lets the backend resolve an interrupted operation after reconnecting.

## Database setup

Install and start PostgreSQL, then configure the local datasource URL, username and password. Dev/sandbox automatically creates a missing target database before Flyway runs; the configured PostgreSQL role needs CREATEDB. Existing databases are connected without requiring CREATEDB and are never reset. Prod defaults to auto-create off. To manage database creation yourself, set `locker.database.auto-create=false` (or `DB_AUTO_CREATE=false`) and create it manually, for example:

```sql
CREATE DATABASE smart_locker;
```

Configure the connection and admin password in `backend\application-local.properties`. The file is local-only and ignored by Git; do not commit or share it. A template is provided as `backend\application-local.properties.example`. Set a non-empty admin password before exposing the service.

Copy the example to `application-local.properties` if needed and replace the sample password values. The bootstrap creates the configured database on first dev/sandbox startup if needed; it does not install PostgreSQL or create/guess server credentials. When the frontend changes, build and sync it once:

```powershell
cd frontend
npm run build:backend
cd ..
```

Maven packages `frontend/dist` directly as Spring Boot static resources; the web build stays outside backend source. After that, start only the backend whenever needed:

```powershell
# Run from the repository root (smart-locker-pcsc).
mvn package
java -jar backend/target/smart-locker-pcsc-1.0.jar
```

If working inside `backend`, install the applet module once first. It supplies the real applet classes used by backend integration tests and is not published on Maven Central. Repeat this install after changing applet source:

```powershell
# Run from backend/.
mvn -f ../jcide-applet/pom.xml install
mvn package
java -jar target/smart-locker-pcsc-1.0.jar
# Or run from source instead of the JAR:
# mvn spring-boot:run
```

Stop the running backend before repackaging its JAR. For a fresh clone, building from the repository root resolves both modules together without a separate local install. `-U` alone cannot supply the unpublished applet module.

The browser app is served at `http://localhost:7816` and the admin page at `/admin`; no Vite server or frontend rebuild is needed until the frontend changes. Spring Boot automatically loads the local properties file from the project root (or from `backend\` when launched there). Flyway applies `src/main/resources/db/migration`; Hibernate validates the resulting schema. The migration creates the 12 default lockers and their initial rates. Do not edit an applied migration; add a new versioned migration for future schema changes.

To create a standalone backend JAR containing the latest API and web app, first run `npm run build:backend` from `frontend\` if the frontend has changed, then build the backend:

```powershell
# Run from the repository root.
mvn package
java -jar backend\target\smart-locker-pcsc-1.0.jar
```

The JAR only needs Java 17+ and the configured PostgreSQL database at runtime. During frontend development, `npm run dev` serves port 5173 and proxies `/api` to port 7816.

## Importing existing JSON kiosk state

On first startup, the backend looks for `backend\data\kiosk.json` and then `data\kiosk.json` relative to the process working directory. Set `LOCKER_LEGACY_JSON_PATH` to an explicit file path if needed. Import runs once, guarded by a database import marker; it copies locker settings, the clock offset, active rentals and completed rental history. Old JSON files did not contain card PINs, card profiles or balances, so those cannot be imported. The importer refuses to run if PostgreSQL already contains rental or card data. Keep a backup of the JSON file and database before the first startup.

## Admin and user accounts

See [USER_CARD_FLOW.md](USER_CARD_FLOW.md) for the profile-first workflow, account login, real applet provisioning, activation, PIN validation and authenticated APIs for future Android clients.

Open `/admin` using the configured admin password. Create a user profile to automatically generate an account and a one-time temporary password, hand the credentials to the owner, then issue a blank applet from **Cấp phát thẻ**. New users must change the temporary password at first login in Android or the web account panel; business APIs remain blocked until the change succeeds. Existing accounts retain their current passwords. Users sign in under **Tài khoản của tôi** to view only their own cards and synchronized balances/operations. PINs, live balances and money mutations remain controlled by the applet. Database-only legacy cards cannot authorize scanning.

New usernames come from the profile's full name: lowercase, without accents, spaces or punctuation (`Nguyễn Văn An` → `nguyenvanan`). Duplicate names receive a numeric suffix (`nguyenvanan2`, `nguyenvanan3`), within the 64-character limit. Names without Latin letters or digits use `user` with the same collision handling. This also applies when generating an account for an existing profile without one; existing usernames stay unchanged.

If the initial credentials were not handed over or the user forgot the password, an administrator can choose **Cấp lại mật khẩu** on the profile row. `POST /api/admin/profiles/{code}/reset-password` accepts an empty body and requires an admin session plus CSRF token. It generates a fresh temporary password, preserves the username, clears temporary login lockout, revokes all existing tokens and requires a password change at the next login. The temporary password is returned only in this response with `Cache-Control: no-store`; read APIs do not expose it. Missing/deleted profiles return 404, while profiles without accounts or with disabled accounts return 409. Resetting an account password does not change its cards, PINs or balances.

Profile management supports creating, listing/searching, viewing details, editing and deleting through `/api/admin/profiles` and `/api/admin/profiles/{code}` (`GET`, `PUT`, `DELETE` on an individual profile). Mutations require an admin session and CSRF token. Editing validates the same fields as creation and preserves the username, password and issued card snapshot; it does not rewrite the chip. All linked cards must be `REVOKED` before deleting a profile; otherwise the API returns HTTP 409, including when an unrevoked card is archived. Deletion hides the profile, disables its account and revokes every access token in one transaction. Issued identities, payment orders and other history stay intact. Deleted profiles cannot be read, edited, issued new cards or have their cards restored; missing/deleted profiles return HTTP 404.

The kiosk uses `GET /api/card/details` after PIN verification to read basic profile fields and balance without reading photo chunks. `GET /api/profile` keeps the full profile/photo response. Card API traces include per-command `durationMs` and request `timing` totals; see [host read optimizations](../docs/APPLET_V5.md#tối-ưu-đường-đọc-tại-trạm) for measurement scope and manual checks.

Admin configuration uses `locker.admin.password-hash` (or `LOCKER_ADMIN_PASSWORD_HASH`), a salted PBKDF2-HMAC-SHA256 hash. From the repository root, run `./scripts/set-admin-password.ps1` to set a password without putting it in command-line arguments, then restart the backend. Plaintext `locker.admin.password` and the former `locker.admin.password-file` alias are no longer accepted for login. Keep the existing local hash when moving the application to another machine if the password should remain unchanged.

Five failed logins lock the single admin login for five minutes. During that period the backend returns HTTP 429 with `Retry-After` and the web shows a countdown. A successful login clears previous failures. The counter is synchronized and shared across browsers within one backend process; it is in memory and resets on backend restart. Existing session rotation, CSRF and logout are retained.

The interface supports locker configuration, paginated rentals and card archives, profile/account creation and card issuance. Admin requests use an HTTP-only session and CSRF token. User clients use expiring, revocable bearer tokens. Loading, empty, error and unsaved-change states are handled separately.

## JCIDE / PC/SC setup

1. Run `./jcide-applet/prepare-jcide.ps1` after cloning or moving the repository, then open `jcide-applet/jcide-applet.jcproj` in JCIDE. Build with F7 and Run with Ctrl+F8. Package AID: `11223344556677`; applet AID: `1122334455667788`. All seven classes use the canonical source under `src/main/java/locker` through a junction. See `jcide-applet/README.md`; edited source is not automatically loaded into an already running JCVM.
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

The kiosk prompts for PIN on connection, payment, top-up and every locker retrieval. A default PIN must be changed before any card function is unlocked. Profile/photo reads and writes, balance reads and pending-payment lists reuse the verified card session. Successful transactions keep that session; each later financial request still supplies its own PIN. Locker retrieval requires a fresh PIN even when the additional fee is zero. See [session API payloads](USER_CARD_FLOW.md#hợp-đồng-api-cho-phiên-pin-tại-trạm); nonfinancial requests no longer carry a `pin` field. This host/UI change requires no new applet CAP.

Card PIN sessions expire after 120 seconds without activity (`LOCKER_PIN_IDLE_TIMEOUT_SECONDS`, or `locker.pcsc.pin-idle-timeout-seconds`, range 1–3600). The host checks the deadline before APDUs and logs out the chip through a one-second scheduled check. Status/reader/locker polling never extends the deadline. UI activity updates are bound to the current card/session ID; expired IDs cannot renew a session. The UI clears card data and pending dialogs on expiry. Running operations finish once and are never retried by the idle timer. Account and admin login sessions are separate.
