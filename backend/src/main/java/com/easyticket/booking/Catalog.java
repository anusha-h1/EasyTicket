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
class Catalog {

  final Store db;
  static final String LIST = """
  select e.*,c.name as genre,v.name as venueName,v.address,s.starts,s.id as showId,
  (select min(price) from show_seats where show_id=s.id) as price,
  (select max(price) from show_seats where show_id=s.id) as highest,
  coalesce((select round(avg(rating),1) from reviews where event_id=e.id),0) as rating,
  (select count(*) from bookings b join shows sh on sh.id=b.show_id where sh.event_id=e.id and b.status='CONFIRMED') as sales
  from events e join categories c on c.id=e.category
  join shows s on s.event_id=e.id join venues v on v.id=s.venue
  where e.status in ('APPROVED','ACTIVE') and s.status='ACTIVE' and s.starts>utc_timestamp()
  """;

  List<Map<String, Object>> search(
    Map<String, String> query,
    Long id,
    String sort
  ) {
    var args = new ArrayList<Object>();
    var sql = new StringBuilder(LIST);
    if (id != null) {
      sql.append(" and e.id=?");
      args.add(id);
    }
    for (String key : List.of(
      "city",
      "language",
      "category",
      "date",
      "q",
      "min",
      "max"
    )) {
      String val = query.getOrDefault(key, "").trim();
      if (val.isBlank()) continue;
      sql.append(" and ").append(
        switch (key) {
          case "q" -> "e.title like concat('%',?,'%')";
          case "category" -> "c.name=?";
          case "date" -> "date(s.starts+interval 330 minute)=?";
          case "min" -> "exists(select 1 from show_seats where show_id=s.id and price>=?)";
          case "max" -> "exists(select 1 from show_seats where show_id=s.id and price<=?)";
          default -> "e." + key + "=?";
        }
      );
      args.add(val);
    }
    if (query.containsKey("rating")) {
      sql.append(" having rating>=?");
      args.add(query.get("rating"));
    }
    String order = switch (sort) {
      case "price" -> "price";
      case "rating" -> "rating desc";
      case "popularity" -> "sales desc";
      case "recommended" -> "score desc,sales desc";
      default -> "starts";
    };
    String score = "0";
    if (user() != null && sort.equals("recommended")) {
      score = """
      (select (u.city=t.city)*2+(locate(t.genre,u.interests)>0)*4 from users u where id=?)
      + (t.category in (select category from events where id in
        (select event_id from wishlist where customer=? union select event_id from recently_viewed where customer=?
        union select s.event_id from shows s join bookings b on b.show_id=s.id where b.customer=? and b.status='CONFIRMED')))*3
      """;
      args.addAll(0, Collections.nCopies(4, user()));
    }
    args.add(
      Math.clamp(Integer.parseInt(query.getOrDefault("size", "24")), 1, 100)
    );
    args.add(
      Math.max(0, Integer.parseInt(query.getOrDefault("page", "0"))) *
        (long) (int) args.getLast()
    );
    return db.rows(
      "select t.*," +
        score +
        " as score from (select base.*,row_number() over(partition by id order by starts,showId) as positionNo from (" +
        sql +
        ") base) t where positionNo=1 order by " +
        order +
        ",starts,id limit ? offset ?",
      args.toArray()
    );
  }

  Map<String, Object> owned(long id) {
    var e = db.one("select * from events where id=? for update", id);
    allow(admin() || num(e, "owner") == user());
    return e;
  }

  record Venue(
    @NotBlank String name,
    @NotBlank String address,
    @NotBlank String city,
    @NotBlank String state,
    String description,
    @Min(1) @Max(26) int rows,
    @Min(1) @Max(50) int columns,
    String disabled
  ) {}

  @Transactional
  public long venue(long owner, Venue v) {
    long id = db.insert(
      "insert into venues(owner,name,address,city,state,capacity,description) values(?,?,?,?,?,?,?)",
      owner,
      v.name,
      v.address,
      v.city,
      v.state,
      v.rows * v.columns,
      Objects.toString(v.description, "")
    );
    var disabled = Arrays.asList(
      Objects.toString(v.disabled, "").toUpperCase().split("[, ]+")
    );
    for (int r = 0; r < v.rows; r++) for (int n = 1; n <= v.columns; n++) {
      String label = "" + (char) ('A' + r) + n;
      db.run(
        "insert into seats(venue,label,tier,disabled) values(?,?,?,?)",
        id,
        label,
        r == v.rows - 1 ? "VIP" : r >= v.rows / 2 ? "PREMIUM" : "REGULAR",
        disabled.contains(label)
      );
    }
    return id;
  }

  record Event(
    @NotBlank String title,
    @NotBlank String description,
    long category,
    @NotBlank String city,
    @NotBlank String language,
    @NotBlank String age,
    @Min(10) @Max(720) int duration,
    String poster,
    String banner
  ) {}

