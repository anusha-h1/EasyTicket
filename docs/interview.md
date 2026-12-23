# EasyTicket interview guide

## How would you introduce the project?
I built a ticketing platform for local events. A customer can discover a show, reserve adjacent seats and buy them with a simulated payment. Organizers publish shows and check people in. An admin moderates the catalog. The hardest problem is deciding who owns a seat when two customers click at the same time.

## What happens when I click Reserve?
React sends show and inventory IDs with a bearer token. Spring Security validates it and identifies the customer. A controller validates the input. Sales starts a transaction and asks a Spring Data repository to lock the show. The service checks the booking window and removes expired holds. It claims the requested inventory rows in ID order and records prices from MySQL. It returns a booking ID only after commit.

## Why have both seats and show seats?
A hall has permanent seat labels. A screening needs separate prices and availability. The unique pair of show and seat prevents duplicate inventory rows. Booking seats preserve historical prices and connect each seat purchase to a ticket. Cancelled bookings retain this history even when the same inventory is resold.

## How does the lock prevent overselling?
Pessimistic locking asks MySQL to make other writers wait. After the first writer commits, the next customer sees the hold. An update conditioned on AVAILABLE must change one row. If it changes none, an unchecked conflict rolls back every change. HTTP 409 tells the client to refresh. The show lock also serializes unrelated seats in that performance. For a very busy show, I would benchmark locking only the selected inventory rows.

Optimistic locking instead compares a version at write time. A stale write fails and the application can retry. I chose a pessimistic lock for highly contested inventory. I would consider a version column for rarely conflicting edits to draft events.

## Why does the countdown survive a closed tab?
MySQL stores the expiry in UTC. The countdown is just a display. A scheduled method cleans up expired reservations every 15 seconds and a new reservation also checks expiry. A browser cannot extend a hold. Payment and check-in do not rely on the browser clock.

## What does payment verification mean here?
The simulator creates a transaction ID tied to an owner, amount and booking. It accepts a demonstration outcome only for that transaction. Repeated calls return the stored result. A late successful outcome creates a refund without reclaiming another person's seat. Real money would require an authenticated provider callback and reconciliation. No card information is collected.

## How do cancellation, discounts and refunds work?
The service checks ownership, the cancellation deadline and ticket use. It releases inventory, invalidates tickets and records a full refund in one transaction. A unique payment link prevents refund duplication. The scheduler finishes simulated refunds. Coupon quota checks lock the coupon and use BigDecimal to cap and round the discount. A pending hold consumes quota until released.

## How are QR tickets protected?
ZXing renders a random UUID into a QR image. Personal details are outside the code. PDFBox writes the ticket and QR into a PDF. An authorized organizer can look up the token or type a ticket number. Check-in changes VALID to USED conditionally. Only one concurrent update can succeed. A QR image should be treated like a bearer document.

## What do Spring and Hibernate do?
@SpringBootApplication starts the application. @RestController maps HTTP requests. @Valid checks request records. @Service holds business rules, @Repository encapsulates database access and @Transactional commits or rolls back a service call. @Scheduled starts periodic work. @RestControllerAdvice standardizes errors.

JPA describes entity mappings and repository operations. Hibernate implements JPA. A member has a role and optionally one organizer profile. Its saved events form a many-to-many association. The application also uses parameterized Spring JDBC for reporting and conditional updates within the same transaction. Query projections keep database objects out of API responses.

## How does security work?
BCrypt hashes passwords. Signed access tokens expire after an hour. A token version check allows logout, blocking and password changes to revoke outstanding sessions. Roles protect route families. Ownership checks protect individual records. Registration excludes the admin role. Reset codes are stored as digests and consumed inside a transaction. The React app keeps the bearer token in memory. Refreshing the tab requires signing in again.

## What makes the React client maintainable?
Function components share session state with Context. useState holds selection and busy states. useEffect synchronizes fetches and timers. useRef tracks the camera element. React Router maps URLs to pages. The shared fetch helper handles errors and auth headers. Seat polling waits for each request before scheduling the next one and aborts on unmount.

## How do you test the hard parts?
A CyclicBarrier starts two Java workers together against a separate MySQL schema. Tests assert a single winner and check rollback when just one seat conflicts. MockMvc exercises authorization and end-to-end HTTP contracts. Mockito checks that invalid selections fail before locking. Playwright exercises the UI in Edge. I would add load testing and a real gateway sandbox before deployment.

## Where would you optimize?
Indexes support show schedules, booking history, expiry and seat lookups. I would inspect query plans for search and analytics, move uploaded images to object storage, paginate management reports, partition work between scheduler instances and introduce an outbox for guaranteed notifications. Public deployment also needs HTTPS, backups, monitoring, CSP and an externalized signing secret.
