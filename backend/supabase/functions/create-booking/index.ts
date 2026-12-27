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

function isCoordinate(value: unknown, min: number, max: number): value is number {
  return typeof value === "number" && Number.isFinite(value) && value >= min && value <= max;
}

Deno.serve(async (request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (request.method !== "POST") return json({ error: "Method not allowed" }, 405);

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!supabaseUrl || !anonKey || !serviceRoleKey) {
    return json({ error: "Server is not configured" }, 500);
  }

  const authorization = request.headers.get("Authorization");
  if (!authorization?.startsWith("Bearer ")) return json({ error: "Sign-in required" }, 401);
  const token = authorization.slice("Bearer ".length);

  const authClient = createClient(supabaseUrl, anonKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  });
  const { data: authData, error: authError } = await authClient.auth.getUser(token);
  if (authError || !authData.user) return json({ error: "Invalid session" }, 401);

  let body: Record<string, unknown>;
  try {
    body = await request.json();
  } catch {
    return json({ error: "Invalid JSON body" }, 400);
  }

  const pickupLabel = typeof body.pickup_label === "string" ? body.pickup_label.trim() : "";
  const destinationLabel = typeof body.destination_label === "string" ? body.destination_label.trim() : "";
  if (!pickupLabel || !destinationLabel || pickupLabel.length > 180 || destinationLabel.length > 180) {
    return json({ error: "Pickup and destination labels are required (max 180 characters)" }, 400);
  }

  if (
    !isCoordinate(body.pickup_lat, -90, 90) ||
    !isCoordinate(body.pickup_lng, -180, 180) ||
    !isCoordinate(body.destination_lat, -90, 90) ||
    !isCoordinate(body.destination_lng, -180, 180)
  ) {
    return json({ error: "Valid pickup and destination coordinates are required" }, 400);
  }

  const admin = createClient(supabaseUrl, serviceRoleKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  });

  const { data: booking, error: createError } = await admin.rpc("create_passenger_booking", {
    p_passenger_id: authData.user.id,
    p_pickup_label: pickupLabel,
    p_pickup_lat: body.pickup_lat,
    p_pickup_lng: body.pickup_lng,
    p_destination_label: destinationLabel,
    p_destination_lat: body.destination_lat,
    p_destination_lng: body.destination_lng,
  });
  if (createError || !booking) {
    return json({ error: "Unable to create booking request" }, 400);
  }

  // Keep the booking in SEARCHING until a nearby approved driver explicitly accepts it.
  // Driver apps poll get-driver-requests while Online; accept-driver-booking performs
  // the atomic assignment and audit event under the database row locks.
  return json({
    booking: {
      id: booking.id,
      status: booking.status,
      requested_at: booking.requested_at,
      pickup_label: booking.pickup_label,
      destination_label: booking.destination_label,
    },
    dispatch: "WAITING_FOR_DRIVER",
    message: "Booking request sent to nearby online drivers.",
  }, 201);
});
