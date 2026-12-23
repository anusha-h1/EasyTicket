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

@Service
@RequiredArgsConstructor
@Transactional
class Sales {

  final Store db;
  final Performances shows;
  final Catalog catalog;

  @Value("${app.limit}")
  int limit;

  @Value("${app.cutoff}")
  int cutoff;

  void lock(long show) {
    if (
      shows.lock(show).isEmpty()
    ) throw new org.springframework.web.server.ResponseStatusException(
      HttpStatus.NOT_FOUND,
      "Show not found"
    );
  }

  public long reserve(long uid, long show, List<Long> ids) {
    require(
      !ids.isEmpty() &&
        ids.size() <= limit &&
        new HashSet<>(ids).size() == ids.size(),
      "Check seat count or duplicate seats"
    );
    lock(show);
    check(
      db.count(
        "select count(*) from shows s join events e on e.id=s.event_id where s.id=? and s.status='ACTIVE' and e.status in ('APPROVED','ACTIVE') and utc_timestamp()>=opens and utc_timestamp()<closes",
        show
      ) == 1,
      "Show closed"
    );
    expire(show);
    check(
      db.count(
        "select count(*) from bookings where show_id=? and customer=? and status='PENDING'",
        show,
        uid
      ) == 0,
      "Resume your pending booking from My tickets"
    );
    long id = db.insert(
      "insert into bookings(customer,show_id,status,expires,subtotal,fee,total) select ?,id,'PENDING',least(closes,utc_timestamp()+interval 5 minute),0,?,0 from shows where id=?",
      uid,
      15 * ids.size(),
      show
    );
    for (long seat : ids.stream().sorted().toList()) {
      check(
        db.run(
          "update show_seats set booking=?,status='LOCKED' where id=? and show_id=? and status='AVAILABLE'",
          id,
          seat,
          show
        ) == 1,
        "A seat is no longer available. Please choose again."
      );
      db.run(
        "insert into booking_seats(booking,inventory,price) select ?,id,price from show_seats where id=?",
        id,
        seat
      );
    }
    db.run(
      "update bookings set subtotal=(select sum(price) from booking_seats where booking=?),total=subtotal+fee where id=?",
      id,
      id
    );
    db.run(
      "update waiting_list set status='RESERVED' where show_id=? and customer=?",
      show,
      uid
    );
    return id;
  }

  Map<String, Object> locked(long uid, long id) {
    long show = num(
      db.one("select show_id from bookings where id=? and customer=?", id, uid),
      "show_id"
    );
    lock(show);
    return db.one(
      "select *,cast(expires<=utc_timestamp() as signed) as late from bookings where id=? for update",
      id
    );
  }

  static BigDecimal discount(BigDecimal base, Map<String, Object> c) {
    BigDecimal value = money(c, "amount");
    if ("PERCENT".equals(c.get("kind"))) value = base
      .multiply(value)
      .movePointLeft(2);
    return value
      .min(money(c, "cap"))
      .min(base)
      .setScale(2, RoundingMode.HALF_UP);
  }

  public Object coupon(long uid, long id, String code) {
    var b = locked(uid, id);
    check(
      "PENDING".equals(b.get("status")) &&
        num(b, "late") == 0 &&
        db.count("select count(*) from payments where booking=?", id) == 0,
      "Checkout closed or payment already created"
    );
    db.run("delete from coupon_usage where booking=?", id);
    BigDecimal d = BigDecimal.ZERO;
    if (!code.isBlank()) {
      db.one("select id from users where id=? for update", uid);
      var c = db.one(
        "select * from coupons where code=? and active=1 and expires>utc_timestamp() and minimum<=? and (event_id is null or event_id=(select event_id from shows where id=?)) for update",
        code.trim(),
        b.get("subtotal"),
        b.get("show_id")
      );
      check(
        db.count(
          "select count(*) from coupon_usage where coupon=?",
          c.get("id")
        ) < num(c, "quota"),
        "Offer exhausted"
      );
      if (Boolean.TRUE.equals(c.get("first_only"))) check(
        db.count(
          "select count(*) from bookings where customer=? and id<>? and status in ('PENDING','CONFIRMED','REFUNDED')",
          uid,
          id
        ) == 0,
        "First booking only"
      );
      db.run(
        "insert into coupon_usage(coupon,booking) values(?,?)",
        c.get("id"),
        id
      );
      d = discount(money(b, "subtotal"), c);
    }
    db.run(
      "update bookings set discount=?,total=subtotal+fee-discount where id=?",
      d,
      id
    );
    return Map.of("discount", d);
  }

