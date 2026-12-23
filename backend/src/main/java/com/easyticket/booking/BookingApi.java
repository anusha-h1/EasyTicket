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
@RequestMapping("/api")
@RequiredArgsConstructor
class BookingApi {

  final Sales sales;
  final Store db;

  record Selection(long showId, @NotEmpty List<@NotNull Long> seats) {}

  record Cancel(long bookingId, @Size(max = 120) String reason) {}

  record Coupon(long bookingId, @NotNull String code) {}

  record Payment(
    long bookingId,
    @NotNull
    @Pattern(regexp = "UPI|Credit card|Debit card|Net banking")
    String method
  ) {}

  record Result(
    long bookingId,
    @NotBlank String txn,
    @NotNull Boolean success
  ) {}

  @PostMapping({ "/seats/reserve", "/bookings" })
  @ResponseStatus(HttpStatus.CREATED)
  Object reserve(@Valid @RequestBody Selection s) {
    return Map.of("id", sales.reserve(user(), s.showId, s.seats));
  }

  @PostMapping("/seats/release")
  void release(@Valid @RequestBody Cancel c) {
    sales.cancel(user(), c.bookingId, "Checkout cancelled", true);
  }

  @PostMapping("/bookings/{id}/cancel")
  void cancel(@PathVariable long id, @Valid @RequestBody Cancel c) {
    sales.cancel(
      user(),
      id,
      Objects.toString(c.reason, "Customer request"),
      false
    );
  }

  @DeleteMapping("/organizer/events/{id}")
  void cancelEvent(@PathVariable long id) {
    sales.cancelEvent(id);
  }

  @PostMapping("/coupons/validate")
  Object coupon(@Valid @RequestBody Coupon c) {
    return sales.coupon(user(), c.bookingId, c.code);
  }

  @PostMapping("/payments/create")
  Object create(@Valid @RequestBody Payment p) {
    return sales.create(user(), p.bookingId, p.method);
  }

  @PostMapping("/payments/verify")
  Object verify(@Valid @RequestBody Result r) {
    return sales.verify(user(), r.bookingId, r.txn, r.success);
  }

  @GetMapping("/payments/{id}")
  Object payment(@PathVariable long id) {
    return db.one(
      "select p.* from payments p join bookings b on b.id=p.booking where p.id=? and b.customer=?",
      id,
      user()
    );
  }

  static final String BASE = """
  select b.*,e.title,e.id as eventId,e.city,v.name as venueName,v.address,s.starts,
  greatest(0,timestampdiff(second,utc_timestamp(),b.expires)) as secondsLeft,
  p.status as paymentStatus,p.method,r.status as refundStatus,r.amount as refundAmount,
  (select group_concat(st.label order by st.id) from booking_seats bs join show_seats i on i.id=bs.inventory join seats st on st.id=i.seat where bs.booking=b.id) as labels
  from bookings b join shows s on s.id=b.show_id join events e on e.id=s.event_id join venues v on v.id=s.venue
  left join payments p on p.booking=b.id left join refunds r on r.payment=p.id
  """;

  @GetMapping("/bookings/my-bookings")
  Object history() {
    return db.rows(BASE + " where b.customer=? order by b.id desc", user());
  }

  @GetMapping("/bookings/{id}")
  Object detail(@PathVariable long id) {
    var b = db.one(BASE + " where b.customer=? and b.id=?", user(), id);
    b.put(
      "items",
      db.rows(
        "select st.label,st.tier,bs.price,t.id as ticket,t.status from booking_seats bs join show_seats i on i.id=bs.inventory join seats st on st.id=i.seat left join tickets t on t.item=bs.id where bs.booking=?",
        id
      )
    );
    return b;
  }
}
