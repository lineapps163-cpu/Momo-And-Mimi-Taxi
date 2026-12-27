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

  const allowedStatuses = ["DRIVER_ARRIVING", "DRIVER_ARRIVED", "TRIP_STARTED", "TRIP_COMPLETED"];
  if (!allowedStatuses.includes(body.next_status)) {
    return json({ error: "Invalid trip status transition" }, 400);
  }

  const admin = createClient(url, serviceKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  });

  // The database RPC locks the booking row, validates driver ownership and
  // approval, updates the trip and inserts its audit event in one transaction.
  const { data: updated, error: transitionError } = await admin.rpc(
    "advance_driver_booking",
    {
      p_booking_id: body.booking_id,
      p_driver_id: authData.user.id,
      p_next_status: body.next_status,
    },
  );

  if (transitionError || !updated) {
    const message = transitionError?.message ?? "Unable to update trip";
    const status = /not assigned|Approved driver/i.test(message) ? 403 : 409;
    return json({ error: status === 403 ? message : "Trip changed or transition is not allowed. Refresh and try again." }, status);
  }

  return json({ booking: updated });
});
