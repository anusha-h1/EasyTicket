package com.easyticket.booking;

import static com.easyticket.booking.Security.*;
import static com.easyticket.booking.Store.*;

import com.google.zxing.*;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.io.*;
import java.math.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.*;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@Service
@RequiredArgsConstructor
class Passes {

  final Store db;
  static final String SQL = """
  select t.id,t.token,t.status,b.id as booking,b.customer,b.status as bookingStatus,u.name,e.title,e.owner,e.poster,
  v.name as venueName,v.address,e.city,s.starts,s.ends,st.label,st.tier,bs.price
  from tickets t join booking_seats bs on bs.id=t.item join bookings b on b.id=bs.booking
  join users u on u.id=b.customer join shows s on s.id=b.show_id join events e on e.id=s.event_id
  join venues v on v.id=s.venue join show_seats i on i.id=bs.inventory join seats st on st.id=i.seat
  """;

  Map<String, Object> ticket(long id) throws Exception {
    var t = db.one(SQL + " where t.id=? and b.customer=?", id, user());
    var buf = new ByteArrayOutputStream();
    MatrixToImageWriter.writeToStream(
      new MultiFormatWriter().encode(
        t.remove("token").toString(),
        BarcodeFormat.QR_CODE,
        300,
        300
      ),
      "PNG",
      buf
    );
    t.put("qr", Base64.getEncoder().encodeToString(buf.toByteArray()));
    return t;
  }

  @Transactional
  public Object verify(String code, boolean confirm) {
    boolean manual = code.matches("[0-9]{1,18}");
    var t = db.one(SQL + (manual ? " where t.id=?" : " where t.token=?"), code);
    allow(num(t, "owner") == user() || admin());
    t.remove("token");
    t.remove("poster");
    check(
      "VALID".equals(t.get("status")) &&
        "CONFIRMED".equals(t.get("bookingStatus")),
      "Ticket used or cancelled"
    );
    if (confirm) {
      var ends = (LocalDateTime) t.get("ends");
      check(ends.isAfter(LocalDateTime.now(ZoneOffset.UTC)), "Show has ended");
      check(
        db.run(
          "update tickets set status='USED' where id=? and status='VALID'",
          t.get("id")
        ) == 1,
        "Already checked in"
      );
      t.put("status", "USED");
      db.audit(user(), "CHECK_IN", "ticket", num(t, "id"));
    }
    return t;
  }

  byte[] pdf(long id) throws Exception {
    var t = ticket(id);
    try (var doc = new PDDocument(); var out = new ByteArrayOutputStream()) {
      var page = new PDPage();
      doc.addPage(page);
      try (var c = new PDPageContentStream(doc, page)) {
        c.setNonStrokingColor(new java.awt.Color(72, 43, 173));
        c.addRect(32, 600, 548, 140);
        c.fill();
        c.setNonStrokingColor(java.awt.Color.WHITE);
        line(c, 686, 26, "EasyTicket     /     E-TICKET " + id);
        line(c, 638, 18, t.get("title").toString());
        c.setNonStrokingColor(java.awt.Color.DARK_GRAY);
        int y = 552;
        for (String key : List.of(
          "booking",
          "name",
          "venueName",
          "address",
          "city",
          "starts",
          "label",
          "tier",
          "price",
          "bookingStatus",
          "status"
        )) {
          Object value = t.get(key);
          if (key.equals("starts")) value = ((LocalDateTime) value)
            .atOffset(ZoneOffset.UTC)
            .atZoneSameInstant(ZoneId.of("Asia/Kolkata"))
            .format(
              java.time.format.DateTimeFormatter.ofPattern(
                "dd MMM yyyy, HH:mm 'IST'",
                Locale.ENGLISH
              )
            );
          line(c, y, 12, key.toUpperCase(Locale.ROOT) + "    " + value);
          y -= 29;
        }
        c.drawImage(
          PDImageXObject.createFromByteArray(
            doc,
            Base64.getDecoder().decode((String) t.get("qr")),
            "qr"
          ),
          365,
          48,
          194,
          194
        );
        String poster = t.get("poster").toString();
        if (poster.startsWith("data:image/")) c.drawImage(
          PDImageXObject.createFromByteArray(
            doc,
            Base64.getDecoder().decode(poster.split(",")[1]),
            "poster"
          ),
          55,
          48,
          145,
          185
        );
        else {
          try (
            var asset = getClass().getResourceAsStream(
              poster.replace(".svg", ".png")
            )
          ) {
            if (asset != null) c.drawImage(
              PDImageXObject.createFromByteArray(
                doc,
                asset.readAllBytes(),
                "poster"
              ),
              55,
              48,
              135,
              185
            );
            else line(c, 150, 16, "Your tickets, made simple.");
          }
        }
      }
      doc.save(out);
      return out.toByteArray();
    }
  }

  void line(
    PDPageContentStream c,
    int y,
    int size,
    String text
  ) throws IOException {
    c.beginText();
    c.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD), size);
    c.newLineAtOffset(56, y);
    c.showText(
      text
        .substring(0, Math.min(text.length(), 850 / size))
        .replaceAll("[^ -~]", "?")
    );
    c.endText();
  }
}

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/tickets")
class TicketApi {

  final Passes passes;

  record Scan(@NotBlank String code, boolean confirm) {}

  @GetMapping("/{id}")
  Object get(@PathVariable long id) throws Exception {
    return passes.ticket(id);
  }

  @GetMapping(value = "/{id}/download", produces = "application/pdf")
  byte[] pdf(@PathVariable long id) throws Exception {
    return passes.pdf(id);
  }

  @PostMapping("/verify")
  Object verify(@Valid @RequestBody Scan s) {
    return passes.verify(s.code, s.confirm);
  }
}
