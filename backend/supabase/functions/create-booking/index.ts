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

  // Fare/ETA are not calculated here yet. Driver matching below uses a recent
  // GPS ping and the database's atomic assignment function.
  const { data: booking, error: insertError } = await admin
    .from("bookings")
    .insert({
      passenger_id: authData.user.id,
      pickup_label: pickupLabel,
      pickup_lat: body.pickup_lat,
      pickup_lng: body.pickup_lng,
      destination_label: destinationLabel,
      destination_lat: body.destination_lat,
      destination_lng: body.destination_lng,
      status: "SEARCHING",
    })
    .select("id,status,requested_at")
    .single();

  if (insertError || !booking) {
    return json({ error: "Unable to create booking request" }, 400);
  }

  const { error: eventError } = await admin.from("trip_events").insert({
    booking_id: booking.id,
    actor_id: authData.user.id,
    event_type: "BOOKING_REQUESTED",
    details: {},
  });
  if (eventError) return json({ error: "Booking created, but event logging failed" }, 500);

  // Dispatch to the nearest recently-seen, approved, online driver.
  // The database function locks both booking and driver rows and rechecks
  // eligibility, so concurrent dispatch attempts cannot double-assign a driver.
  const { data: eligibleDrivers, error: eligibleError } = await admin
    .from("driver_profiles")
    .select("user_id")
    .eq("review_status", "APPROVED")
    .eq("is_online", true)
    .limit(500);

  if (eligibleError) {
    return json({ booking, dispatch: "PENDING", message: "Driver matching is temporarily unavailable." }, 202);
  }

  let assignedBooking: Record<string, unknown> | null = null;
  if (eligibleDrivers?.length) {
    const driverIds = eligibleDrivers.map((driver) => driver.user_id);
    const freshAfter = new Date(Date.now() - 120_000).toISOString();
    const { data: locations, error: locationsError } = await admin
      .from("driver_locations")
      .select("driver_id,latitude,longitude,recorded_at")
      .in("driver_id", driverIds)
      .gte("recorded_at", freshAfter);

    if (locationsError) {
      return json({ booking, dispatch: "PENDING", message: "Driver location lookup is temporarily unavailable." }, 202);
    }

    const distanceKm = (lat1: number, lon1: number, lat2: number, lon2: number) => {
      const radians = (degrees: number) => degrees * Math.PI / 180;
      const dLat = radians(lat2 - lat1);
      const dLon = radians(lon2 - lon1);
      const a = Math.sin(dLat / 2) ** 2 +
        Math.cos(radians(lat1)) * Math.cos(radians(lat2)) * Math.sin(dLon / 2) ** 2;
      return 6371 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    };

    const candidates = (locations ?? [])
      .map((location) => ({
        driverId: location.driver_id,
        distance: distanceKm(
          body.pickup_lat as number,
          body.pickup_lng as number,
          Number(location.latitude),
          Number(location.longitude),
        ),
      }))
      .filter((candidate) => candidate.distance <= 8)
      .sort((a, b) => a.distance - b.distance);

    for (const candidate of candidates) {
      const { data: assigned, error: assignmentError } = await admin.rpc(
        "assign_driver_to_booking",
        { p_booking_id: booking.id, p_driver_id: candidate.driverId },
      );
      if (!assignmentError && assigned) {
        assignedBooking = assigned as Record<string, unknown>;
        break;
      }
    }
  }

  if (!assignedBooking) {
    await admin.from("bookings")
      .update({ status: "NO_DRIVER_FOUND", updated_at: new Date().toISOString() })
      .eq("id", booking.id)
      .eq("status", "SEARCHING");
  }

  const { data: finalBooking } = await admin
    .from("bookings")
    .select("id,status,driver_id,requested_at,assigned_at")
    .eq("id", booking.id)
    .single();

  return json({
    booking: finalBooking ?? booking,
    dispatch: assignedBooking ? "DRIVER_ASSIGNED" : "NO_DRIVER_FOUND",
  });
});
