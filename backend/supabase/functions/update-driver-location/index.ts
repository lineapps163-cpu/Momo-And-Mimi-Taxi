import { createClient } from "npm:@supabase/supabase-js@2.49.1";

const corsHeaders = {
  "Access-Control-Allow-Origin": Deno.env.get("APP_ALLOWED_ORIGIN") ?? "https://localhost",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { ...corsHeaders, "Content-Type": "application/json" } });
}
function coordinate(value: unknown, min: number, max: number): value is number {
  return typeof value === "number" && Number.isFinite(value) && value >= min && value <= max;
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

  let body: Record<string, unknown>;
  try { body = await request.json(); } catch { return json({ error: "Invalid JSON body" }, 400); }
  if (!coordinate(body.latitude, -90, 90) || !coordinate(body.longitude, -180, 180)) {
    return json({ error: "Valid latitude and longitude are required" }, 400);
  }
  if (body.heading_degrees != null && !coordinate(body.heading_degrees, 0, 360)) {
    return json({ error: "heading_degrees must be between 0 and 360" }, 400);
  }
  if (body.accuracy_meters != null && (!coordinate(body.accuracy_meters, 0, 100000))) {
    return json({ error: "accuracy_meters must be a non-negative number" }, 400);
  }

  const admin = createClient(url, serviceKey, { auth: { persistSession: false, autoRefreshToken: false } });
  const { data: driver, error: driverError } = await admin
    .from("driver_profiles")
    .select("review_status,is_online")
    .eq("user_id", authData.user.id)
    .maybeSingle();

  if (driverError || !driver) return json({ error: "Driver application not found" }, 404);
  if (driver.review_status !== "APPROVED" || !driver.is_online) {
    return json({ error: "Approved and online driver account required" }, 403);
  }

  const { data: location, error: upsertError } = await admin
    .from("driver_locations")
    .upsert({
      driver_id: authData.user.id,
      latitude: body.latitude,
      longitude: body.longitude,
      heading_degrees: body.heading_degrees ?? null,
      accuracy_meters: body.accuracy_meters ?? null,
      recorded_at: new Date().toISOString(),
    }, { onConflict: "driver_id" })
    .select("driver_id,latitude,longitude,recorded_at")
    .single();

  if (upsertError || !location) return json({ error: "Unable to update driver location" }, 400);
  return json({ location });
});