  String image(String value) {
    if (value == null || value.isBlank()) return "/art/1.svg";
    if (value.matches("/art/[0-9]+[.]svg")) return value;
    require(
      value.length() < 1400000 &&
        (value.startsWith("data:image/jpeg;base64,/9j/") ||
          value.startsWith("data:image/png;base64,iVBORw0KGgo")),
      "Choose a PNG or JPEG under 1 MB"
    );
    try (
      var input = javax.imageio.ImageIO.createImageInputStream(
        new java.io.ByteArrayInputStream(
          Base64.getDecoder().decode(value.substring(value.indexOf(',') + 1))
        )
      )
    ) {
      var reader = javax.imageio.ImageIO.getImageReaders(input).next();
      try {
        reader.setInput(input);
        require(
          reader.getWidth(0) <= 4096 && reader.getHeight(0) <= 4096,
          "Image too large"
        );
      } finally {
        reader.dispose();
      }
    } catch (Exception ex) {
      throw new IllegalArgumentException();
    }
    return value;
  }

  @Transactional
  public long save(long owner, Long id, Event e) {
    String poster = image(e.poster),
      banner =
        e.banner == null || e.banner.isBlank() ? poster : image(e.banner);
    if (id == null) id = db.insert(
      "insert into events(owner,title,description,category,city,language,age,duration,poster,banner,status) values(?,?,?,?,?,?,?,?,?,?,'DRAFT')",
      owner,
      e.title,
      e.description,
      e.category,
      e.city,
      e.language,
      e.age,
      e.duration,
      poster,
      banner
    );
    else {
      var old = owned(id);
      check(
        List.of("DRAFT", "REJECTED").contains(old.get("status")),
        "Only drafts or rejected events can be edited"
      );
      if (
        db.count("select count(*) from shows where event_id=?", id) > 0
      ) require(
        old.get("city").equals(e.city) && num(old, "duration") == e.duration,
        "Keep scheduled city and duration"
      );
      db.run(
        "update events set title=?,description=?,category=?,city=?,language=?,age=?,duration=?,poster=?,banner=?,status='DRAFT' where id=?",
        e.title,
        e.description,
        e.category,
        e.city,
        e.language,
        e.age,
        e.duration,
        poster,
        banner,
        id
      );
    }
    db.audit(owner, "SAVE", "event", id);
    return id;
  }

  record Show(
    long venue,
    @NotNull Instant starts,
    @NotNull Instant opens,
    @NotNull Instant closes,
    @NotNull @Positive BigDecimal regular,
    @NotNull @Positive BigDecimal premium,
    @NotNull @Positive BigDecimal vip
  ) {}

  @Transactional
  public long schedule(long id, Show s) {
    var e = owned(id);
    check(
      Set.of("DRAFT", "REJECTED").contains(e.get("status")),
      "Schedule before submission"
    );
    var v = db.one("select * from venues where id=? for update", s.venue);
    allow(admin() || num(v, "owner") == user());
    require(
      e.get("city").equals(v.get("city")) &&
        s.opens.isBefore(s.closes) &&
        !s.closes.isAfter(s.starts) &&
        s.closes.isAfter(Instant.now()),
      "Check venue city and timing"
    );
    var end = s.starts.plusSeconds(num(e, "duration") * 60);
    check(
      db.count(
        "select count(*) from shows where venue=? and starts<? and ends>? and status='ACTIVE'",
        s.venue,
        end,
        s.starts
      ) == 0,
      "Venue already in use"
    );
    long show = db.insert(
      "insert into shows(event_id,venue,starts,ends,opens,closes,status) values(?,?,?,?,?,?,'ACTIVE')",
      id,
      s.venue,
      s.starts,
      end,
      s.opens,
      s.closes
    );
    db.run(
      "insert into show_seats(show_id,seat,price,status) select ?,id,case tier when 'VIP' then ? when 'PREMIUM' then ? else ? end,if(disabled,'DISABLED','AVAILABLE') from seats where venue=?",
      show,
      s.vip,
      s.premium,
      s.regular,
      s.venue
    );
    return show;
  }

  @Transactional
  public void transition(long id, String status) {
    var e = owned(id);
    if (status.equals("PENDING")) check(
      Set.of("DRAFT", "REJECTED").contains(e.get("status")) &&
        db.count(
          "select count(*) from shows where event_id=? and status='ACTIVE' and closes>utc_timestamp()",
          id
        ) > 0,
      "Schedule a future show first"
    );
    else {
      allow(admin());
      check(e.get("status").equals("PENDING"), "Already reviewed");
    }
    db.run("update events set status=? where id=?", status, id);
    db.audit(user(), status, "event", id);
    db.note(e.get("owner"), "Event #" + id + " · " + status);
  }
}
