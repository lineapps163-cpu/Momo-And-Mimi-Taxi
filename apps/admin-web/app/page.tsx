"use client";

import { FormEvent, useCallback, useEffect, useMemo, useState } from "react";
import { createClient, SupabaseClient } from "@supabase/supabase-js";

type Booking = {
  id: string; status: string; pickup_label: string; destination_label: string;
  estimated_fare_mmk: number | null; requested_at: string; passenger_id: string;
  driver_id: string | null;
};
type Driver = {
  user_id: string; review_status: string; is_online: boolean; rating: number;
  completed_trips: number; created_at: string;
};
type Passenger = { id: string; display_name: string; phone_e164: string | null; created_at: string };
type Section = "overview" | "bookings" | "drivers" | "passengers" | "settings";

const nav: { id: Section; label: string; icon: string }[] = [
  { id: "overview", label: "ခြုံငုံသုံးသပ်ချက်", icon: "⌂" },
  { id: "bookings", label: "ခရီးစဉ်များ", icon: "↗" },
  { id: "drivers", label: "ယာဉ်မောင်းများ", icon: "♙" },
  { id: "passengers", label: "ခရီးသည်များ", icon: "♧" },
  { id: "settings", label: "စနစ်အခြေအနေ", icon: "⚙" },
];

const statusText: Record<string, string> = {
  SEARCHING: "ယာဉ်မောင်းရှာဖွေနေ",
  DRIVER_ASSIGNED: "ယာဉ်မောင်းသတ်မှတ်ပြီး",
  DRIVER_ARRIVING: "လာရောက်နေ",
  DRIVER_ARRIVED: "ရောက်ရှိပြီ",
  TRIP_STARTED: "ခရီးစဉ်စတင်",
  TRIP_COMPLETED: "ပြီးဆုံး",
  PAYMENT_COMPLETED: "ငွေပေးချေပြီး",
  CANCELLED: "ပယ်ဖျက်",
  NO_DRIVER_FOUND: "ယာဉ်မောင်းမတွေ့",
  PAYMENT_FAILED: "ငွေပေးချေမှုမအောင်မြင်",
};

function money(value: number | null | undefined) {
  return value == null ? "—" : new Intl.NumberFormat("en-US", { maximumFractionDigits: 0 }).format(value) + " MMK";
}
function shortId(value: string) { return value.slice(0, 8).toUpperCase(); }
function maskPhone(value: string | null) {
  if (!value) return "—";
  return value.length > 4 ? value.slice(0, Math.min(4, value.length - 3)) + "•••" + value.slice(-3) : "••••";
}
function dateText(value: string) {
  return new Intl.DateTimeFormat("my-MM", { dateStyle: "medium", timeStyle: "short" }).format(new Date(value));
}

