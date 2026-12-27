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
