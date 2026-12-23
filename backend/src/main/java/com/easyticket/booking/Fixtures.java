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
  // The films are real. The showcases, venues, prices and availability are fictional.
  private record Film(String title, String language, int minutes, String synopsis) {}
  private static final List<Film> FILMS = List.of(
    new Film("Kantara", "Kannada", 150,
      "2022 · Rishab Shetty. In coastal Karnataka, a village faces a dispute over forest land that draws Shiva into the story of a sacred promise."),
    new Film("K.G.F: Chapter 2", "Kannada", 169,
      "2022 · Prashanth Neel. Rocky controls the Kolar Gold Fields, but rival powers and the government threaten his hold on the mines."),
    new Film("777 Charlie", "Kannada", 164,
      "2022 · Kiranraj K. A stray Labrador disrupts Dharma’s solitary routine and sets the unlikely pair on a journey towards the snow."),
    new Film("RRR", "Telugu", 184,
      "2022 · S. S. Rajamouli. Two men become friends in colonial India, unaware that their secret missions will put them on opposite sides."),
    new Film("3 Idiots", "Hindi", 170,
      "2009 · Rajkumar Hirani. Farhan and Raju set out to find Rancho, the friend who made them rethink success at engineering college."),
    new Film("Vikram", "Tamil", 173,
      "2022 · Lokesh Kanagaraj. An investigation into a string of killings leads Amar into a covert operation against a drug syndicate.")
  );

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
      null,
      "Bengaluru Derby",
      "Off Script",
      "Letters at Dusk",
      "Clay & Coffee",
      "Monsoon Ragas",
      "Echo Fields",
      "After Light",
      "Campus Beats",
      null,
      "Acoustic Nights",
      "The Long Run",
      "No Filter",
      "Paper Boats",
      "Studio Sunday",
      "Silk & Spice",
      "Pulse",
      "Colour Theory",
      "Open Stage",
      null,
      "Bassline",
      "Match Day",
      "Laugh Lines",
      "The Final Act",
      "Print Lab",
      "Folk Tales",
      "Sound Garden",
      "Perspectives",
      "Freshers Live",
      null,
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
    for (int n = 0; n < names.length + cities.length * FILMS.size(); n++) {
      if (n < names.length && names[n] == null) continue;
      int slot = n - names.length;
      int filmIndex = slot % FILMS.size();
      Film film = slot >= 0 ? FILMS.get(filmIndex) : null;
      int cityIndex = slot / FILMS.size();
      int h = film != null ? (cityIndex == 0 ? 2 : 6 + cityIndex)
        : n < 16 ? n % 7 : 7 + ((n - 16) % 6);
      String city = cities[Math.max(0, h - 6)];
      int k = film != null ? 1 : n > 9 && n % 10 == 1 ? 0 : n % 10;
      String art = "/art/" + (film == null ? n % 10 : 10 + filmIndex) + ".svg";
      int minutes = film == null ? 120 : film.minutes();
      long event = catalog.save(
        h == 12 ? second : owner,
        null,
        new Catalog.Event(
          film == null ? names[n] : film.title(),
          film != null ? film.synopsis() + " Demo screening only. Showtimes and prices are fictional." : List.of(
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
          film != null ? film.language() : n % 3 == 1 ? "Kannada" : "English",
          film == null ? "12+" : "Demo screening",
          minutes,
          art,
          art
        )
      );
      for (int t = 0; t < 2; t++) {
        // 09:00 and 13:00 IST leave room for the evening events at 17:00.
        Instant start = film != null
          ? LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(filmIndex + 2)
              .atTime(9 + t * 4, 0).atZone(ZoneId.of("Asia/Kolkata")).toInstant()
          : LocalDate.now(ZoneOffset.UTC)
          .plusDays(n + 3)
          .atTime(11 + t * 3, 30)
          .toInstant(ZoneOffset.UTC);
        long show = db.insert(
          "insert into shows(event_id,venue,starts,ends,opens,closes,status) values(?,?,?,?,?,?,'ACTIVE')",
          event,
          venues.get(h),
          start,
          start.plusSeconds(minutes * 60L),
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
