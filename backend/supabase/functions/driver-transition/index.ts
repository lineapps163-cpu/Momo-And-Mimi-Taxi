import { createClient } from "npm:@supabase/supabase-js@2.49.1";

const corsHeaders = {
  "Access-Control-Allow-Origin": Deno.env.get("APP_ALLOWED_ORIGIN") ?? "https://localhost",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

const allowedNext: Record<string, string[]> = {
  DRIVER_ASSIGNED: ["DRIVER_ARRIVING"],
  DRIVER_ARRIVING: ["DRIVER_ARRIVED"],
  DRIVER_ARRIVED: ["TRIP_STARTED"],
  TRIP_STARTED: ["TRIP_COMPLETED"],
};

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

  let body: { booking_id?: unknown; next_status?: unknown };
  try {
    body = await request.json();
  } catch {
    return json({ error: "Invalid JSON body" }, 400);
  }

  if (typeof body.booking_id !== "string" || typeof body.next_status !== "string") {
    return json({ error: "booking_id and next_status are required" }, 400);
  }

  const admin = createClient(url, serviceKey, { auth: { persistSession: false, autoRefreshToken: false } });

  const { data: driver, error: driverError } = await admin
    .from("driver_profiles")
    .select("review_status")
    .eq("user_id", authData.user.id)
    .maybeSingle();

  if (driverError || !driver || driver.review_status !== "APPROVED") {
    return json({ error: "Approved driver account required" }, 403);
  }

  const { data: booking, error: bookingError } = await admin
    .from("bookings")
    .select("id,driver_id,status")
    .eq("id", body.booking_id)
    .maybeSingle();

  if (bookingError || !booking) return json({ error: "Booking not found" }, 404);
  if (booking.driver_id !== authData.user.id) return json({ error: "This booking is not assigned to you" }, 403);

  const currentStatus = String(booking.status);
  const nextStatus = body.next_status;
  if (!allowedNext[currentStatus]?.includes(nextStatus)) {
    return json({ error: "Invalid trip status transition" }, 409);
  }

  const update: Record<string, unknown> = { status: nextStatus, updated_at: new Date().toISOString() };
  if (nextStatus === "TRIP_STARTED") update.trip_started_at = new Date().toISOString();
  if (nextStatus === "TRIP_COMPLETED") update.trip_completed_at = new Date().toISOString();

  // Compare-and-set protects against two concurrent requests advancing the same trip.
  const { data: updated, error: updateError } = await admin
    .from("bookings")
    .update(update)
    .eq("id", booking.id)
    .eq("driver_id", authData.user.id)
    .eq("status", currentStatus)
    .select("id,status,updated_at")
    .maybeSingle();

  if (updateError) return json({ error: "Unable to update trip status" }, 400);
  if (!updated) return json({ error: "Trip status changed; refresh and try again" }, 409);

  const { error: eventError } = await admin.from("trip_events").insert({
    booking_id: booking.id,
    actor_id: authData.user.id,
    event_type: nextStatus,
    details: { previous_status: currentStatus },
  });

  if (eventError) return json({ error: "Trip updated, but event logging failed" }, 500);
  return json({ booking: updated });
});
