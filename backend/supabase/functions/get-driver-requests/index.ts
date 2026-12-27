import { createClient } from "npm:@supabase/supabase-js@2.49.1";

const corsHeaders = {
  "Access-Control-Allow-Origin": Deno.env.get("APP_ALLOWED_ORIGIN") ?? "https://localhost",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};
function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { ...corsHeaders, "Content-Type": "application/json" } });
}
const radians = (v: number) => v * Math.PI / 180;
function distanceKm(a: number, b: number, c: number, d: number) {
  const dl = radians(c - a), dn = radians(d - b);
  const h = Math.sin(dl / 2) ** 2 + Math.cos(radians(a)) * Math.cos(radians(c)) * Math.sin(dn / 2) ** 2;
  return 6371 * 2 * Math.atan2(Math.sqrt(h), Math.sqrt(1 - h));
}

Deno.serve(async (request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (request.method !== "POST") return json({ error: "Method not allowed" }, 405);
  const url = Deno.env.get("SUPABASE_URL"), anon = Deno.env.get("SUPABASE_ANON_KEY"), service = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!url || !anon || !service) return json({ error: "Server is not configured" }, 500);
  const authorization = request.headers.get("Authorization");
  if (!authorization?.startsWith("Bearer ")) return json({ error: "Sign-in required" }, 401);
  const auth = createClient(url, anon, { auth: { persistSession: false, autoRefreshToken: false } });
  const { data: authData, error: authError } = await auth.auth.getUser(authorization.slice(7));
  if (authError || !authData.user) return json({ error: "Invalid session" }, 401);

  const admin = createClient(url, service, { auth: { persistSession: false, autoRefreshToken: false } });
  const { data: driver, error: driverError } = await admin.from("driver_profiles")
    .select("user_id,review_status,is_online").eq("user_id", authData.user.id).maybeSingle();
  if (driverError) return json({ error: "Unable to read driver status" }, 500);
  if (!driver || driver.review_status !== "APPROVED") return json({ error: "Approved driver account required" }, 403);
  if (!driver.is_online) return json({ requests: [], active_booking: null, message: "Driver is offline" });

  const { data: location, error: locationError } = await admin.from("driver_locations")
    .select("latitude,longitude,recorded_at").eq("driver_id", authData.user.id).maybeSingle();
  if (locationError) return json({ error: "Unable to read driver location" }, 500);
  if (!location || Date.now() - new Date(location.recorded_at).getTime() > 120_000) {
    return json({ requests: [], active_booking: null, message: "Waiting for a fresh GPS location" });
  }

  const { data: active, error: activeError } = await admin.from("bookings")
    .select("id,status,pickup_label,destination_label,pickup_lat,pickup_lng,destination_lat,destination_lng,requested_at")
    .eq("driver_id", authData.user.id)
    .in("status", ["DRIVER_ASSIGNED", "DRIVER_ARRIVING", "DRIVER_ARRIVED", "TRIP_STARTED"])
    .order("requested_at", { ascending: false }).limit(1).maybeSingle();
  if (activeError) return json({ error: "Unable to read active trip" }, 500);

  const { data: pending, error: pendingError } = await admin.from("bookings")
    .select("id,status,pickup_label,destination_label,pickup_lat,pickup_lng,destination_lat,destination_lng,requested_at")
    .eq("status", "SEARCHING").order("requested_at", { ascending: true }).limit(100);
  if (pendingError) return json({ error: "Unable to load booking requests" }, 500);

  const requests = (pending ?? []).map((booking) => ({
    ...booking,
    distance_km: distanceKm(Number(location.latitude), Number(location.longitude), Number(booking.pickup_lat), Number(booking.pickup_lng)),
  })).filter((booking) => booking.distance_km <= 8).sort((a, b) => a.distance_km - b.distance_km).slice(0, 20);

  return json({ requests, active_booking: active ?? null });
});
