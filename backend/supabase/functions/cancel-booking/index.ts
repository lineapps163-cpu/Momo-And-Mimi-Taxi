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

  const url = Deno.env.get("SUPABASE_URL");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!url || !anonKey || !serviceKey) return json({ error: "Server is not configured" }, 500);

  const authorization = request.headers.get("Authorization");
  if (!authorization?.startsWith("Bearer ")) return json({ error: "Sign-in required" }, 401);
  const authClient = createClient(url, anonKey, { auth: { persistSession: false, autoRefreshToken: false } });
  const { data: authData, error: authError } = await authClient.auth.getUser(authorization.slice(7));
  if (authError || !authData.user) return json({ error: "Invalid session" }, 401);

  let body: { booking_id?: unknown };
  try { body = await request.json(); } catch { return json({ error: "Invalid JSON body" }, 400); }
  if (typeof body.booking_id !== "string") return json({ error: "booking_id is required" }, 400);

  const admin = createClient(url, serviceKey, { auth: { persistSession: false, autoRefreshToken: false } });
  const { data: booking, error: readError } = await admin
    .from("bookings")
    .select("id,passenger_id,status")
    .eq("id", body.booking_id)
    .maybeSingle();

  if (readError || !booking) return json({ error: "Booking not found" }, 404);
  if (booking.passenger_id !== authData.user.id) return json({ error: "This booking does not belong to you" }, 403);
  if (!["SEARCHING", "DRIVER_ASSIGNED", "DRIVER_ARRIVING"].includes(booking.status)) {
    return json({ error: "This booking can no longer be cancelled in the app" }, 409);
  }

  const { data: updated, error: updateError } = await admin
    .from("bookings")
    .update({ status: "CANCELLED", cancelled_at: new Date().toISOString(), updated_at: new Date().toISOString() })
    .eq("id", booking.id)
    .eq("passenger_id", authData.user.id)
    .eq("status", booking.status)
    .select("id,status,cancelled_at")
    .maybeSingle();

  if (updateError) return json({ error: "Unable to cancel booking" }, 400);
  if (!updated) return json({ error: "Booking changed; refresh and try again" }, 409);

  const { error: eventError } = await admin.from("trip_events").insert({
    booking_id: booking.id,
    actor_id: authData.user.id,
    event_type: "CANCELLED",
    details: { previous_status: booking.status },
  });
  if (eventError) return json({ error: "Booking cancelled, but event logging failed" }, 500);
  return json({ booking: updated });
});
