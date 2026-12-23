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
class AuthApi {

  final Accounts accounts;
  final Store db;
  final Members members;

  record AccountView(
    Long id,
    String name,
    String email,
    String city,
    String interests,
    String role,
    String company
  ) {}

  record Registration(
    @NotBlank @Size(max = 90) String name,
    @Email @NotBlank String email,
    @NotBlank String password,
    @NotNull @Pattern(regexp = "CUSTOMER|ORGANIZER") String role,
    @NotBlank String city
  ) {}

  record Login(@Email @NotBlank String email, @NotBlank String password) {}

  record Profile(
    @NotBlank String name,
    @NotBlank String city,
    @NotNull String interests
  ) {}

  record Password(@NotBlank String token, @NotBlank String password) {}

  record EmailRequest(@NotBlank @Email String email) {}

  private final Map<String, Integer> attempts = new HashMap<>();
  private long minute;

  @ModelAttribute
  synchronized void limit(jakarta.servlet.http.HttpServletRequest request) {
    long now = System.currentTimeMillis() / 60000;
    if (now != minute) {
      minute = now;
      attempts.clear();
    }
    if (
      request.getRequestURI().startsWith("/api/auth/") &&
      attempts.merge(request.getRemoteAddr(), 1, Integer::sum) > 40
    ) throw new org.springframework.web.server.ResponseStatusException(
      HttpStatus.TOO_MANY_REQUESTS,
      "Please retry in a minute"
    );
  }

  @PostMapping("/auth/register")
  @ResponseStatus(HttpStatus.CREATED)
  Object register(@Valid @RequestBody Registration r) {
    return Map.of(
      "id",
      accounts.create(r.name, r.email, r.password, r.role, r.city)
    );
  }

  @PostMapping("/auth/login")
  Object login(@Valid @RequestBody Login r) {
    return accounts.login(r.email, r.password);
  }

  @PostMapping("/auth/forgot-password")
  Object forgot(@Valid @RequestBody EmailRequest r) {
    if (
      accounts.sender.isBlank()
    ) throw new org.springframework.web.server.ResponseStatusException(
      HttpStatus.SERVICE_UNAVAILABLE,
      "Configure SMTP to send reset codes"
    );
    accounts.forgot(r.email);
    return Map.of("message", "If registered, check your email");
  }

  @PostMapping("/auth/reset-password")
  void reset(@Valid @RequestBody Password r) {
    accounts.reset(r.token, r.password);
  }

  @PutMapping("/users/change-password")
  @Transactional
  void password(@Valid @RequestBody Password r) {
    allow(
      accounts.bcrypt.matches(
        r.token,
        (String) db
          .one("select password from users where id=? for update", user())
          .get("password")
      )
    );
    accounts.change(user(), r.password);
  }

  @PostMapping("/users/logout")
  void logout() {
    db.run("update users set version=version+1 where id=?", user());
  }

  @GetMapping("/users/profile")
  Object profile() {
    var m = members.findById(user()).orElseThrow();
    return new AccountView(
      m.id,
      m.name,
      m.email,
      m.city,
      m.interests,
      m.role.name,
      m.organizer == null ? null : m.organizer.company
    );
  }

  @PutMapping("/users/profile")
  @Transactional
  void profile(@Valid @RequestBody Profile p) {
    db.run(
      "update users set name=?,city=?,interests=? where id=?",
      p.name,
      p.city,
      p.interests,
      user()
    );
    db.run("update organizers set company=? where owner=?", p.name, user());
  }
}
