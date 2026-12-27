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

  let body: { is_online?: unknown };
  try { body = await request.json(); } catch { return json({ error: "Invalid JSON body" }, 400); }
  if (typeof body.is_online !== "boolean") return json({ error: "is_online must be a boolean" }, 400);

  const admin = createClient(url, serviceKey, { auth: { persistSession: false, autoRefreshToken: false } });
  const { data: driver, error: driverError } = await admin
    .from("driver_profiles")
    .select("review_status")
    .eq("user_id", authData.user.id)
    .maybeSingle();

  if (driverError || !driver) return json({ error: "Driver application not found" }, 404);
  if (driver.review_status !== "APPROVED") return json({ error: "Only approved drivers can go online" }, 403);

  if (!body.is_online) {
    const { data: activeTrip } = await admin
      .from("bookings")
      .select("id")
      .eq("driver_id", authData.user.id)
      .in("status", ["DRIVER_ASSIGNED", "DRIVER_ARRIVING", "DRIVER_ARRIVED", "TRIP_STARTED"])
      .limit(1)
      .maybeSingle();
    if (activeTrip) return json({ error: "Complete or resolve the active trip before going offline" }, 409);
  }

  const { data: updated, error: updateError } = await admin
    .from("driver_profiles")
    .update({ is_online: body.is_online, updated_at: new Date().toISOString() })
    .eq("user_id", authData.user.id)
    .select("user_id,is_online,review_status")
    .single();

  if (updateError || !updated) return json({ error: "Unable to update availability" }, 400);
  if (!body.is_online) await admin.from("driver_locations").delete().eq("driver_id", authData.user.id);
  return json({ driver: updated });
});
