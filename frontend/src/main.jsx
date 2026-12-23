import React, { useState, useEffect } from "react";
import { createRoot } from "react-dom/client";
import {
  BrowserRouter,
  Routes,
  Route,
  Link,
  NavLink,
  useLocation,
  useNavigate,
} from "react-router-dom";
import {
  Bell,
  Heart,
  MapPin,
  Moon,
  Sun,
  Search,
  UserRound,
} from "lucide-react";
import {
  api,
  Context,
  useApp,
  session,
  Guard,
  Action,
  Field,
  Form,
  Toast,
  Boundary,
  notify,
  useData,
  Load,
} from "./shared";
import { Home, Explore, Details, Library } from "./Discover";
import { Seats, Booking, History, Ticket, Waiting } from "./Checkout";
import Staff from "./Staff";
import "./style.css";

function Logo() {
  return (
    <Link to="/" className="logo">
      <img src="/logo.svg" width="38" alt="" />
      Easy<span>Ticket</span>
    </Link>
  );
}
function Header() {
  const { me, city, setCity, config, dark, setDark, logout } = useApp(),
    nav = useNavigate();
  let notes = useData(me ? "notifications" : null, 30000),
    count = notes.data?.filter((x) => !x.seen).length;
  return (
    <header>
      <div className="wrap row">
        <Logo />
        <form
          className="search"
          onSubmit={(e) => {
            e.preventDefault();
            nav("/explore?q=" + encodeURIComponent(e.target.q.value));
          }}
        >
          <Search size={19} />
          <input
            aria-label="Search events"
            name="q"
            placeholder="Search movies, concerts, sports…"
          />
        </form>
        <label className="row city">
          <MapPin size={18} />
          <select
            aria-label="City"
            value={city}
            onChange={(e) => {
              setCity(e.target.value);
              nav("/");
            }}
          >
            {[
              ...new Set([
                "All cities",
                city,
                ...(config.cities || []).map((c) => c.city),
              ]),
            ].map((c) => (
              <option key={c}>{c}</option>
            ))}
          </select>
        </label>
        <button
          className="icon"
          aria-label="Switch theme"
          onClick={() => setDark(!dark)}
        >
          {dark ? <Sun /> : <Moon />}
        </button>
        {me ? (
          <>
            {me.role === "CUSTOMER" && (
              <Link aria-label="Wishlist" to="/wishlist">
                <Heart />
              </Link>
            )}
            <Link aria-label="Notifications" to="/notifications">
              <Bell />
              {count || ""}
            </Link>
            <details>
              <summary>
                <UserRound /> {me.name.split(" ")[0]}
              </summary>
              <div className="menu stack">
                <Link to="/profile">Profile</Link>
                <Link to={me.role === "CUSTOMER" ? "/bookings" : "/staff"}>
                  Dashboard
                </Link>
                <Action run={logout}>Log out</Action>
              </div>
            </details>
          </>
        ) : (
          <>
            <Link to="/register">Join</Link>
            <Link to="/login" className="btn">
              Sign in
            </Link>
          </>
        )}
      </div>
      <nav className="wrap row">
        <NavLink to="/">Home</NavLink>
        <NavLink to="/explore">Explore</NavLink>
        {config.categories?.slice(0, 5).map((c) => (
          <Link
            key={c.id}
            to={"/explore?category=" + encodeURIComponent(c.name)}
          >
            {c.name}
          </Link>
        ))}
        {me && (
          <NavLink to={me.role === "CUSTOMER" ? "/bookings" : "/staff"}>
            {me.role === "CUSTOMER" ? "My tickets" : "Dashboard"}
          </NavLink>
        )}
      </nav>
    </header>
  );
}
const titles = {
  login: "Welcome back",
  register: "Create an account",
  forgot: "Forgot password?",
  reset: "Reset password",
  profile: "Your profile",
  change: "Change password",
};
function Account({ mode }) {
  const { me, setMe, city, setCity, logout } = useApp(),
    nav = useNavigate(),
    l = useLocation();
  const edit = mode === "profile",
    join = mode === "register";
  async function submit(data) {
    if (edit) {
      await api("users/profile", "PUT", data);
      setCity(data.city);
      setMe(await api("users/profile"));
      notify("Profile updated");
      return;
    }
    if (mode === "forgot") {
      notify((await api("auth/forgot-password", "POST", data)).message);
      nav("/reset");
      return;
    }
    if (mode === "reset" || mode === "change") {
      await api(
        mode === "change" ? "users/change-password" : "auth/reset-password",
        mode === "change" ? "PUT" : "POST",
        data,
      );
      await logout();
      notify("Password updated. Sign in again.");
      return;
    }
    if (join) await api("auth/register", "POST", data);
    const { token } = await api("auth/login", "POST", {
      email: data.email,
      password: data.password,
    });
    session(token);
    let profile = await api("users/profile");
    setMe(profile);
    setCity(profile.city);
    nav(profile.role !== "CUSTOMER" ? "/staff" : l.state?.back || "/");
  }
  return (
    <section className="panel narrow stack">
      <Logo />
      <h1>{titles[mode]}</h1>
      <Form
        submit={submit}
        label={
          edit
            ? "Save changes"
            : mode === "login"
              ? "Sign in"
              : mode === "forgot"
                ? "Send reset code"
                : "Continue"
        }
      >
        {(join || edit) && (
          <>
            <Field name="name" defaultValue={me?.name} />
            <Field name="city" defaultValue={me?.city || city} />
            {join ? (
              <Field name="role" options={["CUSTOMER", "ORGANIZER"]} />
            ) : (
              <Field
                name="interests"
                label="Favourite categories"
                required={false}
                defaultValue={me.interests}
              />
            )}
          </>
        )}
        {["login", "register", "forgot"].includes(mode) && (
          <Field type="email" name="email" />
        )}
        {["reset", "change"].includes(mode) && (
          <Field
            name="token"
            label={mode === "change" ? "Current password" : "Email reset code"}
            type="password"
          />
        )}
        {!edit && mode !== "forgot" && (
          <Field
            name="password"
            label={
              mode === "reset" || mode === "change"
                ? "New password"
                : "Password"
            }
            type="password"
            minLength={8}
            placeholder="8+ characters with letters and numbers"
          />
        )}
      </Form>
      {edit ? (
        <Link to="/change">Change password</Link>
      ) : mode === "login" ? (
        <div className="row">
          <Link to="/forgot">Forgot password?</Link>
          <Link state={l.state} to="/register">
            Create account
          </Link>
        </div>
      ) : (
        <Link to="/login">Sign in</Link>
      )}
    </section>
  );
}
function Notifications() {
  let state = useData("notifications", 30000),
    { refresh } = useApp();
  async function read(path) {
    await api("notifications/" + path, "PATCH");
    refresh();
  }
  return (
    <>
      <div className="row">
        <h1>Notifications</h1>
        <Action run={() => read("read-all")}>Mark all read</Action>
      </div>
      <Load state={state}>
        {(notes) =>
          notes.map((n) => (
            <div className="panel row" key={n.id}>
              {n.message}
              {!n.seen && (
                <Action run={() => read(n.id + "/read")}>Mark read</Action>
              )}
            </div>
          ))
        }
      </Load>
    </>
  );
}
const info = {
  About:
    "EasyTicket connects audiences with live events, screenings and creative workshops across India.",
  Contact:
    "For booking help, contact the organizer at the venue listed on your ticket. Have the booking number ready. Never share your QR code.",
  FAQ: "How long are seats held? Up to five minutes. Can I cancel? Open My tickets before the cancellation deadline. By default, cancellations close two hours before the show.",
  Terms:
    "This portfolio service uses simulated payments. Tickets are demonstrations and grant no admission to real venues. Each demo ticket can be scanned once.",
  Privacy:
    "The demo stores your profile, bookings, reviews and activity in MySQL. Use fictional information only. Payment simulation needs no financial credentials.",
};
function App() {
  const [me, setMe] = useState(null),
    [city, setCity] = useState(localStorage.city || "Bengaluru"),
    [dark, setDark] = useState(localStorage.theme === "dark"),
    [config, setConfig] = useState({}),
    [revision, bump] = useState(0),
    nav = useNavigate(),
    loc = useLocation();
  function refresh() {
    bump((x) => x + 1);
  }
  function clear() {
    session("");
    setMe(null);
    nav("/login");
  }
  async function logout() {
    try {
      if (me) await api("users/logout", "POST");
    } finally {
      clear();
    }
  }
  useEffect(() => {
    document.documentElement.dataset.theme = dark ? "dark" : "light";
    localStorage.theme = dark ? "dark" : "light";
    localStorage.city = city;
  }, [dark, city]);
  useEffect(() => {
    api("catalog")
      .then(setConfig)
      .catch(() => notify("Cannot load catalog. Check Spring Boot."));
  }, [revision]);
  useEffect(() => {
    window.addEventListener("expired", clear);
    return () => window.removeEventListener("expired", clear);
  }, []);
  useEffect(() => {
    window.scrollTo(0, 0);
    document.querySelectorAll("details[open]").forEach((x) => (x.open = false));
  }, [loc]);
  const pages = {
    "/": <Home />,
    "/explore": <Explore />,
    "/events/:id": <Details />,
    "/notifications": <Notifications />,
    "/staff/*": <Staff />,
    "/wishlist": <Library />,
    "/bookings": <History />,
    "/bookings/:id": <Booking />,
    "/tickets/:id": <Ticket />,
    "/shows/:id": <Seats />,
    "/waiting": <Waiting />,
  };
  return (
    <Context.Provider
      value={{
        me,
        setMe,
        city,
        setCity,
        dark,
        setDark,
        config,
        refresh,
        revision,
        logout,
      }}
    >
      <Toast />
      {import.meta.env.VITE_SHOWCASE === "true" && (
        <div className="demo-notice">
          Portfolio demo · Use fictional details and a unique test password.
          Showtimes and prices are fictional. Payments are simulated and data may reset.
        </div>
      )}
      <Header />
      <main className="wrap">
        <Boundary key={loc.pathname}>
          <Routes>
            {Object.entries(pages).map(([path, page], i) => (
              <Route
                key={path}
                path={path}
                element={
                  i < 3 ? (
                    page
                  ) : (
                    <Guard
                      role={i === 3 ? null : i === 4 ? "STAFF" : "CUSTOMER"}
                    >
                      {page}
                    </Guard>
                  )
                }
              />
            ))}
            {Object.keys(titles).map((m) => (
              <Route
                key={m}
                path={"/" + m}
                element={
                  ["profile", "change"].includes(m) ? (
                    <Guard>
                      <Account key={m} mode={m} />
                    </Guard>
                  ) : (
                    <Account key={m} mode={m} />
                  )
                }
              />
            ))}
            {Object.entries(info).map(([k, v]) => (
              <Route
                key={k}
                path={"/" + k}
                element={
                  <article className="panel">
                    <h1>{k}</h1>
                    <p>{v}</p>
                  </article>
                }
              />
            ))}
            <Route
              path="*"
              element={
                <h1>
                  404 · <Link to="/">Back home</Link>
                </h1>
              }
            />
          </Routes>
        </Boundary>
      </main>
      <footer>
        <div className="wrap row">
          <Logo />
          <span>Your tickets, made simple.</span>
          {Object.keys(info).map((k) => (
            <Link key={k} to={"/" + k}>
              {k}
            </Link>
          ))}
        </div>
      </footer>
    </Context.Provider>
  );
}
createRoot(document.getElementById("root")).render(
  <BrowserRouter>
    <App />
  </BrowserRouter>,
);
