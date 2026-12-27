import { createClient } from "npm:@supabase/supabase-js@2.49.1";

const corsHeaders = {
  "Access-Control-Allow-Origin": Deno.env.get("APP_ALLOWED_ORIGIN") ?? "https://localhost",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};
function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { ...corsHeaders, "Content-Type": "application/json" } });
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
  let body: { booking_id?: unknown };
  try { body = await request.json(); } catch { return json({ error: "Invalid JSON body" }, 400); }
  if (typeof body.booking_id !== "string" || !/^[0-9a-f-]{36}$/i.test(body.booking_id)) return json({ error: "Valid booking_id is required" }, 400);

  const admin = createClient(url, service, { auth: { persistSession: false, autoRefreshToken: false } });
  const { data: driver, error: driverError } = await admin.from("driver_profiles")
    .select("review_status,is_online").eq("user_id", authData.user.id).maybeSingle();
  if (driverError) return json({ error: "Unable to verify driver status" }, 500);
  if (!driver || driver.review_status !== "APPROVED" || !driver.is_online) {
    return json({ error: "Approved and Online driver status is required" }, 403);
  }

  const { data: currentLocation, error: locationError } = await admin.from("driver_locations")
    .select("latitude,longitude,recorded_at").eq("driver_id", authData.user.id).maybeSingle();
  if (locationError) return json({ error: "Unable to verify driver GPS" }, 500);
  if (!currentLocation || Date.now() - new Date(currentLocation.recorded_at).getTime() > 120_000) {
    return json({ error: "Fresh driver GPS location is required to accept this trip" }, 409);
  }

  const { data: requestedBooking, error: bookingReadError } = await admin.from("bookings")
    .select("id,status,pickup_lat,pickup_lng").eq("id", body.booking_id).maybeSingle();
  if (bookingReadError) return json({ error: "Unable to read booking request" }, 500);
  if (!requestedBooking || requestedBooking.status !== "SEARCHING") {
    return json({ error: "This booking is no longer available" }, 409);
  }

  const toRadians = (value: number) => value * Math.PI / 180;
  const dLat = toRadians(Number(requestedBooking.pickup_lat) - Number(currentLocation.latitude));
  const dLng = toRadians(Number(requestedBooking.pickup_lng) - Number(currentLocation.longitude));
  const lat1 = toRadians(Number(currentLocation.latitude));
  const lat2 = toRadians(Number(requestedBooking.pickup_lat));
  const haversine = Math.sin(dLat / 2) ** 2 + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLng / 2) ** 2;
  const distanceKm = 6371 * 2 * Math.atan2(Math.sqrt(haversine), Math.sqrt(1 - haversine));
  if (distanceKm > 8) return json({ error: "Booking is outside the 8 km pickup radius" }, 409);

  const { data: booking, error } = await admin.rpc("assign_driver_to_booking", {
    p_booking_id: body.booking_id,
    p_driver_id: authData.user.id,
  });
  if (error || !booking) {
    const message = error?.message ?? "Unable to accept booking";
    const status = /not eligible|already has an active trip/i.test(message) ? 409 : 409;
    return json({ error: "ဒီခရီးစဉ်ကို အခြားယာဉ်မောင်းက လက်ခံပြီးဖြစ်နိုင်သည်။ Request အသစ်များကို ပြန်စစ်ပါ။" }, status);
  }
  return json({ booking });
});
