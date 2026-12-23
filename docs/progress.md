# Development checklist

- [x] Plan and environment. MySQL 8 schema, diagrams, Vite, Spring Boot 3.5.7, embedded Java 21 compiler.
- [x] Auth. Registration, BCrypt, JWT validation, role checks, revocation, account settings and reset codes.
- [x] Events. Organizer drafts, posters, venue layout, show scheduling, moderation, city and catalog search.
- [x] Inventory. Show-level pessimistic locking, conditional writes, expiring holds, per-show unique inventory and scheduled cleanup.
- [x] Booking. Server prices, limited coupon quotas, simulated payment, late capture and refund handling.
- [x] Tickets. QR and PDF generation, manual and browser-supported scanner entry, single-use check-in.
- [x] React. Public, protected, checkout, ticket history, waiting list, account and help views. Responsive layouts and theme switch.
- [x] Staff. Organizer and administrator workflows, charts and reporting.
- [x] Extras. Recently viewed items, wishlist, recommendations, notifications, audit history, verified reviews and seat polling.
- [x] Local verification and documentation. See README for test scope.
- [ ] Verify physical camera scanning and SMTP delivery with configured devices and credentials.
- [ ] Production release work. External security review, load testing, deployment, secrets management, database migrations, backups and monitoring.
- [ ] Optional integrations. Real payment provider sandbox, WebSocket updates, Docker images.

## Design choices

Spring MVC controllers and services are colocated in the requested Java base package. This repository uses Spring Data JPA for profiles and pessimistic show locks, plus a shared Spring JDBC repository and explicit query projections. The database has 23 domain tables. It does not duplicate every table as a Hibernate entity. The frontend groups related steps into shared pages. The customer dashboard is My tickets, and checkout and payment share a single booking URL. City and category selection use the catalog API. Notifications use after-commit transactions. A durable retry queue remains a production enhancement.

Attendance verification requires a used ticket and a finished performance. The venue layout generator creates alphabetic rows, configurable column counts, selectable disabled labels, a VIP last row and premium back rows. There is no arbitrary floor-plan editor. Event schedule edits require a draft or rejected event. Cancelled performances stay in history. A failed payment ends the reservation and the customer must reserve again. The simulation accepts no banking data.

The supported demo region is India. Venue dates and reports use IST. The PDF's built-in Helvetica font substitutes unsupported non-Latin characters and long text is shortened. Browser refresh clears the in-memory token. Management lists are suited to demonstration volumes. Search is paginated. Capacity and charge policies should be reviewed before real sales.
