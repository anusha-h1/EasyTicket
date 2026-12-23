package com.easyticket.booking;

import static com.easyticket.booking.Store.*;
import static org.junit.jupiter.api.Assertions.*;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(
  properties = {
    "spring.datasource.url=jdbc:mysql://127.0.0.1:${DB_PORT:3306}/easyticket_test?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true&allowPublicKeyRetrieval=true",
    "app.secret=TestOnlyRandomStringForTestingJwt1234",
    "DEMO_PASSWORD=TestingOnly123",
  }
)
@ActiveProfiles("test")
class BookingTest {

  @Autowired
  Sales sales;

  @Autowired
  Store db;

  long a, b, show, x, y;

  @BeforeEach
  void setup() {
    a = db.count("select id from users where email='fan@example.test'");
    b = db.count("select id from users where email='guest@example.test'");
    show = db.count("select min(id) from shows where starts>utc_timestamp()");
    for (var r : db.rows(
      "select * from bookings where show_id=? and status in ('PENDING','CONFIRMED')",
      show
    ))
      sales.cancel(num(r, "customer"), num(r, "id"), "Test reset", false);
    x = db.count(
      "select min(id) from show_seats where show_id=? and status='AVAILABLE'",
      show
    );
    y = x + 1;
  }

  @Test
  void race() throws Exception {
    var gate = new CyclicBarrier(2);
    try (var pool = Executors.newFixedThreadPool(2)) {
      var jobs = List.of(a, b)
        .stream()
        .map(uid ->
          pool.submit(() -> {
            gate.await(10, TimeUnit.SECONDS);
            try {
              sales.reserve(uid, show, List.of(x));
              return 201;
            } catch (ResponseStatusException e) {
              return e.getStatusCode().value();
            }
          })
        )
        .toList();
      assertEquals(
        Set.of(201, 409),
        Set.of(jobs.getFirst().get(), jobs.getLast().get())
      );
      assertEquals(
        1,
        db.count(
          "select count(*) from bookings where show_id=? and status='PENDING'",
          show
        )
      );
    }
  }

  @Test
  void rollback() {
    long id = sales.reserve(a, show, List.of(y));
    assertThrows(ResponseStatusException.class, () ->
      sales.reserve(b, show, List.of(x, y))
    );
    assertThrows(ResponseStatusException.class, () ->
      sales.cancel(b, id, "Attempt", false)
    );
    assertEquals(
      "AVAILABLE",
      db.one("select status from show_seats where id=?", x).get("status")
    );
  }

  @Test
  void payAndRefund() {
    long id = sales.reserve(b, show, List.of(y, x));
    sales.coupon(b, id, "EASY10");
    String txn = (String) sales.create(b, id, "UPI").get("txn");
    assertEquals(txn, sales.create(b, id, "UPI").get("txn"));
    sales.verify(b, id, txn, true);
    sales.verify(b, id, txn, true);
    assertEquals(
      2,
      db.count(
        "select count(*) from tickets t join booking_seats i on t.item=i.id where i.booking=? and t.status='VALID'",
        id
      )
    );
    sales.cancel(b, id, "Plans changed", false);
    sales.reconcile();
    assertThrows(ResponseStatusException.class, () ->
      sales.cancel(b, id, "Again", false)
    );
    assertEquals(
      1,
      db.count(
        "select count(*) from refunds r join payments p on p.id=r.payment where p.booking=? and r.amount=p.amount and r.status='REFUNDED'",
        id
      )
    );
  }

  @Test
  void late() {
    long id = sales.reserve(b, show, List.of(x));
    var txn = (String) sales.create(b, id, "UPI").get("txn");
    db.run(
      "update bookings set expires=utc_timestamp()-interval 1 second where id=?",
      id
    );
    sales.expire(show);
    long other = sales.reserve(a, show, List.of(x));
    sales.verify(b, id, txn, true);
    assertEquals(
      other,
      db.count("select booking from show_seats where id=?", x)
    );
    assertEquals(
      1,
      db.count(
        "select count(*) from refunds r join payments p on p.id=r.payment where p.booking=?",
        id
      )
    );
  }

  @Test
  void failed() {
    long id = sales.reserve(b, show, List.of(x));
    sales.verify(b, id, (String) sales.create(b, id, "UPI").get("txn"), false);
    assertEquals(
      "FAILED",
      db.one("select status from bookings where id=?", id).get("status")
    );
    assertTrue(sales.reserve(a, show, List.of(x)) > 0);
  }
}
