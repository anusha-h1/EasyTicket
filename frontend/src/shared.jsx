import React, {
  createContext,
  useContext,
  useEffect,
  useState,
  useRef,
} from "react";
import { Link, Navigate, useLocation } from "react-router-dom";
export const Context = createContext();
export const useApp = () => useContext(Context);
export const price = (n) =>
  "₹" + Number(n).toLocaleString("en-IN", { maximumFractionDigits: 2 });
export const date = (t) =>
  t
    ? new Date(
        typeof t === "string" && !/(Z|[+-]\d\d:\d\d)$/.test(t) ? t + "Z" : t,
      ).toLocaleString("en-IN", {
        day: "numeric",
        month: "short",
        year: "numeric",
        hour: "numeric",
        minute: "2-digit",
        timeZone: "Asia/Kolkata",
      }) + " IST"
    : "";
export function notify(message) {
  window.dispatchEvent(new CustomEvent("toast", { detail: message }));
}
let token = "";
export function session(value) {
  token = value;
}
export async function api(path, method = "GET", data, signal) {
  const res = await fetch("/api/" + path, {
    method,
    headers: {
      ...(token ? { Authorization: "Bearer " + token } : {}),
      ...(data ? { "Content-Type": "application/json" } : {}),
    },
    body: data ? JSON.stringify(data) : undefined,
    signal,
  });
  if (res.status === 401 && token) {
    token = "";
    window.dispatchEvent(new Event("expired"));
  }
  if (res.ok && path.endsWith("/download")) return res.blob();
  const raw = await res.text();
  let obj;
  try {
    obj = raw ? JSON.parse(raw) : null;
  } catch {
    throw Error("Unable to reach EasyTicket. Check the server.");
  }
  if (!res.ok)
    throw Error(
      obj?.message ||
        {
          401: "Please sign in again",
          403: "This action is restricted",
          409: "This item changed. Please refresh.",
        }[res.status] ||
        "Request failed (" + res.status + ")",
    );
  return obj;
}
export function useData(path, ms = 0) {
  const [state, set] = useState({}),
    [tick, refresh] = useState(0);
  const { revision } = useApp();
  useEffect(() => {
    if (!path) {
      set({});
      return;
    }
    const ctl = new AbortController();
    let timer;
    async function load() {
      try {
        const data = await api(path, "GET", null, ctl.signal);
        if (!ctl.signal.aborted) set({ path, data, loaded: Date.now() });
      } catch (e) {
        if (!ctl.signal.aborted) set({ path, error: e.message });
      } finally {
        if (ms && !ctl.signal.aborted) timer = setTimeout(load, ms);
      }
    }
    load();
    return () => {
      clearTimeout(timer);
      ctl.abort();
    };
  }, [path, ms, tick, revision]);
  return {
    ...(state.path === path ? state : {}),
    reload: () => refresh((n) => n + 1),
  };
}
export function Load({ state, children }) {
  if (state.error)
    return (
      <div className="panel" role="alert">
        {state.error} <button onClick={state.reload}>Retry</button>
      </div>
    );
  if (state.data == null)
    return <div className="skeleton" aria-label="Loading" />;
  return children(state.data);
}
export function Action({ run, children, ...props }) {
  const [busy, set] = useState(false);
  return (
    <button
      {...props}
      disabled={busy || props.disabled}
      onClick={async () => {
        set(true);
        try {
          await run();
        } catch (e) {
          notify(e.message);
        } finally {
          set(false);
        }
      }}
    >
      {busy ? "Please wait…" : children}
    </button>
  );
}
export function Form({
  submit,
  children,
  label = "Save",
  className = "",
  ...props
}) {
  const [busy, set] = useState(false);
  return (
    <form
      className={"stack " + className}
      {...props}
      onSubmit={async (e) => {
        e.preventDefault();
        if (busy) return;
        set(true);
        const form = e.currentTarget;
        try {
          await submit(Object.fromEntries(new FormData(form)), form);
        } catch (err) {
          notify(err.message);
        } finally {
          set(false);
        }
      }}
    >
      {children}
      <button disabled={busy}>{busy ? "Working…" : label}</button>
    </form>
  );
}
export function Field({ name, label, type = "text", options, ...props }) {
  return (
    <label>
      {label || name.replace(/[A-Z]/g, (x) => " " + x)}
      {options ? (
        <select required name={name} {...props}>
          {options.map((x) => (
            <option key={x.id ?? x} value={x.id ?? x}>
              {x.name ?? x}
            </option>
          ))}
        </select>
      ) : (
        <input name={name} required type={type} {...props} />
      )}
    </label>
  );
}
export function Guard({ role, children }) {
  const { me } = useApp(),
    l = useLocation();
  if (!me)
    return (
      <Navigate replace to="/login" state={{ back: l.pathname + l.search }} />
    );
  if (role && me.role !== role && !(role === "STAFF" && me.role !== "CUSTOMER"))
    return <Navigate to="/" replace />;
  return children;
}
export class Boundary extends React.Component {
  state = { failed: false };
  static getDerivedStateFromError() {
    return { failed: true };
  }
  render() {
    return this.state.failed ? (
      <div className="panel">
        Something went wrong. <a href="/">Return home</a>
      </div>
    ) : (
      this.props.children
    );
  }
}
export function Toast() {
  const [msg, set] = useState("");
  useEffect(() => {
    let timer;
    const listener = (e) => {
      set(e.detail);
      clearTimeout(timer);
      timer = setTimeout(() => set(""), 4400);
    };
    window.addEventListener("toast", listener);
    return () => {
      window.removeEventListener("toast", listener);
      clearTimeout(timer);
    };
  }, []);
  return msg ? (
    <div className="toast" role="status" onClick={() => set("")}>
      {msg}
    </div>
  ) : null;
}
export function Empty({ children }) {
  return <p className="panel muted">{children || "Nothing here yet."}</p>;
}
