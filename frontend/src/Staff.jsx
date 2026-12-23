import React, { useState, useEffect, useRef } from "react";
import { Link, NavLink, useParams, useNavigate } from "react-router-dom";
import {
  Form,
  Field,
  Empty,
  Action,
  useData,
  useApp,
  Load,
  api,
  price,
  date,
  notify,
} from "./shared";
const hide = [
  "poster",
  "banner",
  "description",
  "secondsLeft",
  "updated",
  "owner",
  "token",
];
function Table({ rows, actions }) {
  if (!rows.length) return <Empty />;
  const keys = Object.keys(rows[0]).filter((k) => !hide.includes(k));
  return (
    <div className="scroll">
      <table>
        <thead>
          <tr>
            {actions && <th>Actions</th>}
            {keys.map((k) => (
              <th key={k}>{k}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((r, i) => (
            <tr key={r.id ?? i}>
              {actions && <td>{actions(r)}</td>}
              {keys.map((k) => (
                <td key={k}>
                  {r[k] == null
                    ? "—"
                    : [
                          "created",
                          "starts",
                          "expires",
                          "ends",
                          "opens",
                          "closes",
                        ].includes(k)
                      ? date(r[k])
                      : String(r[k])}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
function Analytics({ prefix }) {
  const [range, set] = useState(""),
    state = useData(prefix + "/analytics?" + range),
    recent = useData(prefix + "/bookings");
  return (
    <>
      <Form
        className="filters"
        label="Apply dates"
        submit={(d) => set(new URLSearchParams(d).toString())}
      >
        <Field name="from" type="date" />
        <Field name="to" type="date" />
      </Form>
      <Load state={state}>
        {(data) => (
          <>
            <div className="metrics">
              {Object.entries(data)
                .filter(([, v]) => !Array.isArray(v))
                .map(([k, v]) => (
                  <article className="panel" key={k}>
                    <small>{k}</small>
                    <h2>
                      {["net", "gross", "refunds"].includes(k)
                        ? price(v)
                        : v + (k === "occupancy" ? "%" : "")}
                    </h2>
                  </article>
                ))}
            </div>
            {Object.entries(data)
              .filter(([, v]) => Array.isArray(v))
              .map(([k, rows]) => (
                <div key={k} className="panel">
                  <h3>{k}</h3>
                  {rows.slice(0, 15).map((r, i) => (
                    <div className="chart" key={i}>
                      {r.label}
                      <meter
                        value={r.bookings}
                        max={Math.max(...rows.map((x) => x.bookings))}
                      />
                      {r.bookings} bookings · {r.tickets} tickets ·{" "}
                      {price(r.revenue)}
                    </div>
                  ))}
                </div>
              ))}
          </>
        )}
      </Load>
      <h2>Recent transactions</h2>
      <Table rows={recent.data?.slice(0, 6) || []} />
    </>
  );
}
function Scan() {
  const [code, set] = useState(""),
    [item, display] = useState(null),
    [live, start] = useState(false),
    video = useRef();
  useEffect(() => {
    if (!live) return;
    let closed = false,
      stream,
      timer;
    async function open() {
      try {
        const detector = new BarcodeDetector({ formats: ["qr_code"] });
        stream = await navigator.mediaDevices.getUserMedia({
          video: { facingMode: "environment" },
        });
        if (closed) {
          stream.getTracks().forEach((t) => t.stop());
          return;
        }
        video.current.srcObject = stream;
        await video.current.play();
        async function read() {
          if (closed) return;
          try {
            const [match] = await detector.detect(video.current);
            if (match) {
              set(match.rawValue);
              display(null);
              start(false);
              return;
            }
          } catch {}
          if (!closed) timer = setTimeout(read, 350);
        }
        read();
      } catch {
        notify("Camera unavailable. Enter a ticket ID.");
        start(false);
      }
    }
    open();
    return () => {
      closed = true;
      stream?.getTracks().forEach((t) => t.stop());
      clearTimeout(timer);
    };
  }, [live]);
  async function check(confirm) {
    display(null);
    const result = await api("tickets/verify", "POST", { code, confirm });
    display(result);
    notify(confirm ? "Entry confirmed" : "Valid ticket");
  }
  return (
    <div className="stack">
      <button onClick={() => start(!live)}>
        {live ? "Stop camera" : "Scan QR"}
      </button>
      {live && <video ref={video} muted playsInline />}
      <Form label="Verify" submit={() => check(false)}>
        <Field
          name="code"
          label="Ticket ID or QR token"
          value={code}
          onChange={(e) => {
            set(e.target.value);
            display(null);
          }}
        />
      </Form>
      {item && (
        <>
          <Table rows={[item]} />
          {item.status === "VALID" && (
            <Action run={() => check(true)}>Confirm entry</Action>
          )}
        </>
      )}
    </div>
  );
}
function fileData(file, existing) {
  if (!file.size) return existing;
  if (file.size > 1000000) throw Error("Maximum image size is 1 MB");
  return new Promise((resolve, reject) => {
    let reader = new FileReader();
    reader.onload = () => resolve(reader.result);
    reader.onerror = reject;
    reader.readAsDataURL(file);
  });
}
function Editor({ type, edit = {}, done }) {
  const { config } = useApp(),
    venues = useData(type === "schedule" ? "organizer/venues" : null);
  const fields = {
    events: ["title", "description", "city", "language", "age", "duration"],
    venues: [
      "name",
      "address",
      "city",
      "state",
      "description",
      "rows",
      "columns",
      "disabled",
    ],
    schedule: ["opens", "starts", "closes", "regular", "premium", "vip"],
    coupons: [
      "code",
      "amount",
      "minimum",
      "cap",
      "quota",
      "expires",
      "eventId",
    ],
    categories: ["name"],
  };
  if (type === "venues" && edit.id)
    fields.venues = ["name", "address", "state", "description"];
  async function submit(d, form) {
    let path = ["events", "venues"].includes(type)
      ? "organizer/" + type
      : "admin/" + type;
    if (type === "events") {
      for (const k of ["poster", "banner"])
        d[k] = await fileData(d[k], edit[k]);
      if (edit.id) path += "/" + edit.id;
    }
    if (type === "schedule") path = "organizer/events/" + edit.id + "/shows";
    for (const k of ["starts", "opens", "closes", "expires"])
      if (d[k]) d[k] = new Date(d[k] + ":00+05:30").toISOString();
    if (type === "coupons") {
      d.firstOnly = !!d.firstOnly;
      if (!d.eventId) d.eventId = null;
    }
    if (edit.id && ["venues", "categories"].includes(type))
      path += "/" + edit.id;
    await api(path, type !== "schedule" && edit.id ? "PUT" : "POST", d);
    form.reset();
    notify("Saved");
    done();
  }
  return (
    <Form
      className="panel filters"
      submit={submit}
      label={
        type === "schedule" ? "Schedule show" : edit.id ? "Update" : "Create"
      }
    >
      {type === "events" && (
        <>
          <Field
            name="category"
            options={config.categories || []}
            defaultValue={edit.category}
          />
          {["poster", "banner"].map((k) => (
            <Field
              key={k}
              name={k}
              type="file"
              accept="image/png,image/jpeg"
              required={false}
            />
          ))}
        </>
      )}
      {type === "schedule" && (
        <Field name="venue" options={venues.data || []} />
      )}
      {type === "coupons" && (
        <>
          <Field name="kind" options={["PERCENT", "FIXED"]} />
          <Field type="checkbox" name="firstOnly" required={false} />
        </>
      )}
      {fields[type].map((k) => (
        <Field
          key={k}
          name={k}
          label={
            {
              duration: "Minutes",
              disabled: "Disabled seats (A1,B2)",
              opens: "Booking opens IST",
              starts: "Show start IST",
              closes: "Booking closes IST",
              expires: "Expires IST",
            }[k]
          }
          required={!["disabled", "eventId"].includes(k)}
          defaultValue={edit[k]}
          type={
            ["starts", "opens", "closes", "expires"].includes(k)
              ? "datetime-local"
              : [
                    "duration",
                    "rows",
                    "columns",
                    "regular",
                    "premium",
                    "vip",
                    "amount",
                    "minimum",
                    "cap",
                    "quota",
                    "eventId",
                  ].includes(k)
                ? "number"
                : "text"
          }
        />
      ))}
    </Form>
  );
}
function Manage({ tab, prefix }) {
  const { config, refresh } = useApp(),
    [editor, set] = useState(null),
    [filter, choose] = useState("");
  const path =
    tab === "categories"
      ? null
      : ["venues", "events", "shows"].includes(tab)
        ? "organizer/" + tab
        : prefix +
          "/" +
          tab +
          (tab === "bookings" && filter ? "?eventId=" + filter : "");
  const state = useData(path);
  function done() {
    set(null);
    refresh();
  }
  function actions(r) {
    function act(label, path, method = "PATCH") {
      return (
        <Action
          className="soft"
          run={async () => {
            if (!confirm(label + " #" + r.id + "?")) return;
            await api(path, method);
            done();
          }}
        >
          {label}
        </Action>
      );
    }
    if (tab === "events")
      return (
        <div className="actions">
          {["DRAFT", "REJECTED"].includes(r.status) && (
            <>
              <button onClick={() => set({ type: "events", edit: r })}>
                Edit
              </button>
              <button onClick={() => set({ type: "schedule", edit: r })}>
                Add show
              </button>
              {act("Submit", "organizer/events/" + r.id + "/submit", "POST")}
            </>
          )}
          {prefix === "admin" && r.status === "PENDING" && (
            <>
              {act("Approve", "admin/events/" + r.id + "/approve")}
              {act("Reject", "admin/events/" + r.id + "/reject")}
            </>
          )}
          {!["COMPLETED", "CANCELLED"].includes(r.status) &&
            act("Cancel event", "organizer/events/" + r.id, "DELETE")}
        </div>
      );
    if (tab === "shows")
      return r.status === "ACTIVE" && new Date(r.starts + "Z") > new Date()
        ? act("Cancel show", "organizer/shows/" + r.id, "DELETE")
        : null;
    if (["venues", "categories"].includes(tab))
      return (
        <div className="actions">
          <button onClick={() => set({ type: tab, edit: r })}>Edit</button>
          {tab === "categories" &&
            act("Remove", "admin/categories/" + r.id, "DELETE")}
        </div>
      );
    if (["users", "organizers"].includes(tab))
      return act(
        r.blocked ? "Unblock" : "Block",
        "admin/users/" + r.id + (r.blocked ? "/unblock" : "/block"),
      );
    if (tab === "coupons")
      return act(r.active ? "Disable" : "Activate", "admin/coupons/" + r.id);
    return act("Remove", "admin/" + tab + "/" + r.id, "DELETE");
  }
  const controls = ["bookings", "payments", "refunds", "audit-logs"].includes(
    tab,
  )
    ? null
    : actions;
  return (
    <>
      {["venues", "events", "categories", "coupons"].includes(tab) && (
        <button onClick={() => set(editor ? null : { type: tab })}>
          {editor
            ? "Close form"
            : "Add " + tab.slice(0, -1).replace("categorie", "category")}
        </button>
      )}
      {tab === "bookings" && (
        <Field
          name="eventId"
          label="Filter by event ID"
          value={filter}
          type="number"
          onChange={(e) => choose(e.target.value)}
        />
      )}
      {editor && (
        <>
          <h3>
            {editor.edit?.title} · {editor.type}
          </h3>
          <Editor key={editor.type + editor.edit?.id} {...editor} done={done} />
        </>
      )}
      {tab === "categories" ? (
        <Table rows={config.categories || []} actions={actions} />
      ) : (
        <Load state={state}>
          {(rows) => <Table rows={rows} actions={controls} />}
        </Load>
      )}
    </>
  );
}
export default function Staff() {
  const { me } = useApp(),
    admin = me.role === "ADMIN",
    prefix = admin ? "admin" : "organizer",
    tab = useParams()["*"] || "analytics";
  const tabs = [
    "analytics",
    "events",
    "venues",
    "shows",
    "bookings",
    "verify",
    ...(admin
      ? [
          "users",
          "organizers",
          "categories",
          "coupons",
          "payments",
          "refunds",
          "reviews",
          "audit-logs",
        ]
      : []),
  ];
  return (
    <div className="dashboard">
      <aside className="stack">
        {tabs.map((t) => (
          <NavLink key={t} to={"/staff/" + t}>
            {t}
          </NavLink>
        ))}
      </aside>
      <section>
        <small>
          {me.role} · {me.name}
        </small>
        <h1>{tab}</h1>
        {!tabs.includes(tab) ? (
          <Empty />
        ) : tab === "verify" ? (
          <Scan />
        ) : tab === "analytics" ? (
          <Analytics prefix={prefix} />
        ) : (
          <Manage key={tab} tab={tab} prefix={prefix} />
        )}
      </section>
    </div>
  );
}
