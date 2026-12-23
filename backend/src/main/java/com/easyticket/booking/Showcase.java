package com.easyticket.booking;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@Profile("showcase")
@RequiredArgsConstructor
class Showcase {
  private final Store db;
  private volatile boolean ready;

  @EventListener(ApplicationReadyEvent.class)
  public void started() {
    ready = true;
  }

  @GetMapping("/healthz")
  ResponseEntity<String> health() {
    if (!ready || db.count("select 1") != 1) {
      return ResponseEntity.status(503).body("Starting");
    }
    return ResponseEntity.ok("Ready");
  }

  // Explicit client routes prevent an unknown API path from returning HTML.
  @GetMapping({
    "/", "/explore", "/events/{id}", "/shows/{id}", "/login", "/register",
    "/forgot", "/reset", "/change", "/profile", "/notifications",
    "/staff", "/staff/**", "/wishlist", "/bookings", "/bookings/{id}",
    "/tickets/{id}", "/waiting", "/About", "/Contact", "/FAQ", "/Terms", "/Privacy"
  })
  String index() {
    return "forward:/index.html";
  }
}