export default function DashboardPage() {
  const url = process.env.NEXT_PUBLIC_SUPABASE_URL;
  const anonKey = process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY;
  const supabase = useMemo<SupabaseClient | null>(() => {
    if (!url || !anonKey || url.includes("YOUR_PROJECT_REF") || anonKey.includes("YOUR_")) return null;
    return createClient(url, anonKey);
  }, [url, anonKey]);

  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [sessionReady, setSessionReady] = useState(false);
  const [userEmail, setUserEmail] = useState("");
  const [authorized, setAuthorized] = useState(false);
  const [section, setSection] = useState<Section>("overview");
  const [bookings, setBookings] = useState<Booking[]>([]);
  const [drivers, setDrivers] = useState<Driver[]>([]);
  const [passengers, setPassengers] = useState<Passenger[]>([]);
  const [passengerCount, setPassengerCount] = useState<number | null>(null);
  const [driverCount, setDriverCount] = useState<number | null>(null);
  const [bookingCount, setBookingCount] = useState<number | null>(null);
  const [search, setSearch] = useState("");
  const [loading, setLoading] = useState(false);
  const [busyDriver, setBusyDriver] = useState("");
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [updatedAt, setUpdatedAt] = useState("");

  const refresh = useCallback(async () => {
    if (!supabase) return;
    setLoading(true);
    setError("");
    const [bookingRows, driverRows, passengerRows, passengerTotal, driverTotal, bookingTotal] = await Promise.all([
      supabase.from("bookings").select("id,status,pickup_label,destination_label,estimated_fare_mmk,requested_at,passenger_id,driver_id").order("requested_at", { ascending: false }).limit(50),
      supabase.from("driver_profiles").select("user_id,review_status,is_online,rating,completed_trips,created_at").order("created_at", { ascending: false }).limit(50),
      supabase.from("profiles").select("id,display_name,phone_e164,created_at").order("created_at", { ascending: false }).limit(100),
      supabase.from("profiles").select("id", { count: "exact", head: true }),
      supabase.from("driver_profiles").select("user_id", { count: "exact", head: true }),
      supabase.from("bookings").select("id", { count: "exact", head: true }),
    ]);
    const firstError = bookingRows.error || driverRows.error || passengerRows.error || passengerTotal.error || driverTotal.error || bookingTotal.error;
    if (firstError) setError(firstError.message);
    setBookings((bookingRows.data ?? []) as Booking[]);
    setDrivers((driverRows.data ?? []) as Driver[]);
    setPassengers((passengerRows.data ?? []) as Passenger[]);
    setPassengerCount(passengerTotal.count ?? null);
    setDriverCount(driverTotal.count ?? null);
    setBookingCount(bookingTotal.count ?? null);
    setUpdatedAt(new Date().toLocaleTimeString());
    setLoading(false);
  }, [supabase]);

  useEffect(() => {
    if (!supabase) { setSessionReady(true); return; }
    let alive = true;
    supabase.auth.getSession().then(async ({ data }) => {
      if (!alive) return;
      const user = data.session?.user;
      setUserEmail(user?.email ?? "");
      if (user) {
        const { data: adminRow } = await supabase.from("admin_users").select("role").eq("user_id", user.id).maybeSingle();
        if (alive) setAuthorized(!!adminRow);
      }
      setSessionReady(true);
    });
    const { data: listener } = supabase.auth.onAuthStateChange((_event, session) => {
      setUserEmail(session?.user?.email ?? "");
      if (!session) { setAuthorized(false); return; }
      // The allow-list is rechecked below through the authenticated table policy.
      setTimeout(async () => {
        const { data: adminRow } = await supabase.from("admin_users").select("role").eq("user_id", session.user.id).maybeSingle();
        setAuthorized(!!adminRow);
      }, 0);
    });
    return () => { alive = false; listener.subscription.unsubscribe(); };
  }, [supabase]);

  useEffect(() => {
    if (!authorized || !supabase) return;
    void refresh();
    const channel = supabase.channel("admin-live-operations")
      .on("postgres_changes", { event: "*", schema: "public", table: "bookings" }, () => void refresh())
      .on("postgres_changes", { event: "*", schema: "public", table: "driver_profiles" }, () => void refresh())
      .subscribe();
    return () => { void supabase.removeChannel(channel); };
  }, [authorized, supabase, refresh]);

  async function signIn(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!supabase) return;
    setLoading(true); setError("");
    const { error: signInError } = await supabase.auth.signInWithPassword({ email, password });
    if (signInError) setError(signInError.message);
    setLoading(false);
  }

  async function signOut() {
    await supabase?.auth.signOut();
    setAuthorized(false); setUserEmail("");
  }

  async function updateDriver(driverId: string, reviewStatus: "APPROVED" | "REJECTED" | "SUSPENDED") {
    if (!supabase) return;
    setBusyDriver(driverId); setError(""); setNotice("");
    const { data, error: fnError } = await supabase.functions.invoke("admin-update-driver-status", {
      body: { driver_id: driverId, review_status: reviewStatus },
    });
    if (fnError || data?.error) setError(data?.error ?? fnError?.message ?? "လုပ်ဆောင်မှု မအောင်မြင်ပါ။");
    else { setNotice("ယာဉ်မောင်းအခြေအနေကို အောင်မြင်စွာ ပြောင်းလဲပြီးပါပြီ။"); await refresh(); }
    setBusyDriver("");
  }

  const filteredBookings = bookings.filter((item) =>
    [item.id, item.pickup_label, item.destination_label, item.status].join(" ").toLowerCase().includes(search.toLowerCase())
  );
  const filteredDrivers = drivers.filter((item) =>
    [item.user_id, item.review_status, item.is_online ? "online" : "offline"].join(" ").toLowerCase().includes(search.toLowerCase())
  );
  const filteredPassengers = passengers.filter((item) =>
    [item.display_name, item.phone_e164 ?? "", item.id].join(" ").toLowerCase().includes(search.toLowerCase())
  );
  const pendingDrivers = drivers.filter((driver) => driver.review_status === "PENDING").length;
  const activeTrips = bookings.filter((booking) => ["DRIVER_ASSIGNED", "DRIVER_ARRIVING", "DRIVER_ARRIVED", "TRIP_STARTED"].includes(booking.status)).length;
  const totalFare = bookings.reduce((sum, booking) => sum + (Number(booking.estimated_fare_mmk) || 0), 0);

  if (!sessionReady) return <main className="boot-screen"><div className="loader-mark">M<span>✦</span></div><p>Operations Center ကို ဖွင့်နေပါတယ်…</p></main>;

  if (!supabase) return (
    <main className="auth-wrap">
      <section className="auth-card">
        <div className="brand-lockup"><div className="brand-symbol">M<span>✦</span></div><div><b>MOMO & MIMI</b><small>TAXI OPERATIONS</small></div></div>
        <span className="eyebrow">ADMIN CONSOLE · SETUP REQUIRED</span>
        <h1>စနစ်ချိတ်ဆက်ရန် လိုအပ်ပါသည်</h1>
        <p>Admin Dashboard ကို Supabase project နှင့် ချိတ်ဆက်ရန် environment variables များကို သတ်မှတ်ပါ။</p>
        <div className="setup-list"><code>NEXT_PUBLIC_SUPABASE_URL</code><code>NEXT_PUBLIC_SUPABASE_ANON_KEY</code></div>
        <p className="fine-print">Service-role key ကို Browser သို့မဟုတ် NEXT_PUBLIC_ variable ထဲတွင် မထည့်ပါနှင့်။</p>
      </section>
    </main>
  );

  if (!userEmail || !authorized) return (
    <main className="auth-wrap">
      <section className="auth-card">
        <div className="brand-lockup"><div className="brand-symbol">M<span>✦</span></div><div><b>MOMO & MIMI</b><small>TAXI OPERATIONS</small></div></div>
        <span className="eyebrow">SECURE ADMIN ACCESS</span>
        <h1>{userEmail ? "Admin ခွင့်ပြုချက် မရှိပါ" : "ပြန်လည်ကြိုဆိုပါတယ်"}</h1>
        <p>{userEmail ? "ဤအကောင့်ကို admin_users allow-list ထဲတွင် ထည့်သွင်းထားခြင်း မရှိပါ။" : "စီမံခန့်ခွဲရေးအကောင့်ဖြင့် ဝင်ရောက်ပါ။"}</p>
        {!userEmail ? <form onSubmit={signIn} className="login-form">
          <label>Email address<input type="email" autoComplete="username" required value={email} onChange={(e) => setEmail(e.target.value)} placeholder="admin@example.com"/></label>
          <label>Password<input type="password" autoComplete="current-password" required value={password} onChange={(e) => setPassword(e.target.value)} placeholder="••••••••••••"/></label>
          <button className="primary-btn" disabled={loading}>{loading ? "ဝင်ရောက်နေသည်…" : "Secure sign in"}</button>
        </form> : <button className="primary-btn" onClick={signOut}>အခြားအကောင့်ဖြင့် ဝင်ရန်</button>}
        {error && <div className="alert error">{error}</div>}
        <p className="fine-print">Admin အကောင့်ကို Supabase Auth တွင် ဖန်တီးပြီး admin_users table ထဲသို့ သီးခြားခွင့်ပြုရပါမည်။</p>
      </section>
    </main>
  );

  return (
    <main className="admin-shell">
      <aside className="sidebar">
        <div className="brand-lockup"><div className="brand-symbol">M<span>✦</span></div><div><b>MOMO & MIMI</b><small>TAXI OPERATIONS</small></div></div>
        <div className="side-caption">WORKSPACE</div>
        <nav>{nav.map((item) => <button key={item.id} className={section === item.id ? "nav-item active" : "nav-item"} onClick={() => { setSection(item.id); setSearch(""); }}><span className="nav-icon">{item.icon}</span>{item.label}{item.id === "drivers" && pendingDrivers > 0 && <em>{pendingDrivers}</em>}</button>)}</nav>
        <div className="sidebar-bottom"><div className="secure-dot"/> Secure workspace <span>Myanmar · MMK</span></div>
      </aside>

      <section className="main-area">
        <header className="topbar">
          <div className="mobile-brand">MOMO & MIMI <span>ADMIN</span></div>
          <div className="breadcrumb">Workspace <span>/</span> {nav.find((item) => item.id === section)?.label}</div>
          <div className="top-actions"><span className="live-indicator"><i/> Connected</span><button className="icon-btn" onClick={() => void refresh()} aria-label="Refresh data">↻</button><button className="profile-chip" onClick={signOut}><span className="avatar">{userEmail.slice(0,1).toUpperCase()}</span><span>{userEmail}</span><b>⌄</b></button></div>
        </header>

        <div className="page-content">
          <div className="page-heading">
            <div><span className="eyebrow">OPERATIONS CENTER / MYANMAR</span><h1>{section === "overview" ? "လုပ်ငန်းအခြေအနေ" : nav.find((item) => item.id === section)?.label}</h1><p>ခရီးသည်၊ ယာဉ်မောင်းနှင့် ခရီးစဉ်လုပ်ငန်းများကို တစ်နေရာတည်းမှ စီမံခန့်ခွဲပါ။</p></div>
            <div className="heading-actions"><span className="updated-label">{updatedAt ? "နောက်ဆုံးပြင်ဆင်ချိန် " + updatedAt : "Live data"}</span><button className="secondary-btn" onClick={() => void refresh()} disabled={loading}>{loading ? "စစ်ဆေးနေ…" : "↻ Refresh"}</button></div>
          </div>

          {error && <div className="alert error">{error}</div>}
          {notice && <div className="alert success">{notice}</div>}

          {section === "overview" && <>
            <div className="welcome-banner"><div><span>GOOD DAY, ADMIN</span><h2>ခရီးလမ်းတိုင်း ပိုမိုကောင်းမွန်စေဖို့။</h2><p>Momo & Mimi Taxi ရဲ့ နေ့စဉ်လုပ်ငန်းတွေကို ဒီနေရာကနေ စောင့်ကြည့်နိုင်ပါတယ်။</p></div><div className="banner-art">🚕<small>MOMO & MIMI</small></div></div>
            <div className="stat-grid">
              <article className="stat-card"><div className="stat-top"><span>ခရီးစဉ်စုစုပေါင်း</span><i className="stat-icon peach">↗</i></div><strong>{bookingCount ?? "—"}</strong><small>Database ထဲရှိ booking များ</small></article>
              <article className="stat-card"><div className="stat-top"><span>ခရီးသည်အကောင့်</span><i className="stat-icon lavender">♧</i></div><strong>{passengerCount ?? "—"}</strong><small>မှတ်ပုံတင်ထားသော profiles</small></article>
              <article className="stat-card"><div className="stat-top"><span>ယာဉ်မောင်း</span><i className="stat-icon mint">♙</i></div><strong>{driverCount ?? "—"}</strong><small>{pendingDrivers} ခု စစ်ဆေးရန်ကျန်</small></article>
              <article className="stat-card"><div className="stat-top"><span>လုပ်ဆောင်နေသောခရီးစဉ်</span><i className="stat-icon blue">◎</i></div><strong>{activeTrips}</strong><small>လက်ရှိ active trips</small></article>
            </div>
            <div className="content-grid">
              <section className="surface-card recent-card">
                <div className="section-head"><div><h2>နောက်ဆုံးခရီးစဉ်များ</h2><p>နောက်ဆုံးတင်ထားသော booking ၅ ခု</p></div><button className="text-btn" onClick={() => setSection("bookings")}>အားလုံးကြည့်ရန် →</button></div>
                <BookingTable rows={bookings.slice(0,5)}/>
              </section>
              <section className="surface-card attention-card">
                <div className="section-head"><div><h2>အာရုံစိုက်ရန်</h2><p>လုပ်ဆောင်ရန်ကျန်ရှိသောအရာများ</p></div><span className="attention-count">{pendingDrivers}</span></div>
                {pendingDrivers ? <><div className="attention-item"><span className="attention-icon">♙</span><div><b>ယာဉ်မောင်းစစ်ဆေးရန်</b><small>{pendingDrivers} ဦး၏ အကောင့်များကို စစ်ဆေးပါ။</small></div></div><button className="primary-btn compact" onClick={() => setSection("drivers")}>စစ်ဆေးရန် →</button></> : <div className="empty-mini"><span>✓</span><b>လက်ရှိ စစ်ဆေးရန်မရှိပါ</b><small>ယာဉ်မောင်းလျှောက်လွှာအသစ်များ ရောက်လာပါက ဒီနေရာတွင် ပြပါမည်။</small></div>}
                <div className="mini-summary"><span>ပြသထားသော ခရီးစဉ်ခန့်မှန်းတန်ဖိုး</span><b>{money(totalFare)}</b><small>နောက်ဆုံးဖတ်ထားသော booking ၅၀ ခုအပေါ် အခြေခံထားသည်။</small></div>
              </section>
            </div>
          </>}

          {section === "bookings" && <section className="surface-card full-card"><div className="section-head"><div><h2>ခရီးစဉ်စီမံခန့်ခွဲမှု</h2><p>Booking အသစ်များနှင့် လက်ရှိခရီးစဉ်အခြေအနေများ</p></div><span className="record-count">{filteredBookings.length} records</span></div><div className="toolbar"><input value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Booking ID၊ နေရာ၊ status ဖြင့်ရှာရန်…"/></div><BookingTable rows={filteredBookings}/></section>}

          {section === "drivers" && <section className="surface-card full-card"><div className="section-head"><div><h2>ယာဉ်မောင်းစီမံခန့်ခွဲမှု</h2><p>Driver application နှင့် အတည်ပြုမှု</p></div><span className="record-count">{filteredDrivers.length} drivers</span></div><div className="toolbar"><input value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Driver ID သို့မဟုတ် status ဖြင့်ရှာရန်…"/></div><div className="driver-list">{filteredDrivers.map((driver) => <article className="driver-row" key={driver.user_id}><div className="driver-avatar">♙</div><div className="driver-main"><b>Driver {shortId(driver.user_id)}</b><small>{driver.completed_trips} ခရီးစဉ် · ★ {Number(driver.rating || 0).toFixed(1)} · {driver.is_online ? "Online" : "Offline"}</small></div><StatusPill value={driver.review_status}/><div className="driver-actions">{driver.review_status === "PENDING" && <><button className="approve-btn" disabled={busyDriver === driver.user_id} onClick={() => void updateDriver(driver.user_id,"APPROVED")}>Approve</button><button className="reject-btn" disabled={busyDriver === driver.user_id} onClick={() => void updateDriver(driver.user_id,"REJECTED")}>Reject</button></>}{driver.review_status === "APPROVED" && <button className="reject-btn" disabled={busyDriver === driver.user_id} onClick={() => void updateDriver(driver.user_id,"SUSPENDED")}>Suspend</button>}</div></article>)}{!filteredDrivers.length && <div className="empty-state">ယာဉ်မောင်းအချက်အလက် မရှိသေးပါ။</div>}</div></section>}

          {section === "passengers" && <section className="surface-card full-card"><div className="section-head"><div><h2>ခရီးသည်အကောင့်များ</h2><p>လတ်တလော profile ၁၀၀ ခု · ဖုန်းနံပါတ်များကို အကာအကွယ်ပြုထားသည်</p></div><span className="record-count">{passengerCount ?? "—"} accounts</span></div><div className="toolbar"><input value={search} onChange={(e) => setSearch(e.target.value)} placeholder="အမည်၊ ဖုန်း သို့မဟုတ် ID ဖြင့်ရှာရန်…"/></div><div className="table-scroll"><table className="data-table"><thead><tr><th>PASSENGER</th><th>ဖုန်းနံပါတ်</th><th>အကောင့်ဖွင့်ချိန်</th></tr></thead><tbody>{filteredPassengers.map((person) => <tr key={person.id}><td><b>{person.display_name || "အမည်မထည့်ရသေး"}</b><small>{shortId(person.id)}</small></td><td>{maskPhone(person.phone_e164)}</td><td>{dateText(person.created_at)}</td></tr>)}</tbody></table>{!filteredPassengers.length && <div className="empty-state">ခရီးသည် profile မတွေ့ပါ။</div>}</div></section>}

          {section === "settings" && <section className="surface-card full-card"><div className="section-head"><div><h2>စနစ်အခြေအနေ</h2><p>ချိတ်ဆက်ထားသောဝန်ဆောင်မှုများ</p></div><span className="record-count">Environment</span></div><div className="system-list"><SystemRow title="Supabase Authentication" detail="Admin session and allow-list" state="Connected"/><SystemRow title="PostgreSQL Data API" detail="RLS-protected operational reads" state="Connected"/><SystemRow title="Realtime" detail="Booking and driver profile updates" state="Subscribed"/><SystemRow title="Google Maps Platform" detail="Map tiles, geocoding, routes" state="Not configured"/><SystemRow title="Firebase Cloud Messaging" detail="Push notifications" state="Not configured"/><SystemRow title="Myanmar payment gateways" detail="Cash-first launch; integrations pending" state="Not configured"/></div><p className="fine-print">Service status သည် ဤ Dashboard မှ စစ်ဆေးနိုင်သော configuration အခြေအနေကိုသာ ဖော်ပြသည်။</p></section>}
          <footer className="page-footer">© 2026 Momo & Mimi Taxi <span>Secure operations · Myanmar</span></footer>
        </div>
      </section>
    </main>
  );
}

function BookingTable({ rows }: { rows: Booking[] }) {
  if (!rows.length) return <div className="empty-state">Booking မှတ်တမ်း မရှိသေးပါ။ Backend မှ အချက်အလက်ရောက်လာပါက ဒီနေရာတွင် ပြသပါမည်။</div>;
  return <div className="table-scroll"><table className="data-table"><thead><tr><th>BOOKING</th><th>ခရီးစဉ်</th><th>အခြေအနေ</th><th>ခန့်မှန်းခ</th><th>တောင်းဆိုချိန်</th></tr></thead><tbody>{rows.map((row) => <tr key={row.id}><td><b>#{shortId(row.id)}</b><small>Passenger {shortId(row.passenger_id)}</small></td><td><div className="route-cell"><span>{row.pickup_label}</span><i>↓</i><span>{row.destination_label}</span></div></td><td><StatusPill value={row.status}/></td><td>{money(row.estimated_fare_mmk)}</td><td>{dateText(row.requested_at)}</td></tr>)}</tbody></table></div>;
}
function StatusPill({ value }: { value: string }) {
  const cls = value === "APPROVED" || value === "TRIP_COMPLETED" || value === "PAYMENT_COMPLETED" ? "good" : value === "PENDING" || value === "SEARCHING" ? "waiting" : value === "REJECTED" || value === "SUSPENDED" || value === "CANCELLED" ? "bad" : "neutral";
  return <span className={"status-pill " + cls}>{statusText[value] ?? value}</span>;
}
function SystemRow({ title, detail, state }: { title: string; detail: string; state: string }) {
  const ready = state === "Connected" || state === "Subscribed";
  return <div className="system-row"><div><b>{title}</b><small>{detail}</small></div><span className={ready ? "system-state ready" : "system-state"}><i/>{state}</span></div>;
}
