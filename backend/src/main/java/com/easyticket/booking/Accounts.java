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
import org.springframework.mail.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@Service
@RequiredArgsConstructor
class Accounts {

  final Store db;
  final BCryptPasswordEncoder bcrypt;
  final JwtEncoder encoder;
  final MailSender mail;

  @Value("${spring.mail.username}")
  String sender;

  String hash(String password) {
    require(
      password != null &&
        password.matches("(?=.*[A-Za-z])(?=.*[0-9]).{8,72}") &&
        password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72,
      "Use 8–72 characters including letters and numbers"
    );
    return bcrypt.encode(password);
  }

  @Transactional
  public long create(
    String name,
    String email,
    String password,
    String role,
    String city
  ) {
    long id = db.insert(
      "insert into users(name,email,password,role,city,interests) select ?,?,?,id,?,'' from roles where name=?",
      name,
      email.toLowerCase(Locale.ROOT),
      hash(password),
      city,
      role
    );
    if (role.equals("ORGANIZER")) db.run(
      "insert into organizers(owner,company) values(?,?)",
      id,
      name
    );
    db.note(id, "Welcome to EasyTicket!");
    return id;
  }

  @Transactional
  public Object login(String email, String password) {
    var rows = db.rows(
      "select u.*,r.name as roleName from users u join roles r on r.id=u.role where email=? and blocked=0",
      email
    );
    if (
      rows.isEmpty() ||
      !bcrypt.matches(password, (String) rows.getFirst().get("password"))
    ) throw new org.springframework.web.server.ResponseStatusException(
      HttpStatus.UNAUTHORIZED,
      "Invalid login"
    );
    var u = rows.getFirst();
    long id = num(u, "id");
    var claims = JwtClaimsSet.builder()
      .subject("" + id)
      .issuedAt(Instant.now())
      .expiresAt(Instant.now().plusSeconds(3600))
      .claim("role", u.get("roleName"))
      .claim("version", u.get("version"))
      .build();
    var header = JwsHeader.with(
      org.springframework.security.oauth2.jose.jws.MacAlgorithm.HS256
    ).build();
    db.audit(id, "LOGIN", "user", id);
    return Map.of(
      "token",
      encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue()
    );
  }

  String digest(String s) {
    try {
      return HexFormat.of().formatHex(
        java.security.MessageDigest.getInstance("SHA-256").digest(
          s.getBytes(java.nio.charset.StandardCharsets.UTF_8)
        )
      );
    } catch (java.security.NoSuchAlgorithmException ex) {
      throw new IllegalStateException(ex);
    }
  }

  @org.springframework.scheduling.annotation.Async
  public void forgot(String email) {
    if (sender.isBlank()) return;
    String token = UUID.randomUUID().toString();
    if (
      db.run(
        "insert into reset_tokens(customer,digest,expires) select id,?,utc_timestamp()+interval 15 minute from users where email=? and blocked=0",
        digest(token),
        email
      ) == 1
    ) {
      var message = new SimpleMailMessage();
      message.setFrom(sender);
      message.setTo(email);
      message.setSubject("EasyTicket password reset");
      message.setText("Enter this single-use code within 15 minutes: " + token);
      try {
        mail.send(message);
      } catch (MailException ex) {
        db.run("delete from reset_tokens where digest=?", digest(token));
      }
    }
  }

  @Transactional
  public void change(long id, String password) {
    db.run(
      "update users set password=?,version=version+1 where id=?",
      hash(password),
      id
    );
    db.run("delete from reset_tokens where customer=?", id);
  }

  @Transactional
  public void reset(String token, String password) {
    var row = db.one(
      "select customer from reset_tokens where digest=? and expires>utc_timestamp() for update",
      digest(token)
    );
    change(num(row, "customer"), password);
  }
}
