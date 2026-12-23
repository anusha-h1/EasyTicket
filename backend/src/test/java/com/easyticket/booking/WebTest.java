package com.easyticket.booking;

import static com.easyticket.booking.Store.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@SpringBootTest(
  properties = {
    "spring.datasource.url=jdbc:mysql://127.0.0.1:${DB_PORT:3306}/easyticket_test?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true&allowPublicKeyRetrieval=true",
    "app.secret=TestOnlyRandomStringForTestingJwt1234",
    "DEMO_PASSWORD=TestingOnly123",
  }
)
@ActiveProfiles("test")
@AutoConfigureMockMvc(
  print = org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint.NONE
)
class WebTest {

  @Autowired
  Accounts accounts;

  @Test
  void singleUseResetAndBlocking() throws Exception {
    String email = UUID.randomUUID() + "@example.test";
    long id = accounts.create(
      "Reset test",
      email,
      "TestingOnly123",
      "CUSTOMER",
      "Pune"
    );
    String code = UUID.randomUUID().toString();
    db.run(
      "insert into reset_tokens(customer,digest,expires) values(?,?,utc_timestamp()+interval 10 minute)",
      id,
      accounts.digest(code)
    );
    var body = Map.of("token", code, "password", "Updated456");
    call("POST", "/auth/reset-password", null, body, 200);
    call("POST", "/auth/reset-password", null, body, 404);
    var login = Map.of("email", email, "password", "Updated456");
    String bearer = call("POST", "/auth/login", null, login, 200)
      .get("token")
      .asText();
    var profile = call("GET", "/users/profile", bearer, null, 200);
    assertEquals("CUSTOMER", profile.get("role").asText());
    assertFalse(profile.has("password"));
    String admin = login("admin");
    call("PATCH", "/admin/users/" + id + "/block", admin, null, 200);
    call("GET", "/users/profile", bearer, null, 401);
    call("POST", "/auth/login", null, login, 401);
    call("PATCH", "/admin/users/" + id + "/unblock", admin, null, 200);
    call("POST", "/auth/login", null, login, 200);
  }

  @Test
  void eventCancellation() throws Exception {
    String host = login("host"),
      fan = login("guest");
    lifecycle();
    long id = db.count(
      "select max(id) from events where title='Test show' and status='APPROVED'"
    );
    long show = db.count("select id from shows where event_id=?", id);
    long seat = db.count(
      "select min(id) from show_seats where show_id=? and status='AVAILABLE'",
      show
    );
    long booking = call(
      "POST",
      "/bookings",
      fan,
      Map.of("showId", show, "seats", List.of(seat)),
      201
    )
      .get("id")
      .asLong();
    var pay = call(
      "POST",
      "/payments/create",
      fan,
      Map.of("bookingId", booking, "method", "UPI"),
      200
    );
    call(
      "POST",
      "/payments/verify",
      fan,
      Map.of("bookingId", booking, "txn", pay.get("txn"), "success", true),
      200
    );
    call("DELETE", "/organizer/events/" + id, host, null, 200);
    call("GET", "/events/" + id, null, null, 404);
    assertEquals(
      1,
      db.count(
        "select count(*) from refunds r join payments p on p.id=r.payment where p.booking=?",
        booking
      )
    );
    assertEquals(
      "CANCELLED",
      call("GET", "/bookings/" + booking, fan, null, 200)
        .get("items")
        .get(0)
        .get("status")
        .asText()
    );
  }

  @Autowired
  MockMvc mvc;

  @Autowired
  ObjectMapper json;

  @Autowired
  Store db;

  @Test
  void manageSchedule() throws Exception {
    String host = login("host"),
      other = login("stage"),
      admin = login("admin");
    String name = UUID.randomUUID().toString();
    call("POST", "/admin/categories", admin, Map.of("name", name), 200);
    long cat = db.count("select id from categories where name=?", name);
    call(
      "PUT",
      "/admin/categories/" + cat,
      admin,
      Map.of("name", name + " updated"),
      200
    );
    call("DELETE", "/admin/categories/" + cat, admin, null, 200);
    var hall = Map.of(
      "name",
      name,
      "description",
      "Indoor",
      "address",
      "Garden Road",
      "city",
      "Bengaluru",
      "state",
      "KA",
      "rows",
      4,
      "columns",
      5
    );
    long venue = call("POST", "/organizer/venues", host, hall, 200)
      .get("id")
      .asLong();
    call("PUT", "/organizer/venues/" + venue, other, hall, 403);
    call("PUT", "/organizer/venues/" + venue, host, hall, 200);
    var e = Map.of(
      "title",
      "Schedule",
      "description",
      "Testing",
      "category",
      1,
      "language",
      "English",
      "age",
      "12+",
      "duration",
      90,
      "city",
      "Bengaluru"
    );
    long id = call("POST", "/organizer/events", host, e, 200)
      .get("id")
      .asLong();
    var now = Instant.now();
    var show = Map.of(
      "venue",
      venue,
      "opens",
      now.minusSeconds(100),
      "starts",
      now.plusSeconds(3600),
      "closes",
      now.plusSeconds(3000),
      "regular",
      100,
      "premium",
      150,
      "vip",
      250
    );
    long sid = call(
      "POST",
      "/organizer/events/" + id + "/shows",
      host,
      show,
      200
    )
      .get("id")
      .asLong();
    call("DELETE", "/organizer/shows/" + sid, other, null, 403);
    call("DELETE", "/organizer/shows/" + sid, host, null, 200);
    call("POST", "/organizer/events/" + id + "/submit", host, null, 409);
  }

