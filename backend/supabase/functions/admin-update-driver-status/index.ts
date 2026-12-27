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

  const admin = createClient(url, serviceKey, { auth: { persistSession: false, autoRefreshToken: false } });
  const { data: adminUser, error: adminError } = await admin
    .from("admin_users")
    .select("role")
    .eq("user_id", authData.user.id)
    .maybeSingle();
  if (adminError || !adminUser || !["owner", "admin", "operator"].includes(adminUser.role)) {
    return json({ error: "Admin permission required" }, 403);
  }

  let body: { driver_id?: unknown; review_status?: unknown };
  try { body = await request.json(); } catch { return json({ error: "Invalid JSON body" }, 400); }
  if (typeof body.driver_id !== "string" || !["APPROVED", "REJECTED", "SUSPENDED"].includes(String(body.review_status))) {
    return json({ error: "Valid driver_id and review_status are required" }, 400);
  }

  const driverUpdate: Record<string, unknown> = {
    review_status: body.review_status,
    updated_at: new Date().toISOString(),
  };
  if (body.review_status !== "APPROVED") driverUpdate.is_online = false;

  const { data: updated, error: updateError } = await admin
    .from("driver_profiles")
    .update(driverUpdate)
    .eq("user_id", body.driver_id)
    .select("user_id,review_status,is_online,updated_at")
    .maybeSingle();

  if (updateError || !updated) return json({ error: "Unable to update driver review status" }, 400);
  if (body.review_status !== "APPROVED") {
    await admin.from("driver_locations").delete().eq("driver_id", body.driver_id);
  }
  return json({ driver: updated });
});
