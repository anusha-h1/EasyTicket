# EasyTicket HTTP API

79 operations exported from the running Spring Boot server. See [OpenAPI](openapi.json) and /swagger-ui/index.html.

Set baseUrl and password locally. Login saves the bearer token. Change email to switch roles. Replace example IDs with values from your own database. Do not run management actions in bulk. The collection covers each method, not a sequenced test script.

Public reads include catalog, events and show inventory. Customers own bookings, tickets and social data. Organizer and admin routes require corresponding privileges. Admins also have organizer access. Authentication is stateless. Use Bearer in the Authorization header. Tokens expire in one hour.

GET /api/events/search accepts q, city, language, category name, date (IST), min, max, rating, sort (date, price, popularity, rating), page (zero based) and size (1–100). GET /api/events/{id}/shows returns show IDs. GET /api/shows/{id}/seats returns inventory IDs. Use those IDs for seats, never physical seat numbers.

For example a reservation returns HTTP 201 with {"id":42}. A conflicting request returns HTTP 409 with message "A seat is no longer available. Please choose again." Use booking ID 42 for the coupon and payment steps. Payment creation returns the server transaction identifier txn. Send that exact identifier with success true or false to resolve the simulation. Replaying the attempt returns its stored result. A delayed capture is refunded. GET /api/bookings/42 includes items, ticket references and server secondsLeft. PDF downloads require authentication.

Use ISO 8601 with UTC offsets for write requests. Show DATETIME values without an offset represent UTC. Money is in INR. For password changes token means the current password. For resets it means the emailed reset code. The review, scan, and coupon operations enforce eligibility server-side.

| Operation | Example JSON |
|---|---|
| GET /api/users/profile | — |
| PUT /api/users/profile | `{"name":"Asha","city":"Bengaluru","interests":"Concerts"}` |
| PUT /api/users/change-password | `{"token":"{{resetCode}}","password":"{{password}}"}` |
| PUT /api/reviews/{id} | `{"eventId":1,"rating":5,"comment":"Great music"}` |
| DELETE /api/reviews/{id} | — |
| PUT /api/organizer/venues/{id} | `{"name":"Asha","address":"12 Park Rd","state":"Karnataka","description":"An evening of music"}` |
| PUT /api/organizer/events/{id} | `{"title":"Monsoon Live","description":"An evening of music","category":1,"city":"Bengaluru","language":"English","age":"12+","duration":120,"poster":"","banner":""}` |
| DELETE /api/organizer/events/{id} | — |
| PUT /api/admin/categories/{id} | `{"name":"Asha"}` |
| DELETE /api/admin/categories/{id} | — |
| POST /api/wishlist/{id} | — |
| DELETE /api/wishlist/{id} | — |
| POST /api/waiting-list | `{"showId":1,"quantity":1}` |
| POST /api/users/logout | — |
| POST /api/tickets/verify | `{"code":"{{ticketId}}","confirm":false}` |
| POST /api/seats/reserve | `{"showId":1,"seats":[2]}` |
| POST /api/bookings | `{"showId":1,"seats":[2]}` |
| POST /api/seats/release | `{"bookingId":1,"reason":"Schedule conflict"}` |
| POST /api/reviews | `{"eventId":1,"rating":5,"comment":"Great music"}` |
| POST /api/recent/{id} | — |
| POST /api/payments/verify | `{"bookingId":1,"txn":"{{txn}}","success":true}` |
| POST /api/payments/create | `{"bookingId":1,"method":"UPI"}` |
| GET /api/organizer/venues | — |
| POST /api/organizer/venues | `{"name":"Asha","address":"12 Park Rd","city":"Bengaluru","state":"Karnataka","description":"An evening of music","rows":6,"columns":10,"disabled":""}` |
| GET /api/organizer/events | — |
| POST /api/organizer/events | `{"title":"Monsoon Live","description":"An evening of music","category":1,"city":"Bengaluru","language":"English","age":"12+","duration":120,"poster":"","banner":""}` |
| POST /api/organizer/events/{id}/submit | — |
| POST /api/organizer/events/{id}/shows | `{"venue":1,"starts":"2030-04-02T11:00:00Z","opens":"2026-01-01T00:00:00Z","closes":"2030-04-02T10:00:00Z","regular":199,"premium":350,"vip":499}` |
| POST /api/coupons/validate | `{"bookingId":1,"code":"EASY10"}` |
| POST /api/bookings/{id}/cancel | `{"reason":"Schedule conflict"}` |
| POST /api/auth/reset-password | `{"token":"{{resetCode}}","password":"{{password}}"}` |
| POST /api/auth/register | `{"name":"Asha","email":"demo{{$timestamp}}@example.test","password":"{{password}}","role":"CUSTOMER","city":"Bengaluru"}` |
| POST /api/auth/login | `{"email":"guest@example.test","password":"{{password}}"}` |
| POST /api/auth/forgot-password | `{"email":"guest@example.test"}` |
| GET /api/admin/coupons | — |
| POST /api/admin/coupons | `{"code":"EASY10","kind":"PERCENT","amount":10,"minimum":100,"cap":150,"expires":"2030-04-01T00:00:00Z","quota":100,"firstOnly":false,"eventId":1}` |
| POST /api/admin/categories | `{"name":"Asha"}` |
| PATCH /api/notifications/{id}/read | — |
| PATCH /api/notifications/read-all | — |
| PATCH /api/admin/users/{id}/block | — |
| PATCH /api/admin/users/{id}/unblock | — |
| PATCH /api/admin/events/{id}/reject | — |
| PATCH /api/admin/events/{id}/approve | — |
| PATCH /api/admin/coupons/{id} | — |
| GET /api/wishlist | — |
| GET /api/waiting-list/my-entries | — |
| GET /api/tickets/{id} | — |
| GET /api/tickets/{id}/download | — |
| GET /api/shows/{id} | — |
| GET /api/shows/{id}/seats | — |
| GET /api/recent | — |
| GET /api/payments/{id} | — |
| GET /api/organizer/shows | — |
| GET /api/admin/events | — |
| GET /api/organizer/bookings | — |
| GET /api/admin/bookings | — |
| GET /api/organizer/analytics | — |
| GET /api/admin/analytics | — |
| GET /api/notifications | — |
| GET /api/events/{id} | — |
| GET /api/events/{id}/shows | — |
| GET /api/events/{id}/reviews | — |
| GET /api/events/trending | — |
| GET /api/events | — |
| GET /api/events/search | — |
| GET /api/events/recommended | — |
| GET /api/events/upcoming | — |
| GET /api/catalog | — |
| GET /api/bookings/{id} | — |
| GET /api/bookings/my-bookings | — |
| GET /api/admin/users | — |
| GET /api/admin/reviews | — |
| GET /api/admin/refunds | — |
| GET /api/admin/payments | — |
| GET /api/admin/organizers | — |
| GET /api/admin/audit-logs | — |
| DELETE /api/waiting-list/{id} | — |
| DELETE /api/organizer/shows/{id} | — |
| DELETE /api/admin/reviews/{id} | — |
