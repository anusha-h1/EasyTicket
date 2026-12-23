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
class Community {

  final Store db;
  final Sales sales;

  @GetMapping("/notifications")
  Object notes() {
    return db.rows(
      "select * from notifications where recipient=? order by id desc",
      user()
    );
  }

  @PatchMapping("/notifications/{id}/read")
  void read(@PathVariable long id) {
    db.run(
      "update notifications set seen=1 where recipient=? and id=?",
      user(),
      id
    );
  }

  @PatchMapping("/notifications/read-all")
  void all() {
    db.run("update notifications set seen=1 where recipient=?", user());
  }

  @PostMapping("/wishlist/{id}")
  void save(@PathVariable long id) {
    db.run("insert into wishlist(customer,event_id) values(?,?)", user(), id);
  }

  @DeleteMapping("/wishlist/{id}")
  void remove(@PathVariable long id) {
    db.run("delete from wishlist where customer=? and event_id=?", user(), id);
  }

  static final String SAVED =
    "select e.id,e.title,e.poster,e.city,c.name as genre,e.status from events e join categories c on c.id=e.category ";

  @GetMapping("/wishlist")
  Object wishlist() {
    return db.rows(
      SAVED +
        "join wishlist w on w.event_id=e.id where w.customer=? order by w.id desc",
      user()
    );
  }

  @PostMapping("/recent/{id}")
  void view(@PathVariable long id) {
    db.run(
      "insert into recently_viewed(customer,event_id) values(?,?) on duplicate key update created=current_timestamp",
      user(),
      id
    );
  }

  @GetMapping("/recent")
  Object recent() {
    return db.rows(
      SAVED +
        "join recently_viewed w on w.event_id=e.id where w.customer=? and e.status in ('APPROVED','ACTIVE') order by w.created desc limit 8",
      user()
    );
  }

  record Review(
    long eventId,
    @Min(1) @Max(5) int rating,
    @NotBlank @Size(max = 1000) String comment
  ) {}

  @PostMapping("/reviews")
  void review(@Valid @RequestBody Review r) {
    allow(
      db.count(
        "select count(*) from tickets t join booking_seats bs on t.item=bs.id join bookings b on bs.booking=b.id join shows s on b.show_id=s.id where b.customer=? and s.event_id=? and t.status='USED' and s.ends<utc_timestamp()",
        user(),
        r.eventId
      ) > 0
    );
    db.run(
      "insert into reviews(customer,event_id,rating,comment) values(?,?,?,?)",
      user(),
      r.eventId,
      r.rating,
      r.comment
    );
  }

  @GetMapping("/events/{id}/reviews")
  Object reviews(@PathVariable long id) {
    return db.rows(
      "select r.*,u.name from reviews r join users u on u.id=r.customer where event_id=? order by r.id desc",
      id
    );
  }

  @PutMapping("/reviews/{id}")
  void update(@PathVariable long id, @Valid @RequestBody Review r) {
    allow(
      db.run(
        "update reviews set rating=?,comment=? where customer=? and id=?",
        r.rating,
        r.comment,
        user(),
        id
      ) == 1
    );
  }

  @DeleteMapping({ "/reviews/{id}", "/admin/reviews/{id}" })
  void delete(@PathVariable long id) {
    allow(
      db.run(
        "delete from reviews where id=? and (customer=? or ?)",
        id,
        user(),
        admin()
      ) == 1
    );
  }

  record Wait(long showId, @Min(1) int quantity) {}

  @PostMapping("/waiting-list")
  @Transactional
  void join(@Valid @RequestBody Wait w) {
    sales.lock(w.showId);
    require(w.quantity <= sales.limit, "Quantity over limit");
    check(
      db.count(
        EventApi.SHOWS.replace(
          "s.*,v.name as venueName,v.address,e.title,e.city",
          "count(*)"
        ) + " and s.id=? and s.closes>utc_timestamp()",
        w.showId
      ) == 1 &&
        db.count(
          "select count(*) from show_seats where show_id=? and status='AVAILABLE'",
          w.showId
        ) == 0,
      "Only open sold-out shows have a waiting list"
    );
    db.run(
      "insert into waiting_list(customer,show_id,quantity,status) values(?,?,?,'WAITING')",
      user(),
      w.showId,
      w.quantity
    );
  }

  @GetMapping("/waiting-list/my-entries")
  Object entries() {
    return db.rows(
      "select w.*,e.title,s.starts from waiting_list w join shows s on s.id=w.show_id join events e on e.id=s.event_id where w.customer=?",
      user()
    );
  }

  @DeleteMapping("/waiting-list/{id}")
  void leave(@PathVariable long id) {
    db.run("delete from waiting_list where customer=? and id=?", user(), id);
  }
}
