const metrics = [
  { label: "ခရီးစဉ်စုစုပေါင်း", value: "—", note: "Backend ချိတ်ဆက်ရန် လိုအပ်သည်" },
  { label: "အတည်ပြုပြီး ယာဉ်မောင်း", value: "—", note: "Driver verification မစတင်ရသေးပါ" },
  { label: "ယနေ့ဝင်ငွေ", value: "— MMK", note: "ငွေပေးချေမှုစနစ် မချိတ်ဆက်ရသေးပါ" },
];

export default function DashboardPage() {
  return (
    <main className="shell">
      <aside className="sidebar">
        <div className="brand"><span className="brand-mark">M</span><div><b>MOMO & MIMI</b><small>TAXI OPERATIONS</small></div></div>
        <nav><a className="active">Overview</a><a>Bookings</a><a>Drivers</a><a>Passengers</a><a>Fare rules</a><a>Service zones</a><a>Support</a><a>Settings</a></nav>
        <div className="sidebar-foot">Myanmar Ride-Hailing</div>
      </aside>
      <section className="content">
        <header><div><p className="eyebrow">OPERATIONS CENTER</p><h1>Dashboard overview</h1><p className="muted">မင်္ဂလာပါ။ Momo & Mimi Taxi စီမံခန့်ခွဲရေးစနစ်မှ ကြိုဆိုပါတယ်။</p></div><span className="status">Setup mode</span></header>
        <div className="notice"><b>စတင်တည်ဆောက်ဆဲ</b><span>ဤ dashboard သည် အခြေခံ UI ဖြစ်သည်။ အကောင့်ဝင်ခြင်း၊ database နှင့် live metrics များ မချိတ်ဆက်ရသေးပါ။</span></div>
        <div className="metrics">{metrics.map((item) => <article className="metric" key={item.label}><p>{item.label}</p><strong>{item.value}</strong><small>{item.note}</small></article>)}</div>
        <div className="panel"><div className="panel-head"><div><h2>Recent bookings</h2><p className="muted">နောက်ဆုံးခရီးစဉ်များ</p></div><span className="pill">No live data</span></div><div className="empty"><span>🚕</span><b>ခရီးစဉ်မှတ်တမ်း မရှိသေးပါ</b><p>Supabase backend ချိတ်ဆက်ပြီးမှ booking များကို ဒီနေရာတွင် ပြသပါမည်။</p></div></div>
        <footer>© 2026 Momo & Mimi Taxi · Internal admin interface</footer>
      </section>
    </main>
  );
}
