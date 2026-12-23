import React, { useState, useEffect } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import {
  api,
  notify,
  Form,
  Field,
  Action,
  useApp,
  useData,
  Load,
  price,
  date,
  Empty,
} from "./shared";

export function Seats() {
  let { id } = useParams(),
    state = useData("shows/" + id + "/seats", 5000),
    show = useData("shows/" + id),
    { config } = useApp(),
    nav = useNavigate();
  const [chosen, set] = useState([]);
  const list = state.data || [],
    selected = list.filter(
      (s) => chosen.includes(s.id) && s.status === "AVAILABLE",
    ),
    total = selected.reduce((sum, s) => sum + s.price, 0);
  function select(s) {
    let current = selected.map((x) => x.id);
    if (current.includes(s.id)) set(current.filter((x) => x !== s.id));
    else if (current.length >= config.limit)
      notify("Maximum " + config.limit + " tickets per booking");
    else set([...current, s.id]);
  }
  return (
    <>
      <Load state={show}>
        {(s) => (
          <>
            <h1>{s.title}</h1>
            <p>
              {date(s.starts)} · {s.venueName}, {s.city}
            </p>
          </>
        )}
      </Load>
      <Load state={state}>
        {(items) => (
          <div className="split">
            <section className="panel seating">
              <div className="stage">STAGE / SCREEN</div>
              <div className="scroll">
                <div className="map">
                  {Object.entries(Object.groupBy(items, (s) => s.label[0])).map(
                    ([letter, row], i, rows) => (
                      <React.Fragment key={letter}>
                        {(!i || rows[i - 1][1][0].tier !== row[0].tier) && (
                          <p>
                            {row[0].tier} · {price(row[0].price)}
                          </p>
                        )}
                        <div className="seatrow">
                          {row.map((s, k) => (
                            <button
                              key={s.id}
                              style={{
                                marginLeft:
                                  k === Math.ceil(row.length / 2) ? 14 : 0,
                              }}
                              aria-label={
                                s.label + " " + s.tier + " " + s.status
                              }
                              aria-pressed={selected.includes(s)}
                              disabled={s.status !== "AVAILABLE"}
                              className={
                                "seat " +
                                (selected.includes(s) ? "SELECTED" : s.status)
                              }
                              onClick={() => select(s)}
                            >
                              {s.label}
                            </button>
                          ))}
                        </div>
                      </React.Fragment>
                    ),
                  )}
                </div>
              </div>
              <div className="legend">
                {["Available", "Selected", "Locked", "Booked", "Disabled"].map(
                  (s) => (
                    <span key={s}>
                      <i className={"seat " + s.toUpperCase()} />
                      {s}
                    </span>
                  ),
                )}
              </div>
            </section>
            <aside className="panel stack">
              <h2>Your seats ({selected.length})</h2>
              {selected.map((s) => (
                <div key={s.id} className="row">
                  {s.label} · {s.tier}
                  <b>{price(s.price)}</b>
                </div>
              ))}
              <div className="row">
                Booking fees <b>{price(selected.length * 15)}</b>
              </div>
              <h3>Total {price(total + 15 * selected.length)}</h3>
              {items.some((s) => s.status === "AVAILABLE") ? (
                <Action
                  disabled={!selected.length}
                  run={async () => {
                    try {
                      let res = await api("seats/reserve", "POST", {
                        showId: id,
                        seats: selected.map((s) => s.id),
                      });
                      nav("/bookings/" + res.id);
                    } finally {
                      state.reload();
                    }
                  }}
                >
                  Reserve & continue
                </Action>
              ) : (
                <Form
                  label="Join waiting list"
                  submit={async (d) => {
                    await api("waiting-list", "POST", { ...d, showId: id });
                    nav("/waiting");
                  }}
                >
                  <Field
                    name="quantity"
                    type="number"
                    min="1"
                    max={config.limit}
                    defaultValue="1"
                  />
                  Availability alerts do not guarantee seats.
                </Form>
              )}
              <small>Live availability · Up to {config.limit} tickets</small>
            </aside>
          </div>
        )}
      </Load>
    </>
  );
}
function Timer({ state }) {
  const [now, set] = useState(Date.now());
  useEffect(() => {
    let timer = setInterval(() => set(Date.now()), 500);
    return () => clearInterval(timer);
  }, []);
  let seconds = Math.max(
    0,
    state.data.secondsLeft - Math.floor(Math.max(0, now - state.loaded) / 1000),
  );
  useEffect(() => {
    if (seconds === 0) {
      const t = setTimeout(state.reload, 2500);
      return () => clearTimeout(t);
    }
  }, [seconds, state.loaded]);
  return (
    <strong className="timer">
      {seconds
        ? Math.floor(seconds / 60) +
          ":" +
          String(seconds % 60).padStart(2, "0") +
          " remaining"
        : "Hold expired"}
    </strong>
  );
}
export function Booking() {
  const { id } = useParams(),
    state = useData("bookings/" + id, 12000),
    [method, set] = useState("UPI"),
    { refresh } = useApp(),
    [busy, sending] = useState(false);
  async function pay(success) {
    sending(true);
    try {
      const p = await api("payments/create", "POST", { bookingId: id, method });
      const result = await api("payments/verify", "POST", {
        bookingId: id,
        txn: p.txn,
        success,
      });
      notify("Payment · " + result.status);
      refresh();
    } finally {
      sending(false);
      state.reload();
    }
  }
  async function cancel() {
    let reason = prompt("Cancel this booking? Enter your reason to confirm.");
    if (!reason?.trim()) return;
    await api("bookings/" + id + "/cancel", "POST", { reason });
    refresh();
  }
  return (
    <Load state={state}>
      {(b) => (
        <>
          <div className="row">
            <h1>
              {b.status === "PENDING"
                ? "Checkout"
                : b.status === "CONFIRMED"
                  ? "Booking confirmed"
                  : "Booking " + b.status.toLowerCase()}
            </h1>
            <Link to="/bookings">My tickets →</Link>
          </div>
          <div className="split">
            <section className="panel stack">
              <small>
                BOOKING #{id} · {b.status}
              </small>
              <h2>{b.title}</h2>
              {date(b.starts)}
              <div>
                {b.venueName}, {b.address}, {b.city}
              </div>
              {b.items.map((s) => (
                <div key={s.label} className="row">
                  {s.label} · {s.tier} · {price(s.price)}{" "}
                  {s.ticket && (
                    <Link className="btn" to={"/tickets/" + s.ticket}>
                      Ticket #{s.ticket} · {s.status}
                    </Link>
                  )}
                </div>
              ))}
              {b.paymentStatus && (
                <b>
                  {b.method} · {b.paymentStatus}
                </b>
              )}
              {b.reason && <p>{b.reason}</p>}
              {b.refundStatus && (
                <h3>
                  {b.refundStatus} · {price(b.refundAmount)}
                </h3>
              )}
              {["PENDING", "CONFIRMED"].includes(b.status) ? (
                <Action className="soft" disabled={busy} run={cancel}>
                  Cancel booking
                </Action>
              ) : (
                <Link to={"/events/" + b.eventId}>Check availability</Link>
              )}
            </section>
            <aside className="panel stack">
              {b.status === "PENDING" && <Timer state={state} />}
              {["subtotal", "fee", "discount", "total"].map((k) => (
                <div className="row" key={k}>
                  {k.toUpperCase()}
                  <strong>{price(b[k])}</strong>
                </div>
              ))}
              {b.status === "PENDING" && b.secondsLeft > 0 && (
                <>
                  {!b.paymentStatus && (
                    <Form
                      label="Apply coupon"
                      submit={async (d) => {
                        await api("coupons/validate", "POST", {
                          bookingId: id,
                          ...d,
                        });
                        state.reload();
                        notify("Discount updated");
                      }}
                    >
                      <Field
                        name="code"
                        required={false}
                        placeholder="Leave blank to remove"
                      />
                    </Form>
                  )}
                  <Field
                    name="method"
                    options={[
                      "UPI",
                      "Credit card",
                      "Debit card",
                      "Net banking",
                    ]}
                    value={b.method || method}
                    disabled={!!b.method}
                    onChange={(e) => set(e.target.value)}
                  />
                  <small>Simulation only. No money will be charged.</small>
                  <Action disabled={busy} run={() => pay(true)}>
                    Pay {price(b.total)}
                  </Action>
                  <Action
                    className="soft"
                    disabled={busy}
                    run={() => pay(false)}
                  >
                    Simulate failure
                  </Action>
                </>
              )}
            </aside>
          </div>
        </>
      )}
    </Load>
  );
}
export function History() {
  let state = useData("bookings/my-bookings", 15000);
  return (
    <>
      <div className="row">
        <h1>My tickets</h1>
        <Link to="/wishlist">Wishlist</Link>
        <Link to="/waiting">Waiting list</Link>
        <Link to="/profile">Profile</Link>
      </div>
      <Load state={state}>
        {(items) =>
          items.length ? (
            items.map((b) => (
              <Link className="row panel" key={b.id} to={"/bookings/" + b.id}>
                <div>
                  <small>
                    #{b.id} · {b.status}
                  </small>
                  <h3>{b.title}</h3>
                  {date(b.starts)} · {b.labels}
                </div>
                <b>
                  {price(b.total)} · {b.refundStatus || "Details"} →
                </b>
              </Link>
            ))
          ) : (
            <Empty>Book your first show to see it here.</Empty>
          )
        }
      </Load>
    </>
  );
}
export function Ticket() {
  let { id } = useParams(),
    state = useData("tickets/" + id);
  async function download() {
    const url = URL.createObjectURL(await api("tickets/" + id + "/download")),
      a = document.createElement("a");
    a.href = url;
    a.download = "EasyTicket-" + id + ".pdf";
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 30000);
  }
  return (
    <Load state={state}>
      {(t) => (
        <section className="panel pass">
          <div className="logo">
            <img width="38" src="/logo.svg" alt="" />
            Easy<span>Ticket</span>
          </div>
          <h2>{t.title}</h2>
          <p>
            #{t.id} · Booking {t.booking} · {t.bookingStatus} · {t.status}
          </p>
          <p>
            {t.name} · {t.label} · {t.tier} · {price(t.price)}
          </p>
          <p>
            {t.venueName}, {t.address}, {t.city}
          </p>
          <strong>{date(t.starts)}</strong>
          <div className="row">
            <img width="135" src={t.poster} alt="Poster" />
            <img
              width="190"
              src={"data:image/png;base64," + t.qr}
              alt="Ticket code"
            />
          </div>
          <div className="row">
            <Action run={download}>Download PDF</Action>
            <button onClick={() => window.print()}>Print</button>
          </div>
        </section>
      )}
    </Load>
  );
}
export function Waiting() {
  const state = useData("waiting-list/my-entries");
  return (
    <>
      <h1>Waiting list</h1>
      <Load state={state}>
        {(list) =>
          list.length ? (
            list.map((w) => (
              <div key={w.id} className="row panel">
                <Link to={"/shows/" + w.show_id}>
                  {w.title} · {date(w.starts)} · {w.quantity} seats · {w.status}
                </Link>
                <Action
                  run={async () => {
                    await api("waiting-list/" + w.id, "DELETE");
                    state.reload();
                  }}
                >
                  Leave
                </Action>
              </div>
            ))
          ) : (
            <Empty />
          )
        }
      </Load>
    </>
  );
}
