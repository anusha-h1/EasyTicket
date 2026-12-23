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
class EventApi {

  final Catalog catalog;
  final Store db;

  @Value("${app.limit}")
  int limit;

  @GetMapping("/catalog")
  Object config() {
    return Map.of(
      "cities",
      db.rows("select distinct city from venues order by city"),
      "categories",
      db.rows("select * from categories"),
      "limit",
      limit,
      "offers",
      db.rows(
        "select * from coupons where active=1 and expires>utc_timestamp()"
      )
    );
  }

  @GetMapping({
    "/events",
    "/events/search",
    "/events/trending",
    "/events/upcoming",
    "/events/recommended",
  })
  Object list(
    @RequestParam Map<String, String> query,
    jakarta.servlet.http.HttpServletRequest r
  ) {
    var path = r.getRequestURI();
    return catalog.search(
      query,
      null,
      path.endsWith("recommended")
        ? "recommended"
        : path.endsWith("trending")
          ? "popularity"
          : query.getOrDefault("sort", "date")
    );
  }

  @GetMapping("/events/{id}")
  Object event(@PathVariable long id) {
    var list = catalog.search(Map.of(), id, "date");
    if (
      list.isEmpty()
    ) throw new org.springframework.web.server.ResponseStatusException(
      HttpStatus.NOT_FOUND,
      "Event unavailable"
    );
    return list.getFirst();
  }

  static final String SHOWS =
    "select s.*,v.name as venueName,v.address,e.title,e.city from shows s join venues v on v.id=s.venue join events e on e.id=s.event_id where e.status in ('ACTIVE','APPROVED') and s.status='ACTIVE' and s.starts>utc_timestamp()";

  @GetMapping("/events/{id}/shows")
  Object shows(@PathVariable long id) {
    return db.rows(SHOWS + " and e.id=? order by starts", id);
  }

  @GetMapping("/shows/{id}")
  Object show(@PathVariable long id) {
    return db.one(SHOWS + " and s.id=?", id);
  }

  @GetMapping("/shows/{id}/seats")
  Object seats(@PathVariable long id) {
    show(id);
    return db.rows(
      "select i.id,s.label,s.tier,i.price,i.status from show_seats i join seats s on s.id=i.seat where i.show_id=? order by s.id",
      id
    );
  }

  @GetMapping("/organizer/venues")
  Object venues() {
    return db.rows("select * from venues where owner=? or ?", user(), admin());
  }

  @PostMapping("/organizer/venues")
  Object venue(@RequestBody @Valid Catalog.Venue v) {
    return Map.of("id", catalog.venue(user(), v));
  }

  @GetMapping({ "/organizer/events", "/admin/events" })
  Object events() {
    return db.rows(
      "select * from events where owner=? or ? order by id desc",
      user(),
      admin()
    );
  }

  @PostMapping("/organizer/events")
  Object create(@Valid @RequestBody Catalog.Event e) {
    return Map.of("id", catalog.save(user(), null, e));
  }

  @PutMapping("/organizer/events/{id}")
  void edit(@PathVariable long id, @Valid @RequestBody Catalog.Event e) {
    catalog.save(user(), id, e);
  }

  @PostMapping("/organizer/events/{id}/shows")
  Object add(@PathVariable long id, @Valid @RequestBody Catalog.Show s) {
    return Map.of("id", catalog.schedule(id, s));
  }

  @GetMapping("/organizer/shows")
  Object overview() {
    return db.rows(
      "select s.*,e.title,v.name as venueName from shows s join events e on e.id=s.event_id join venues v on v.id=s.venue where e.owner=? or ? order by starts",
      user(),
      admin()
    );
  }

  @PostMapping("/organizer/events/{id}/submit")
  void submit(@PathVariable long id) {
    catalog.transition(id, "PENDING");
  }

  @PatchMapping("/admin/events/{id}/approve")
  void approve(@PathVariable long id) {
    catalog.transition(id, "APPROVED");
  }

  @PatchMapping("/admin/events/{id}/reject")
  void reject(@PathVariable long id) {
    catalog.transition(id, "REJECTED");
  }
}
