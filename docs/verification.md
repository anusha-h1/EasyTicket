# Local verification

| Check | Observed result | Scope |
|---|---|---|
| Maven package | 13 tests passed, zero skipped | Java 21, MySQL 8.0.45, JUnit, Mockito and MockMvc |
| Vite production build | Completed | React JavaScript, ES modules and plain CSS |
| Edge via Playwright | Four tests passed | Customer journey, registration and protected redirect, organizer and admin dashboards |
| Postman collection via Newman | 79 assertions passed | All exported operations. Public GETs, malformed auth requests, unauthenticated denial of protected routes |

The seat race uses a barrier with two independent threads and checks for a single winner. The rollback test requests an available seat and a conflicting seat and checks that the first seat remains available. The late capture test gives an expired seat to another buyer and verifies that refund processing preserves the new owner. HTTP tests exercise role boundaries, blocking, password resets, approval, venue conflict detection, show management, QR creation, PDF responses and repeated check-in. Repeated payment and refund tests exercise idempotency.

These runs do not establish production capacity or prove every state combination. The Newman smoke checks do not exercise every authorized write. Camera hardware, outbound email, non-India time zones, production deployment and the interactive PowerShell launcher were not tested end to end. Browser tests use a seeded guest and a new fictional registration. The database-backed tests must run only on a dedicated local test schema.
