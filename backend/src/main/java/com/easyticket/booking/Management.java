package com.easyticket.booking;

import static com.easyticket.booking.Security.*;
import static com.easyticket.booking.Store.*;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
class Management {

  final Store db;
  final Sales sales;

  record Location(
    @NotBlank String name,
    @NotBlank String address,
    @NotBlank String state,
    @NotBlank String description
  ) {}

  @PutMapping("/organizer/venues/{id}")
  @Transactional
  void updateVenue(
    @PathVariable long id,
    @Valid @RequestBody Location location
  ) {
    var venue = db.one("select owner from venues where id=? for update", id);
    allow(admin() || num(venue, "owner") == user());
    db.run(
      "update venues set name=?,address=?,state=?,description=? where id=?",
      location.name,
      location.address,
      location.state,
      location.description,
      id
    );
    db.audit(user(), "UPDATE", "venue", id);
  }

  @DeleteMapping("/organizer/shows/{id}")
  void cancelShow(@PathVariable long id) {
    sales.cancelShow(id);
  }

  @PutMapping("/admin/categories/{id}")
  @Transactional
  void rename(@PathVariable long id, @RequestBody Map<String, String> body) {
    require(
      body.get("name") != null && !body.get("name").isBlank(),
      "Enter a category"
    );
    db.run("update categories set name=? where id=?", body.get("name"), id);
    db.audit(user(), "UPDATE", "category", id);
  }

  @GetMapping("/admin/users")
  Object users() {
    return db.rows(
      "select u.id,u.name,email,r.name as role,blocked,city from users u join roles r on u.role=r.id"
    );
  }

  @GetMapping("/admin/organizers")
  Object organizers() {
    return db.rows(
      "select u.id,company,email,blocked from users u join organizers o on u.id=o.owner"
    );
  }

  @PatchMapping({ "/admin/users/{id}/block", "/admin/users/{id}/unblock" })
  @Transactional
  void block(
    @PathVariable long id,
    jakarta.servlet.http.HttpServletRequest request
  ) {
    boolean block = request.getRequestURI().endsWith("/block");
    allow(id != user());
    db.run(
      "update users set blocked=?,version=version+1 where id=?",
      block,
      id
    );
    db.audit(user(), block ? "BLOCK" : "UNBLOCK", "user", id);
  }

  @GetMapping("/admin/payments")
  Object payments() {
    return db.rows("select * from payments order by id desc");
  }

  @GetMapping("/admin/refunds")
  Object refunds() {
    return db.rows("select * from refunds order by id desc");
  }

  @GetMapping("/admin/audit-logs")
  Object logs() {
    return db.rows("select * from audit_logs order by id desc limit 500");
  }

  @GetMapping("/admin/reviews")
  Object reviews() {
    return db.rows("select * from reviews order by id desc");
  }

  @GetMapping("/admin/coupons")
  Object coupons() {
    return db.rows("select * from coupons order by id desc");
  }

  @PostMapping("/admin/categories")
  void category(@RequestBody Map<String, String> c) {
    require(
      c.get("name") != null && !c.get("name").isBlank(),
      "Enter a category"
    );
    db.run("insert into categories(name) values(?)", c.get("name"));
  }

  @DeleteMapping("/admin/categories/{id}")
  void remove(@PathVariable long id) {
    db.run("delete from categories where id=?", id);
  }

  record Offer(
    @NotBlank String code,
    @NotNull @Pattern(regexp = "PERCENT|FIXED") String kind,
    @NotNull @Positive BigDecimal amount,
    @NotNull @PositiveOrZero BigDecimal minimum,
    @NotNull @Positive BigDecimal cap,
    @NotNull @Future Instant expires,
    @Positive int quota,
    boolean firstOnly,
    Long eventId
  ) {}

  @PostMapping("/admin/coupons")
  void coupon(@Valid @RequestBody Offer c) {
    db.run(
      "insert into coupons(code,kind,amount,minimum,cap,expires,quota,first_only,event_id) values(?,?,?,?,?,?,?,?,?)",
      c.code,
      c.kind,
      c.amount,
      c.minimum,
      c.cap,
      c.expires,
      c.quota,
      c.firstOnly,
      c.eventId
    );
  }

  @PatchMapping("/admin/coupons/{id}")
  void toggle(@PathVariable long id) {
    db.run("update coupons set active=not active where id=?", id);
  }

  @GetMapping({ "/admin/bookings", "/organizer/bookings" })
  Object bookings(@RequestParam(required = false) Long eventId) {
    return db.rows(
      BookingApi.BASE +
        " where (e.owner=? or ?) and (? is null or e.id=?) order by b.id desc",
      user(),
      admin(),
      eventId,
      eventId
    );
  }

  @GetMapping({ "/admin/analytics", "/organizer/analytics" })
  Object stats(
    @RequestParam(defaultValue = "2000-01-01") LocalDate from,
    @RequestParam(defaultValue = "2099-01-01") LocalDate to
  ) {
    String tail = """
    from bookings b join shows s on s.id=b.show_id join events e on e.id=s.event_id join categories c on c.id=e.category
    left join payments p on p.booking=b.id left join refunds r on r.payment=p.id
    where (e.owner=? or ?) and date(b.created+interval 330 minute) between ? and ?
    """;
    Object[] args = { user(), admin(), from, to };
    var m = db.one(
      """
      select count(*) bookings,count(if(b.status='CONFIRMED',1,null)) confirmed,count(if(b.status='FAILED',1,null)) failed,
      count(if(b.status in ('CANCELLED','REFUNDED'),1,null)) cancelled,
      coalesce(sum(if(p.status in ('SUCCESS','REFUNDED','REFUND_PENDING'),p.amount,0)),0) gross,
      coalesce(sum(r.amount),0) refunds,coalesce(sum(if(p.status='SUCCESS',p.amount,0)),0) net
      """ + tail,
      args
    );
    m.putAll(
      db.one(
        "select count(*) events,count(if(status='PENDING',1,null)) pending,count(if(status in ('APPROVED','ACTIVE'),1,null)) upcoming from events where owner=? or ?",
        user(),
        admin()
      )
    );
    if (admin()) {
      m.put("users", db.count("select count(*) from users"));
      m.put("organizers", db.count("select count(*) from organizers"));
    }
    m.put(
      "occupancy",
      db
        .one(
          "select coalesce(round(100*avg(i.status='BOOKED'),1),0) pct from show_seats i join shows s on i.show_id=s.id join events e on s.event_id=e.id where i.status<>'DISABLED' and (e.owner=? or ?) and date(s.starts+interval 330 minute) between ? and ?",
          args
        )
        .get("pct")
    );
    for (String key : List.of("monthly", "popular", "categories", "cities")) {
      String col = switch (key) {
        case "monthly" -> "date_format(b.created+interval 330 minute,'%Y-%m')";
        case "popular" -> "e.title";
        case "cities" -> "e.city";
        default -> "c.name";
      };
      m.put(
        key,
        db.rows(
          "select " +
            col +
            " as label,count(*) bookings,sum(if(b.status='CONFIRMED',b.total,0)) revenue,sum(if(b.status='CONFIRMED',(select count(*) from booking_seats bs where bs.booking=b.id),0)) tickets " +
            tail +
            " group by 1 order by " +
            (key.equals("monthly") ? "1" : "tickets desc"),
          args
        )
      );
    }
    return m;
  }
}