  public Map<String, Object> create(long uid, long id, String method) {
    var b = locked(uid, id);
    var existing = db.rows("select * from payments where booking=?", id);
    if (!existing.isEmpty()) return existing.getFirst();
    check(
      "PENDING".equals(b.get("status")) && num(b, "late") == 0,
      "Reservation expired or cancelled"
    );
    db.run(
      "insert into payments(booking,txn,method,amount,status) values(?,?,?,?,'PENDING')",
      id,
      UUID.randomUUID().toString(),
      method,
      b.get("total")
    );
    db.audit(uid, "PAYMENT_CREATED", "booking", id);
    return db.one("select * from payments where booking=?", id);
  }

  // The simulator only resolves an existing server-created attempt. No amount comes from the browser.
  public Object verify(long uid, long id, String txn, boolean success) {
    var b = locked(uid, id);
    var p = db.one(
      "select * from payments where booking=? and txn=? for update",
      id,
      txn
    );
    check(
      money(p, "amount").compareTo(money(b, "total")) == 0,
      "Amount mismatch"
    );
    if ("PENDING".equals(p.get("status"))) {
      boolean held = "PENDING".equals(b.get("status"));
      if (!success) {
        if (held) release(b, "FAILED", "Payment failed");
        db.run("update payments set status='FAILED' where booking=?", id);
      } else if (!held || num(b, "late") != 0) {
        if (held) release(b, "EXPIRED", "Reservation expired");
        refund(b);
      } else {
        int n = db.run(
          "update show_seats set status='BOOKED' where booking=? and status='LOCKED'",
          id
        );
        check(
          n > 0 &&
            n ==
              db.count(
                "select count(*) from booking_seats where booking=?",
                id
              ),
          "Reservation no longer held"
        );
        check(
          db.run(
            "update bookings set status='CONFIRMED' where id=? and expires>utc_timestamp()",
            id
          ) == 1,
          "Reservation just expired"
        );
        db.run("update payments set status='SUCCESS' where booking=?", id);
        for (var seat : db.rows(
          "select id from booking_seats where booking=?",
          id
        ))
          db.run(
            "insert into tickets(item,token,status) values(?,?,'VALID')",
            seat.get("id"),
            UUID.randomUUID().toString()
          );
        db.note(uid, "Payment successful · Booking #" + id + " confirmed");
        db.audit(uid, "CONFIRMED", "booking", id);
      }
      db.audit(
        uid,
        success ? "SIMULATED_CAPTURE" : "FAILED",
        "payment",
        num(p, "id")
      );
    }
    return db.one("select * from payments where booking=?", id);
  }

  void refund(Map<String, Object> b) {
    db.run(
      "insert into refunds(payment,amount,status) select id,amount,'REFUND_PENDING' from payments where booking=?",
      b.get("id")
    );
    db.run(
      "update payments set status='REFUND_PENDING' where booking=?",
      b.get("id")
    );
    db.note(
      b.get("customer"),
      "Full refund initiated for booking #" + b.get("id")
    );
  }

  void release(Map<String, Object> b, String status, String reason) {
    long id = num(b, "id");
    db.run(
      "update bookings set status=?,reason=? where id=?",
      status,
      reason,
      id
    );
    db.run(
      "update show_seats set status='AVAILABLE',booking=null where booking=?",
      id
    );
    db.run(
      "update tickets t join booking_seats i on t.item=i.id set t.status='CANCELLED' where i.booking=?",
      id
    );
    if ("CONFIRMED".equals(b.get("status"))) refund(b);
    else db.run("delete from coupon_usage where booking=?", id);
    db.note(
      b.get("customer"),
      "Booking #" + id + " · " + status + " · " + reason
    );
    db.audit(user(), status, "booking", id);
  }

