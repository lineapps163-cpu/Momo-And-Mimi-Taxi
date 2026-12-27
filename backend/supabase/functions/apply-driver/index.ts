import { createClient } from "npm:@supabase/supabase-js@2.49.1";

const headers = {
  "Access-Control-Allow-Origin": Deno.env.get("APP_ALLOWED_ORIGIN") ?? "https://localhost",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), {
  status, headers: { ...headers, "Content-Type": "application/json" },
});

Deno.serve(async (request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers });
  if (request.method !== "POST") return json({ error: "Method not allowed" }, 405);
  const url = Deno.env.get("SUPABASE_URL");
  const anon = Deno.env.get("SUPABASE_ANON_KEY");
  const service = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!url || !anon || !service) return json({ error: "Server is not configured" }, 500);
  const authorization = request.headers.get("Authorization");
  if (!authorization?.startsWith("Bearer ")) return json({ error: "Sign-in required" }, 401);

  const auth = createClient(url, anon, { auth: { persistSession: false, autoRefreshToken: false } });
  const { data, error } = await auth.auth.getUser(authorization.slice(7));
  if (error || !data.user) return json({ error: "Invalid session" }, 401);

  const admin = createClient(url, service, { auth: { persistSession: false, autoRefreshToken: false } });
  const { data: existing, error: readError } = await admin.from("driver_profiles")
    .select("user_id,review_status,is_online").eq("user_id", data.user.id).maybeSingle();
  if (readError) return json({ error: "Unable to read driver application" }, 500);
  if (existing) return json({ driver: existing, created: false });

  const { data: driver, error: insertError } = await admin.from("driver_profiles")
    .insert({ user_id: data.user.id, review_status: "PENDING", is_online: false })
    .select("user_id,review_status,is_online").single();
  if (insertError || !driver) return json({ error: "Unable to create driver application" }, 400);
  return json({ driver, created: true }, 201);
});
