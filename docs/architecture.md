# EasyTicket design
```mermaid
flowchart LR
 Browser[React Router + Fetch] --> Security[Spring Security JWT]
 Security --> MVC --> Services
 Scheduler --> Services
 Services --> JPA[Hibernate + Spring JDBC]
 JPA --> MySQL
 Services --> Tickets[ZXing + PDF]
```
## Plan
1. Set up backend/, frontend/, database/, docs/, screenshots/ and postman/. Generate the relationship diagram from schema.sql.
2. Authenticate accounts against roles and enforce resource ownership.
3. Link organizers to events, venues to seats and events to scheduled performances.
4. Reserve show inventory transactionally. Lock the show first and process seats in stable order. Commit before checkout.
5. Verify simulated payments against pending bookings. Issue one ticket per sold seat and reverse sales via refunds.
6. Connect discovery, checkout and role dashboards. Exercise races on isolated MySQL and build Vite.
7. Package setup, test evidence and interview notes.