  JsonNode call(
    String method,
    String path,
    String token,
    Object body,
    int expected
  ) throws Exception {
    var req = request(
      org.springframework.http.HttpMethod.valueOf(method),
      "/api" + path
    );
    if (token != null) req.header("Authorization", "Bearer " + token);
    if (body != null) req
      .contentType("application/json")
      .content(json.writeValueAsBytes(body));
    var result = mvc
      .perform(req)
      .andExpect(status().is(expected))
      .andReturn()
      .getResponse();
    return json.readTree(result.getContentAsByteArray());
  }

  String login(String name) throws Exception {
    return call(
      "POST",
      "/auth/login",
      null,
      Map.of("email", name + "@example.test", "password", "TestingOnly123"),
      200
    )
      .get("token")
      .asText();
  }

  @Test
  void auth() throws Exception {
    var body = new HashMap<>(
      Map.of(
        "name",
        "Test",
        "email",
        UUID.randomUUID() + "@example.test",
        "password",
        "TestingOnly123",
        "role",
        "ADMIN",
        "city",
        "Pune"
      )
    );
    call("POST", "/auth/register", null, body, 400);
    body.put("role", "CUSTOMER");
    call("POST", "/auth/register", null, body, 201);
    call("POST", "/auth/register", null, body, 409);
    body.put("password", "incorrect");
    call("POST", "/auth/login", null, body, 401);
    call("GET", "/users/profile", null, null, 401);
    var token = login("guest");
    call("GET", "/admin/users", token, null, 403);
    call("GET", "/users/profile", token, null, 200);
    call("POST", "/users/logout", token, null, 200);
    call("GET", "/users/profile", token, null, 401);
  }

  @Test
  void discovery() throws Exception {
    var result = call(
      "GET",
      "/events/search?city=Bengaluru&q=Neon",
      null,
      null,
      200
    );
    assertFalse(result.isEmpty());
    String id = result.get(0).get("id").asText();
    String fan = login("fan");
    call("GET", "/events/recommended", fan, null, 200);
    call("DELETE", "/wishlist/" + id, fan, null, 200);
    call("POST", "/wishlist/" + id, fan, null, 200);
    assertFalse(call("GET", "/wishlist", fan, null, 200).isEmpty());
    call("DELETE", "/wishlist/" + id, fan, null, 200);
    call("PATCH", "/notifications/read-all", fan, null, 200);
    assertFalse(call("GET", "/notifications", fan, null, 200).isEmpty());
    call("GET", "/admin/analytics", login("admin"), null, 200);
  }

  @Test
  void lifecycle() throws Exception {
    String host = login("host"),
      admin = login("admin"),
      fan = login("guest");
    var e = Map.of(
      "title",
      "Test show",
      "description",
      "Testing",
      "category",
      1,
      "language",
      "English",
      "age",
      "12+",
      "duration",
      90,
      "city",
      "Bengaluru"
    );
    long id = call("POST", "/organizer/events", host, e, 200)
      .get("id")
      .asLong();
    call("PUT", "/organizer/events/" + id, login("stage"), e, 403);
    long venue = call(
      "POST",
      "/organizer/venues",
      host,
      Map.of(
        "name",
        UUID.randomUUID(),
        "address",
        "Road",
        "city",
        "Bengaluru",
        "state",
        "KA",
        "rows",
        3,
        "columns",
        4
      ),
      200
    )
      .get("id")
      .asLong();
    var now = Instant.now();
    var show = Map.of(
      "venue",
      venue,
      "opens",
      now.minusSeconds(100),
      "starts",
      now.plusSeconds(3600),
      "closes",
      now.plusSeconds(3000),
      "regular",
      100,
      "premium",
      150,
      "vip",
      250
    );
    String base = "/organizer/events/" + id;
    long sid = call("POST", base + "/shows", host, show, 200)
      .get("id")
      .asLong();
    call("POST", base + "/shows", host, show, 409);
    call("POST", base + "/submit", host, null, 200);
    call("PATCH", "/admin/events/" + id + "/approve", admin, null, 200);
    var seat = call("GET", "/shows/" + sid + "/seats", null, null, 200)
      .get(0)
      .get("id");
    long booking = call(
      "POST",
      "/seats/reserve",
      fan,
      Map.of("showId", sid, "seats", List.of(seat)),
      201
    )
      .get("id")
      .asLong();
    var pay = call(
      "POST",
      "/payments/create",
      fan,
      Map.of("bookingId", booking, "method", "UPI"),
      200
    );
    call(
      "POST",
      "/payments/verify",
      fan,
      Map.of("bookingId", booking, "txn", pay.get("txn"), "success", true),
      200
    );
    var ticket = call("GET", "/bookings/" + booking, fan, null, 200)
      .get("items")
      .get(0)
      .get("ticket")
      .asText();
    assertFalse(
      call("GET", "/tickets/" + ticket, fan, null, 200)
        .get("qr")
        .asText()
        .isBlank()
    );
    mvc
      .perform(
        get("/api/tickets/" + ticket + "/download").header(
          "Authorization",
          "Bearer " + fan
        )
      )
      .andExpect(status().isOk())
      .andExpect(content().contentType("application/pdf"));
    var scan = Map.of("code", ticket, "confirm", true);
    call("POST", "/tickets/verify", login("stage"), scan, 403);
    call("POST", "/tickets/verify", host, scan, 200);
    call("POST", "/tickets/verify", host, scan, 409);
  }
}
