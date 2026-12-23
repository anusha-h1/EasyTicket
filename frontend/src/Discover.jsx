import React, { useEffect, useState } from "react";
import {
  Link,
  useParams,
  useNavigate,
  useSearchParams,
} from "react-router-dom";
import {
  ArrowRight,
  Heart,
  ChevronLeft,
  ChevronRight,
  Star,
  MapPin,
  CalendarDays,
  Ticket,
  Music,
  Clapperboard,
  Trophy,
  Mic,
  Drama,
  Palette,
  PartyPopper,
  Camera,
  GraduationCap,
} from "lucide-react";
import {
  useApp,
  api,
  notify,
  useData,
  Load,
  price,
  date,
  Form,
  Field,
  Empty,
  Action,
} from "./shared";

const icons = [
  Music,
  Clapperboard,
  Trophy,
  Mic,
  Drama,
  Palette,
  PartyPopper,
  Music,
  Camera,
  GraduationCap,
];
const cityQuery = (city) =>
  city === "All cities" ? "" : "city=" + encodeURIComponent(city);
function HeartButton({ item, saved, reload }) {
  const { me } = useApp(),
    nav = useNavigate();
  if (me && me.role !== "CUSTOMER") return null;
  return (
    <Action
      className="heart icon"
      aria-label={saved ? "Remove from wishlist" : "Save to wishlist"}
      run={async () => {
        if (!me)
          return nav("/login", { state: { back: "/events/" + item.id } });
        await api("wishlist/" + item.id, saved ? "DELETE" : "POST");
        reload();
        notify(saved ? "Removed" : "Saved to wishlist");
      }}
    >
      <Heart size={18} fill={saved ? "#e84472" : "none"} />
    </Action>
  );
}
function Card({ item: e, wish }) {
  return (
    <article className="card">
      <Link to={"/events/" + e.id}>
        <div className="poster">
          <img src={e.poster} alt="" loading="lazy" />
          <strong>{e.title}</strong>
          {e.rating > 0 && (
            <span className="rating">
              <Star size={13} fill="gold" color="gold" /> {e.rating}
            </span>
          )}
        </div>
        <small>
          {e.genre === "Movies" && e.language ? e.language : e.genre} · {e.city}
        </small>
        <h3>{e.title}</h3>
        {e.starts && (
          <>
            <p>{date(e.starts)}</p>
            <b>{price(e.price)} onwards</b>
          </>
        )}
      </Link>
      <HeartButton
        item={e}
        saved={wish.data?.some((x) => x.id === e.id)}
        reload={wish.reload}
      />
    </article>
  );
}
function Grid({ items, wish }) {
  return items.length ? (
    <div className="grid">
      {items.map((e) => (
        <Card key={e.id} item={e} wish={wish} />
      ))}
    </div>
  ) : (
    <Empty>No events found. Try a different city or filter.</Empty>
  );
}
function Hero({ items }) {
  const [index, set] = useState(0),
    [pause, stop] = useState(false);
  const slides = items.slice(0, 5),
    e = slides[index % slides.length];
  useEffect(() => {
    if (pause || matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    const timer = setInterval(() => set((i) => i + 1), 7000);
    return () => clearInterval(timer);
  }, [pause]);
  if (!e) return null;
  return (
    <section
      className="hero"
      onMouseEnter={() => stop(true)}
      onMouseLeave={() => stop(false)}
      onFocus={() => stop(true)}
    >
      <img className="back" src={e.banner} alt="" />
      <img className="featured" src={e.banner} alt="" />
      <div className="heroText">
        <small>✦ &nbsp; FEATURED &nbsp; / &nbsp; {e.genre.toUpperCase()}</small>
        <h1>{e.title}</h1>
        <p>
          <CalendarDays size={17} /> {date(e.starts)}
        </p>
        <p>
          <MapPin size={17} /> {e.venueName}, {e.city}
        </p>
        <Link className="btn" to={"/events/" + e.id}>
          Book tickets <ArrowRight size={18} />
        </Link>
      </div>
      <div className="controls row">
        <button
          aria-label="Previous"
          onClick={() => set(index + slides.length - 1)}
        >
          <ChevronLeft />
        </button>
        {slides.map((x, i) => (
          <button
            aria-label={x.title}
            key={x.id}
            className={"dot " + (e === x ? "current" : "")}
            onClick={() => set(i)}
          />
        ))}
        <button aria-label="Next" onClick={() => set(index + 1)}>
          <ChevronRight />
        </button>
      </div>
    </section>
  );
}
function useWish() {
  const { me } = useApp();
  return useData(me?.role === "CUSTOMER" ? "wishlist" : null);
}
export function Home() {
  const { city, me, config } = useApp(),
    wish = useWish(),
    recent = useData(me?.role === "CUSTOMER" ? "recent" : null);
  const events = useData("events/recommended?size=100&" + cityQuery(city));
  return (
    <>
      <Load state={events}>
        {(items) => (
          <>
            <Hero items={items} />
            <div className="pills">
              {config.categories?.map((c, i) => {
                const Icon = icons[i] || Ticket;
                return (
                  <Link
                    key={c.id}
                    to={"/explore?category=" + encodeURIComponent(c.name)}
                  >
                    <Icon size={18} />
                    {c.name}
                  </Link>
                );
              })}
            </div>
            {[
              "Recommended for you",
              "Movies",
              "Concerts",
              "Sports",
              "Comedy",
              "Recently viewed",
            ].map((title, i) => {
              let list =
                i === 0
                  ? items.slice(0, 5)
                  : i === 5
                    ? recent.data
                    : items
                        .filter((x) => x.genre === title)
                        .sort((a, b) => b.sales - a.sales)
                        .slice(0, 5);
              return i && !list?.length ? null : (
                <section key={title}>
                  <div className="row">
                    <h2>
                      {
                        [
                          "Recommended for you",
                          "Movies on the big screen",
                          "Upcoming concerts",
                          "Popular sports",
                          "Comedy shows",
                          "Recently viewed",
                        ][i]
                      }
                    </h2>
                    <Link
                      className="more"
                      to={"/explore" + (i && i < 5 ? "?category=" + title : "")}
                    >
                      See all <ArrowRight size={16} />
                    </Link>
                  </div>
                  <Grid items={list} wish={wish} />
                </section>
              );
            })}
          </>
        )}
      </Load>
      <h2>Special offers</h2>
      <div className="row">
        {config.offers?.map((o) => (
          <div className="offer" key={o.id}>
            <strong>{o.code}</strong> ·{" "}
            {o.kind === "PERCENT" ? o.amount + "%" : price(o.amount)} off up to{" "}
            {price(o.cap)} on {price(o.minimum)}+{" "}
            {o.first_only ? " · First booking only" : ""}
            <p>Until {date(o.expires)}</p>
          </div>
        ))}
      </div>
    </>
  );
}
export function Explore() {
  let [query, set] = useSearchParams(),
    { city, config } = useApp(),
    wish = useWish();
  const state = useData(
      "events/search?size=10&" + cityQuery(city) + "&" + query,
    ),
    page = Number(query.get("page") || 0);
  function move(n) {
    let q = new URLSearchParams(query);
    q.set("page", n);
    set(q);
  }
  return (
    <>
      <div className="row">
        <h1>Explore {city === "All cities" ? "events" : city}</h1>
        <Link to="/explore">Clear filters</Link>
      </div>
      <Form
        key={query.toString()}
        className="filters"
        label="Search"
        submit={(v) =>
          set(Object.fromEntries(Object.entries(v).filter(([, x]) => x)))
        }
      >
        {[
          "q",
          "category",
          "language",
          "date",
          "min",
          "max",
          "rating",
          "sort",
        ].map((k) => (
          <Field
            key={k}
            name={k}
            label={
              {
                q: "Event name",
                min: "Min ₹",
                max: "Max ₹",
                rating: "Min stars",
              }[k]
            }
            defaultValue={query.get(k) || ""}
            type={
              k === "date"
                ? "date"
                : ["min", "max", "rating"].includes(k)
                  ? "number"
                  : "text"
            }
            required={false}
            min="0"
            max={k === "rating" ? 5 : undefined}
            options={
              k === "category"
                ? ["", ...(config.categories || []).map((x) => x.name)]
                : k === "sort"
                  ? ["date", "popularity", "rating", "price"]
                  : undefined
            }
          />
        ))}
      </Form>
      <Load state={state}>
        {(items) => (
          <>
            <Grid items={items} wish={wish} />
            <div className="row">
              <button disabled={!page} onClick={() => move(page - 1)}>
                Previous
              </button>
              Page {page + 1}
              <button
                disabled={items.length < 10}
                onClick={() => move(page + 1)}
              >
                Next
              </button>
            </div>
          </>
        )}
      </Load>
    </>
  );
}
export function Details() {
  const { id } = useParams(),
    { me } = useApp(),
    wish = useWish(),
    state = useData("events/" + id),
    shows = useData("events/" + id + "/shows"),
    reviews = useData("events/" + id + "/reviews");
  useEffect(() => {
    if (state.data && me?.role === "CUSTOMER")
      api("recent/" + id, "POST").catch(() => {});
  }, [state.data, me]);
  const mine = reviews.data?.find((x) => x.customer === me?.id);
  return (
    <Load state={state}>
      {(e) => (
        <>
          <div className="detail panel">
            <img src={e.poster} alt={e.title} />
            <div>
              <small>
                {e.genre} · {e.language} · {e.age} · {e.duration} min
              </small>
              <h1>{e.title}</h1>
              <p>{e.description}</p>
              <b>
                {price(e.price)} – {price(e.highest)}{" "}
                {e.rating > 0 ? " · ★ " + e.rating : ""}
              </b>
              <h2>Choose a show</h2>
              <Load state={shows}>
                {(items) => (
                  <div className="stack">
                    {items.map((s) => (
                      <Link className="show" to={"/shows/" + s.id} key={s.id}>
                        {date(s.starts)} · {s.venueName}, {s.address}, {s.city}{" "}
                        →
                      </Link>
                    ))}
                  </div>
                )}
              </Load>
            </div>
            <HeartButton
              item={e}
              saved={wish.data?.some((x) => x.id === e.id)}
              reload={wish.reload}
            />
          </div>
          <h2>Audience reviews</h2>
          <Load state={reviews}>
            {(list) =>
              list.length ? (
                list.map((r) => (
                  <div className="panel" key={r.id}>
                    <b>
                      {r.name} · ★ {r.rating}
                    </b>
                    <p>{r.comment}</p>
                    {r === mine && (
                      <Action
                        run={async () => {
                          await api("reviews/" + r.id, "DELETE");
                          reviews.reload();
                          state.reload();
                        }}
                      >
                        Remove
                      </Action>
                    )}
                  </div>
                ))
              ) : (
                <Empty>No reviews yet</Empty>
              )
            }
          </Load>
          {me?.role === "CUSTOMER" && (
            <Form
              key={mine?.id}
              className="panel"
              label={mine ? "Edit review" : "Post review"}
              submit={async (d) => {
                await api(
                  mine ? "reviews/" + mine.id : "reviews",
                  mine ? "PUT" : "POST",
                  { ...d, eventId: id },
                );
                reviews.reload();
                state.reload();
              }}
            >
              <h3>For verified attendees</h3>
              <Field
                name="rating"
                options={[5, 4, 3, 2, 1]}
                defaultValue={mine?.rating}
              />
              <Field name="comment" defaultValue={mine?.comment} />
            </Form>
          )}
        </>
      )}
    </Load>
  );
}
export function Library() {
  const wish = useWish();
  return (
    <>
      <h1>Wishlist</h1>
      <Load state={wish}>{(items) => <Grid items={items} wish={wish} />}</Load>
    </>
  );
}
