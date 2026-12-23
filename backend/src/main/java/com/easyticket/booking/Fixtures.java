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
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@Service
@RequiredArgsConstructor
class Fixtures implements CommandLineRunner {

  final Store db;
  final Accounts accounts;
  final Catalog catalog;
  final Sales sales;
  final Environment env;

  @Override
  @Transactional
  public void run(String... args) {
    for (String role : List.of("ADMIN", "CUSTOMER", "ORGANIZER"))
      db.run("insert ignore into roles(name) values(?)", role);
    if (
      !env.matchesProfiles("(dev | test | showcase) & !prod") ||
      db.count("select count(*) from users") > 0
    ) return;
    String password = env.matchesProfiles("showcase")
      ? "Showcase9-" + UUID.randomUUID()
      : env.getRequiredProperty("DEMO_PASSWORD");
    String[] cities = {
      "Bengaluru",
      "Hubballi",
      "Mysuru",
      "Hyderabad",
      "Mumbai",
      "Pune",
      "Chennai",
    };
    String[] halls = {
      "Orchid Arena",
      "The Copper Room",
      "Galaxy Cinema",
      "Lakeside Ground",
      "Rangamandira",
      "North Hall",
      "Heritage Theatre",
      "Amber Park",
      "Metro Screens",
      "Lotus Studio",
      "Harbour Hall",
      "Hilltop Club",
      "Marina Stage",
    };
    String[] names = {
      "Neon Horizon",
      "The Last Orbit",
      "Bengaluru Derby",
      "Off Script",
      "Letters at Dusk",
      "Clay & Coffee",
      "Monsoon Ragas",
      "Echo Fields",
      "After Light",
      "Campus Beats",
      "Chasing Dawn",
      "Acoustic Nights",
      "The Long Run",
      "No Filter",
      "Paper Boats",
      "Studio Sunday",
      "Silk & Spice",
      "Pulse",
      "Colour Theory",
      "Open Stage",
      "Night Train",
      "Bassline",
      "Match Day",
      "Laugh Lines",
      "The Final Act",
      "Print Lab",
      "Folk Tales",
      "Sound Garden",
      "Perspectives",
      "Freshers Live",
      "Sea of Stars",
      "Vinyl Sessions",
      "City Cup",
      "Mic Check",
      "Curtain Call",
      "Lens Walk",
      "Roots",
      "Wildflower",
      "Paper Cities",
      "Spring Fest",
    };
    var cats = new ArrayList<Long>();
    for (String c : List.of(
      "Concerts",
      "Movies",
      "Sports",
      "Comedy",
      "Theatre",
      "Workshops",
      "Cultural",
      "Festivals",
      "Exhibitions",
      "College"
    ))
      cats.add(db.insert("insert into categories(name) values(?)", c));
    long owner = accounts.create(
      "Orchid Live",
      "host@example.test",
      password,
      "ORGANIZER",
      cities[0]
    );
    long second = accounts.create(
      "Marina Live",
      "stage@example.test",
      password,
      "ORGANIZER",
      cities[6]
    );
    long fan = accounts.create(
      "Asha Rao",
      "fan@example.test",
      password,
      "CUSTOMER",
      cities[0]
    );
    accounts.create(
      "Ravi Kumar",
      "guest@example.test",
      password,
      "CUSTOMER",
      cities[0]
    );
    accounts.create(
      "Platform Admin",
      "admin@example.test",
      password,
      "ADMIN",
      cities[0]
    );
    var venues = new ArrayList<Long>();
    for (int n = 0; n < halls.length; n++) {
      int city = Math.max(0, n - 6);
      venues.add(
        catalog.venue(
          n == 12 ? second : owner,
          new Catalog.Venue(
            halls[n],
            12 + n + " Park Road",
            cities[city],
            city < 3
              ? "Karnataka"
              : city == 3
                ? "Telangana"
                : city == 6
                  ? "Tamil Nadu"
                  : "Maharashtra",
            "Indoor and outdoor performances",
            6,
            10,
            "A1"
          )
        )
      );
    }
    db.run(
      "insert into coupons(code,kind,amount,minimum,cap,expires,quota,first_only) values('EASY10','PERCENT',10,100,150,utc_timestamp()+interval 90 day,500,0),('WELCOME','FIXED',75,200,75,utc_timestamp()+interval 30 day,100,1)"
    );
    var now = Instant.now();
    for (int n = 0; n < names.length; n++) {
      int h = n < 16 ? n % 7 : 7 + ((n - 16) % 6);
      String city = cities[Math.max(0, h - 6)];
      int k = n < 10 ? n : n % 10 == 0 ? 1 : n % 10 == 1 ? 0 : n % 10;
      String art = "/art/" + (n % 10) + ".svg";
      long event = catalog.save(
        h == 12 ? second : owner,
        null,
        new Catalog.Event(
          names[n],
          List.of(
            "An electric night of live music, immersive lights and a full-band encore.",
            "A sweeping story of courage and discovery on the big screen.",
            "Experience the rivalry from the stands as two local favourites face off.",
            "Fresh stand-up sets and unscripted crowd work from local comics.",
            "A contemporary play about home, memory and second chances.",
            "Join a guided studio session. Materials and refreshments included.",
            "A celebration of local traditions through dance and live storytelling.",
            "An evening of independent artists across two stages.",
            "Explore new work by emerging artists in a curated gallery walk.",
            "A showcase of student bands, dance crews and original performances."
          ).get(k),
          cats.get(k),
          city,
          n % 3 == 1 ? "Kannada" : "English",
          "12+",
          120,
          art,
          art
        )
      );
      for (int t = 0; t < 2; t++) {
        Instant start = LocalDate.now(ZoneOffset.UTC)
          .plusDays(n + 3)
          .atTime(11 + t * 3, 30)
          .toInstant(ZoneOffset.UTC);
        long show = db.insert(
          "insert into shows(event_id,venue,starts,ends,opens,closes,status) values(?,?,?,?,?,?,'ACTIVE')",
          event,
          venues.get(h),
          start,
          start.plusSeconds(7200),
          now.minusSeconds(3600),
          start
        );
        int price = 199 + 100 * (n % 5);
        db.run(
          "insert into show_seats(show_id,seat,price,status) select ?,id,?+case tier when 'VIP' then 500 when 'PREMIUM' then 200 else 0 end,if(disabled,'DISABLED','AVAILABLE') from seats where venue=?",
          show,
          price,
          venues.get(h)
        );
        db.run("update events set status='APPROVED' where id=?", event);
        if (n < 3 && t == 1) {
          long seat = db.count(
            "select min(id) from show_seats where show_id=? and status='AVAILABLE'",
            show
          );
          long booking = sales.reserve(fan, show, List.of(seat));
          sales.verify(
            fan,
            booking,
            (String) sales.create(fan, booking, "UPI").get("txn"),
            true
          );
          db.run(
            "update shows set starts=utc_timestamp()-interval 3 day,ends=utc_timestamp()-interval 70 hour,opens=utc_timestamp()-interval 5 day,closes=utc_timestamp()-interval 3 day where id=?",
            show
          );
          db.run(
            "update tickets t join booking_seats i on t.item=i.id set t.status='USED' where i.booking=?",
            booking
          );
          db.run(
            "insert into reviews(customer,event_id,rating,comment) values(?,?,?,?)",
            fan,
            event,
            5 - (n % 2),
            "Great atmosphere and a smooth entry."
          );
        }
      }
    }
  }
}
