<img src="frontend/public/logo.svg" width="64" alt="EasyTicket">

# EasyTicket — Smart Online Ticket Booking & Reservation System

**Your tickets, made simple.**

**[Open the live EasyTicket demo](https://easyticket-anusha.onrender.com/)**

The free service may take a few minutes to wake up. Choose Bengaluru, open **Neon Horizon**, and create a customer account with fictional details and a unique test password. Select a seat and use the simulated checkout to download a QR ticket. No money changes hands.

This demo starts with fresh sample events. Accounts and bookings reset when the service sleeps, restarts or redeploys. The development accounts below are for local use only.

A portfolio application for discovering events, holding numbered seats, paying in a simulator and validating QR tickets. Organizers publish performances, an administrator reviews them and customers can manage their reservations. [Browse six real films](https://easyticket-anusha.onrender.com/explore?category=Movies) with original illustrations and fictional screenings. See the [film catalog and references](docs/films.md).

[Architecture](docs/architecture.md) · [ER diagram](docs/er-diagram.md) · [API examples](docs/api-documentation.md) · [Progress and limitations](docs/progress.md) · [Interview notes](docs/interview.md) · [Résumé](docs/resume.md)

![Discovery page](screenshots/home.png)

## The booking problem

Two customers can see the same available seat. A browser refresh alone cannot decide which customer wins. EasyTicket uses one durable inventory row per show and physical seat. The goal is all-or-nothing reservation with enough time to check out and no database lock held during payment.

1. The browser sends show and inventory IDs. Spring Security derives the buyer from the signed bearer token.
2. A transactional service acquires a JPA pessimistic write lock on the show. It validates availability and the booking window against MySQL, cleans up elapsed holds, and claims seats in stable order with conditional updates. A zero-row update triggers HTTP 409 and rolls back the entire selection.
3. MySQL sets expiry to the earlier of five minutes and the booking cutoff. A scheduler sweeps expired reservations every 15 seconds. Polling updates the seat map. The browser timer is advisory.
4. A coupon locks its quota row. The server computes prices and fees using BigDecimal. A unique payment per booking makes retries idempotent. A failed attempt ends the hold. A late simulated capture is refunded without reclaiming seats.
5. Confirmation issues one opaque QR ticket per seat. The door operator previews a ticket and commits entry through a conditional status update. Eligible cancellations restore seats, invalidate tickets, and enqueue a full simulated refund.

The show lock favors correctness over parallelism within one performance. Separate shows can proceed independently. The application uses READ COMMITTED isolation, database foreign keys and unique keys on inventory, payment, ticket, refund, review and wishlist records.

## Stack and project map

| Folder | Responsibilities |
|---|---|
| backend/ | Java 21, Spring Boot 3.5.7, MVC, Security, JWT, BCrypt, Lombok, validation, Spring Data JPA/Hibernate, Spring JDBC, Scheduler, ZXing, PDFBox, springdoc, JUnit and Mockito |
| frontend/ | React 18, JavaScript, Vite, React Router, Fetch, plain CSS, Lucide, Playwright |
| database/ | MySQL 8 InnoDB schema and setup scripts. Fixtures.java generates date-relative demo data |
| docs/ | Architecture, Mermaid ER diagram, API export, checklists and interview preparation |
| postman/ | Importable collection generated from Spring OpenAPI |
| screenshots/ | Local Edge captures from the running application |

Customer tools include search, city, filters, sorting, recommendations, recently viewed listings, wishlists, reviews, waiting lists, notifications, checkout, cancellation, print and PDF download. Staff have venue and show tools, event moderation, check-in, scoped analytics, administration, coupon controls, audit logs and payment and refund reports.

## Windows setup

Install a JDK 21 distribution with its compiler, Apache Maven 3.9, MySQL Server 8 with Workbench, Git, Node.js 22 or 24 with npm, and PowerShell 7. Set JAVA_HOME to the JDK directory, put its bin directory and Maven's bin directory on PATH and open a new terminal. Node runs the frontend tools only. Check versions with the following commands.

```powershell
java -version
javac -version
mvn -v
node -v
npm.cmd -v
```

In Workbench connect as your local database administrator and run [database/create.sql](database/create.sql). Create a local development user named easyticket with a private password under Users and Privileges. Grant schema privileges on easyticket_db and easyticket_test only, including CREATE, REFERENCES, INDEX, SELECT, INSERT, UPDATE and DELETE. Use empty schemas for the first run. The application loads database/schema.sql at startup. Do not import sample-data.sql before the first startup.

### Quick launch

Run from the repository root in PowerShell 7. The launcher asks for the MySQL password and a demo password. The demo password needs letters and digits and at least eight characters. Use the same value again when restarting. The launcher builds the server, installs missing frontend dependencies and runs Vite until Ctrl+C.

```powershell
./Start-Demo.ps1
# If the normal ports are busy
./Start-Demo.ps1 -ApiPort 18080 -WebPort 15173
```

### Manual launch

Import backend/pom.xml as an existing Maven project in Eclipse or IntelliJ. Set the project SDK to 21 and enable annotation processing. The main class is com.easyticket.booking.EasyTicket. Configure the environment in the run configuration or launch in a PowerShell terminal as follows.

```powershell
$env:DB_USER='easyticket'
$env:DB_PASSWORD=Read-Host 'MySQL password' -MaskInput
$env:JWT_SECRET=[guid]::NewGuid().ToString('N')+[guid]::NewGuid().ToString('N')
$env:SPRING_PROFILES_ACTIVE='dev'
$env:DEMO_PASSWORD=Read-Host 'Demo password' -MaskInput
Set-Location backend
mvn spring-boot:run
```

In another terminal open frontend/ in VS Code. From that directory run the following commands. Use npm.cmd on systems where PowerShell blocks npm.ps1.

```powershell
npm install
npm run dev
```

Open [the app](http://localhost:5173), [Swagger UI](http://localhost:8080/swagger-ui/index.html) and [OpenAPI JSON](http://localhost:8080/v3/api-docs). Vite proxies /api to port 8080. For custom ports set SERVER_PORT and FRONTEND_URL on the backend and API_TARGET in the Vite process. Use the exact browser origin including the scheme and port. localhost and 127.0.0.1 are different origins.

See [.env.example](.env.example) for the variable list. It is a reference, not an automatically loaded file. DB_PORT defaults to 3306. MAX_TICKETS defaults to 8. CANCEL_HOURS defaults to 2. SMTP_HOST, SMTP_PORT, SMTP_USER and SMTP_PASSWORD enable mail-based password recovery. Use a STARTTLS-enabled account. Without SMTP the endpoint reports that delivery is unavailable. The payment processor is simulated. No payment credentials are used.

### Development accounts

Only a fresh database using the dev profile receives demo accounts. All five use the DEMO_PASSWORD supplied at first launch. Passwords are BCrypt hashes. Changing the variable does not reset existing accounts. No shared default password is shipped.

| Account | Role and suggested task |
|---|---|
| guest@example.test | Customer · search Neon Horizon and book an available seat |
| fan@example.test | Customer · inspect previous visits, tickets and reviews |
| host@example.test | Organizer · create a venue, draft an event, add a show and submit |
| stage@example.test | Second organizer · inspect owner isolation |
| admin@example.test | Admin · approve a submission, moderate users and inspect reports |

The seed creates 10 categories, 7 cities, 13 venues, 78 event listings and 156 show records including historical performances, three seating tiers, paid examples and reviews. Each city gets the same six films. Try EASY10 or WELCOME. Choose a new empty development schema to regenerate date-relative data. Never enable dev or test against a production database.

## Verification

Run from backend/ with DB_USER, DB_PASSWORD and DB_PORT set. Integration tests write to a dedicated local easyticket_test schema and leave fictional fixtures for inspection. Never point those credentials at a production server.

```powershell
mvn test
mvn package
```

From frontend/ run the following commands. Browser tests require Microsoft Edge, both running servers and DEMO_PASSWORD set to the development password in the test terminal. Set APP_URL for an alternate UI origin. Tests create demo records and a simulated purchase followed by cancellation.

```powershell
npm run build
npx playwright test --workers=1
```

In Postman import [the collection](postman/EasyTicket.postman_collection.json). Set baseUrl, password and request-specific IDs in local values. Run login to store a token. Use the appropriate role before each protected operation. The examples include write and cancellation requests. Use only development data. See [API notes](docs/api-documentation.md). To run read-only smoke checks from the repository root, install Newman outside the frontend dependencies.

```powershell
npm.cmd install --prefix .local/tooling newman
$env:NODE_PATH="$PWD\.local\tooling\node_modules"
$env:SMOKE_URL='http://127.0.0.1:8080'
node docs/smoke.cjs
```

The smoke script checks public reads, malformed authentication bodies and protected-route denial. It expects the default seed IDs on a fresh demo database. See [verification notes](docs/verification.md) for measured results and remaining checks.

## Screenshots

![Interactive seats](screenshots/seating.png)
![Organizer dashboard](screenshots/host.png)
![Admin dashboard](screenshots/admin.png)
<img src="screenshots/mobile.png" width="320" alt="Mobile discovery page">

## Deployment notes

The public demo runs the root Dockerfile as one free Render web service in Singapore. Spring Boot serves the compiled React app and the API at the same origin. MySQL listens only on loopback inside the container. The showcase profile generates random credentials at startup, and /healthz reports ready after the initial catalog loads. Automatic deploys are off. To release new code, manually deploy the latest main commit from the Render dashboard.

Build backend/ with Maven and frontend/ with npm ci and npm run build. Deploy the executable JAR with Java 21. Serve frontend/dist through an HTTPS web server, route /api to Spring, and fall back to index.html for client navigation. Configure SPRING_PROFILES_ACTIVE=prod, a stable high-entropy JWT_SECRET, exact FRONTEND_URL, database credentials and optional mail settings through the deployment environment. Replace the local JDBC URL via SPRING_DATASOURCE_URL with a TLS-verified database URL. Apply the schema in a managed migration and disable automatic initialization with SPRING_SQL_INIT_MODE=never only after provisioning the tables and roles. To bootstrap an admin, register an account you control and promote its verified user ID through an authorized database administrator, incrementing users.version to revoke old tokens. Public registration cannot set ADMIN.

This is a resettable portfolio demo. Before accepting real customers, provision persistent MySQL storage, integrate a verified payment provider, replace the demo legal and support text, add monitoring, review secrets and privacy controls, run load tests and test backups. Future improvements include per-seat lock benchmarking, durable notification delivery, object storage for uploads and WebSocket updates.

## Author

Anusha · Java full-stack portfolio project developed with Codex assistance.