  public void cancel(long uid, long id, String reason, boolean pendingOnly) {
    var b = locked(uid, id);
    if (!"PENDING".equals(b.get("status"))) {
      check(
        !pendingOnly && "CONFIRMED".equals(b.get("status")),
        "Booking cannot be cancelled"
      );
      check(
        db.count(
          "select count(*) from shows where id=? and starts>timestampadd(hour,?,utc_timestamp())",
          b.get("show_id"),
          cutoff
        ) == 1 &&
          db.count(
            "select count(*) from tickets t join booking_seats i on t.item=i.id where i.booking=? and t.status='USED'",
            id
          ) == 0,
        "Cancellation deadline passed or ticket used"
      );
    }
    release(b, "CANCELLED", reason);
  }

  public void cancelShow(long id) {
    long event = num(
      db.one("select event_id from shows where id=?", id),
      "event_id"
    );
    catalog.owned(event);
    lock(id);
    check(
      db.count(
        "select count(*) from shows where id=? and status='ACTIVE' and starts>utc_timestamp()",
        id
      ) == 1,
      "Only future active shows can be cancelled"
    );
    closeShow(id, "Show cancelled");
    db.audit(user(), "CANCELLED", "show", id);
  }

  private void closeShow(long id, String reason) {
    for (var b : db.rows(
      "select * from bookings where show_id=? and status in ('PENDING','CONFIRMED') for update",
      id
    ))
      release(b, "CANCELLED", reason);
    db.run("update shows set status='CANCELLED' where id=?", id);
    db.run("update waiting_list set status='CANCELLED' where show_id=?", id);
  }

  public void cancelEvent(long id) {
    var e = catalog.owned(id);
    check(
      !Set.of("COMPLETED", "CANCELLED").contains(e.get("status")),
      "Event closed"
    );
    for (var s : db.rows(
      "select id from shows where event_id=? and starts>utc_timestamp() order by id for update",
      id
    )) {
      closeShow(num(s, "id"), "Event cancelled");
    }
    db.run("update events set status='CANCELLED' where id=?", id);
    db.audit(user(), "CANCELLED", "event", id);
  }

  public void expire(long show) {
    lock(show);
    for (var b : db.rows(
      "select * from bookings where show_id=? and status='PENDING' and expires<=utc_timestamp() for update",
      show
    ))
      release(b, "EXPIRED", "Reservation expired");
  }

  public void reconcile() {
    for (var p : db.rows(
      "select p.id,p.booking,b.customer from payments p join bookings b on b.id=p.booking where p.status='REFUND_PENDING' for update"
    )) {
      db.run(
        "update refunds set status='REFUNDED' where payment=?",
        p.get("id")
      );
      db.run("update payments set status='REFUNDED' where id=?", p.get("id"));
      db.run(
        "update bookings set status='REFUNDED' where id=?",
        p.get("booking")
      );
      db.note(p.get("customer"), "Refund completed for #" + p.get("booking"));
      db.audit(null, "REFUNDED", "payment", num(p, "id"));
    }
    for (var b : db.rows(
      "select b.id,b.customer from bookings b join shows s on s.id=b.show_id where b.status='CONFIRMED' and b.reminded=0 and s.starts between utc_timestamp() and utc_timestamp()+interval 1 day for update"
    )) {
      db.note(
        b.get("customer"),
        "Coming up within 24 hours · booking #" + b.get("id")
      );
      db.run("update bookings set reminded=1 where id=?", b.get("id"));
    }
    db.run(
      "update events e set status='COMPLETED' where status in ('ACTIVE','APPROVED') and not exists(select 1 from shows s where s.event_id=e.id and s.ends>utc_timestamp())"
    );
    for (var w : db.rows(
      "select w.* from waiting_list w join shows s on s.id=w.show_id where w.status='WAITING' and s.closes>utc_timestamp() and w.quantity<=(select count(*) from show_seats i where i.show_id=w.show_id and i.status='AVAILABLE') order by w.id for update"
    )) {
      db.note(
        w.get("customer"),
        "Seats available for show #" +
          w.get("show_id") +
          " · reserve now while available"
      );
      db.run(
        "update waiting_list set status='NOTIFIED' where id=?",
        w.get("id")
      );
    }
  }
}
