import { createClient } from "npm:@supabase/supabase-js@2.49.1";

const url = Deno.env.get("SUPABASE_URL")!;
const anonKey = Deno.env.get("SUPABASE_ANON_KEY")!;
const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const admin = createClient(url, serviceKey, { auth: { persistSession: false } });
const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json",
};

function reply(status: number, body: unknown) {
  return new Response(JSON.stringify(body), { status, headers: cors });
}
async function sha256(value: string) {
  const bytes = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value));
  return [...new Uint8Array(bytes)].map((b) => b.toString(16).padStart(2, "0")).join("");
}
async function requireUser(req: Request) {
  const header = req.headers.get("Authorization") ?? "";
  const token = header.replace(/^Bearer\s+/i, "");
  if (!token) throw new Error("AUTH_REQUIRED");
  const authClient = createClient(url, anonKey, { auth: { persistSession: false }, global: { headers: { Authorization: `Bearer ${token}` } } });
  const { data, error } = await authClient.auth.getUser(token);
  if (error || !data.user) throw new Error("INVALID_SESSION");
  return data.user;
}
async function requireParent(familyId: string, userId: string) {
  const { data, error } = await admin.from("family_members").select("id,role").eq("family_id", familyId).eq("user_id", userId).eq("role", "parent").maybeSingle();
  if (error || !data) throw new Error("PARENT_ACCESS_REQUIRED");
  return data;
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "POST") return reply(405, { error: "METHOD_NOT_ALLOWED" });
  try {
    const user = await requireUser(req);
    const input = await req.json();
    const action = String(input.action ?? "");

    if (action === "create_family") {
      const name = String(input.name ?? "").trim();
      if (name.length < 1 || name.length > 80) return reply(400, { error: "INVALID_FAMILY_NAME" });
      const now = new Date();
      const trialEnd = new Date(now.getTime() + 10 * 86400000).toISOString();
      const { data: family, error: familyError } = await admin.from("family_groups")
        .insert({ name, created_by: user.id, plan: "pro", trial_started_at: now.toISOString(), trial_ends_at: trialEnd, subscription_status: "trial" })
        .select("id,name,plan,trial_started_at,trial_ends_at,subscription_status").single();
      if (familyError) throw familyError;
      const { error: memberError } = await admin.from("family_members")
        .insert({ family_id: family.id, user_id: user.id, role: "parent", display_name: String(input.display_name ?? "والد").slice(0, 80) });
      if (memberError) {
        await admin.from("family_groups").delete().eq("id", family.id);
        throw memberError;
      }
      return reply(200, { family });
    }

    if (action === "dashboard") {
      const { data: memberships, error } = await admin.from("family_members")
        .select("id,family_id,role,display_name").eq("user_id", user.id);
      if (error) throw error;
      // The service-role client bypasses RLS, so every dashboard query must be
      // scoped here. Only parent memberships receive family-wide information.
      const parentFamilyIds = (memberships ?? [])
        .filter((membership) => membership.role === "parent")
        .map((membership) => membership.family_id);
      if (!parentFamilyIds.length) {
        return reply(200, {
          memberships,
          families: [],
          devices: [],
          schedules: [],
          notifications: [],
          subscriptions: [],
          locations: [],
          usage_summaries: [],
        });
      }
      await admin.from("family_groups").update({ plan: "free", subscription_status: "expired" })
        .in("id", parentFamilyIds).eq("subscription_status", "trial").lt("trial_ends_at", new Date().toISOString());
      const [families, devices, schedules, notifications, subscriptions, locations, usage] = await Promise.all([
        admin.from("family_groups").select("id,name,plan,trial_started_at,trial_ends_at,subscription_status").in("id", parentFamilyIds),
        admin.from("child_devices").select("id,family_id,member_id,device_name,platform,last_seen_at,location_sharing_enabled,usage_sharing_enabled,consented_at,revoked_at").in("family_id", parentFamilyIds),
        admin.from("family_schedules").select("*").in("family_id", parentFamilyIds).order("created_at", { ascending: false }),
        admin.from("family_notifications").select("*").in("family_id", parentFamilyIds).eq("recipient_user_id", user.id).order("created_at", { ascending: false }).limit(50),
        admin.from("family_subscriptions").select("*").in("family_id", parentFamilyIds),
        admin.from("location_points").select("*").in("family_id", parentFamilyIds).order("recorded_at", { ascending: false }).limit(100),
        admin.from("usage_summaries").select("*").in("family_id", parentFamilyIds).order("period_start", { ascending: false }).limit(500),
      ]);
      for (const result of [families, devices, schedules, notifications, subscriptions, locations, usage]) {
        if (result.error) throw result.error;
      }
      return reply(200, {
        memberships,
        families: families.data,
        devices: devices.data,
        schedules: schedules.data,
        notifications: notifications.data,
        subscriptions: subscriptions.data,
        locations: locations.data,
        usage_summaries: usage.data,
      });
    }

    if (action === "create_pairing_code") {
      const familyId = String(input.family_id ?? "");
      await requireParent(familyId, user.id);
      const random = new Uint32Array(1);
      crypto.getRandomValues(random);
      const code = String(random[0] % 1000000).padStart(6, "0");
      const expiresAt = new Date(Date.now() + 10 * 60 * 1000).toISOString();
      const { error } = await admin.from("device_pairing_codes").insert({
        family_id: familyId, code_hash: await sha256(code), created_by: user.id, expires_at: expiresAt,
      });
      if (error) throw error;
      return reply(200, { code, expires_at: expiresAt });
    }

    if (action === "redeem_pairing_code") {
      const code = String(input.code ?? "").trim();
      const childName = String(input.child_name ?? "").trim();
      const deviceName = String(input.device_name ?? "Android").trim().slice(0, 80);
      if (input.consent !== true) return reply(400, { error: "EXPLICIT_CONSENT_REQUIRED" });
      if (!/^\d{6}$/.test(code) || childName.length < 1 || childName.length > 80) return reply(400, { error: "INVALID_PAIRING_INPUT" });
      const { data: pairing, error: findError } = await admin.from("device_pairing_codes")
        .select("id,family_id,created_by,expires_at,consumed_at").eq("code_hash", await sha256(code))
        .is("consumed_at", null).gt("expires_at", new Date().toISOString()).maybeSingle();
      if (findError) throw findError;
      if (!pairing) return reply(400, { error: "PAIRING_CODE_INVALID_OR_EXPIRED" });
      const { data: claimed, error: claimError } = await admin.from("device_pairing_codes")
        .update({ consumed_at: new Date().toISOString() }).eq("id", pairing.id).is("consumed_at", null)
        .select("id").maybeSingle();
      if (claimError) throw claimError;
      if (!claimed) return reply(409, { error: "PAIRING_CODE_ALREADY_USED" });
      const { data: member, error: memberError } = await admin.from("family_members")
        .insert({ family_id: pairing.family_id, user_id: user.id, role: "child", display_name: childName })
        .select("id").single();
      if (memberError) throw memberError;
      const { data: device, error: deviceError } = await admin.from("child_devices")
        .insert({ family_id: pairing.family_id, member_id: member.id, device_name: deviceName, platform: "android", consented_at: new Date().toISOString() })
        .select("id,family_id,member_id,device_name,platform,consented_at").single();
      if (deviceError) throw deviceError;
      await admin.from("family_notifications").insert({
        family_id: pairing.family_id, recipient_user_id: pairing.created_by ?? user.id,
        event_type: "child_connected", title: "اتصال دستگاه جدید",
        body: `دستگاه ${deviceName} با تأیید کاربر متصل شد.`,
      });
      return reply(200, { device });
    }

    if (action === "upload_location") {
      const deviceId = String(input.device_id ?? "");
      const { data: device, error } = await admin.from("child_devices").select("id,family_id,member_id,location_sharing_enabled,revoked_at").eq("id", deviceId).maybeSingle();
      if (error || !device || device.revoked_at) return reply(404, { error: "DEVICE_NOT_FOUND" });
      const owner = await admin.from("family_members").select("id").eq("id", device.member_id).eq("user_id", user.id).maybeSingle();
      if (!owner.data) return reply(403, { error: "DEVICE_OWNER_REQUIRED" });
      if (!device.location_sharing_enabled) return reply(403, { error: "LOCATION_SHARING_NOT_ENABLED" });
      const latitude = Number(input.latitude), longitude = Number(input.longitude);
      if (!Number.isFinite(latitude) || latitude < -90 || latitude > 90 || !Number.isFinite(longitude) || longitude < -180 || longitude > 180) return reply(400, { error: "INVALID_COORDINATES" });
      const { data, error: saveError } = await admin.from("location_points").insert({
        family_id: device.family_id, device_id: deviceId, latitude, longitude,
        accuracy_m: Number.isFinite(Number(input.accuracy_m)) ? Number(input.accuracy_m) : null,
        recorded_at: input.recorded_at ?? new Date().toISOString(),
      }).select("id,recorded_at").single();
      if (saveError) throw saveError;
      await admin.from("child_devices").update({ last_seen_at: new Date().toISOString() }).eq("id", deviceId);
      return reply(200, { location: data });
    }

    if (action === "upload_usage") {
      const deviceId = String(input.device_id ?? "");
      const { data: device, error } = await admin.from("child_devices").select("id,family_id,member_id,usage_sharing_enabled,revoked_at").eq("id", deviceId).maybeSingle();
      if (error || !device || device.revoked_at) return reply(404, { error: "DEVICE_NOT_FOUND" });
      const owner = await admin.from("family_members").select("id").eq("id", device.member_id).eq("user_id", user.id).maybeSingle();
      if (!owner.data) return reply(403, { error: "DEVICE_OWNER_REQUIRED" });
      if (!device.usage_sharing_enabled) return reply(403, { error: "USAGE_SHARING_NOT_ENABLED" });
      if (!Array.isArray(input.summaries) || input.summaries.length < 1 || input.summaries.length > 100) return reply(400, { error: "INVALID_USAGE_BATCH" });
      const rows = input.summaries.map((item: any) => ({
        family_id: device.family_id, device_id: deviceId,
        app_package: String(item.app_package ?? "").slice(0, 180),
        app_label: String(item.app_label ?? "برنامه").slice(0, 100),
        duration_seconds: Math.max(0, Math.min(86400, Math.floor(Number(item.duration_seconds) || 0))),
        period_start: item.period_start, period_end: item.period_end,
      }));
      if (rows.some((row: any) => !row.app_package || !row.period_start || !row.period_end)) return reply(400, { error: "INVALID_USAGE_SUMMARY" });
      const { error: saveError } = await admin.from("usage_summaries").insert(rows);
      if (saveError) throw saveError;
      await admin.from("child_devices").update({ last_seen_at: new Date().toISOString() }).eq("id", deviceId);
      return reply(200, { saved: rows.length });
    }

    if (action === "set_sharing") {
      const deviceId = String(input.device_id ?? "");
      const { data: device, error } = await admin.from("child_devices").select("id,member_id,family_id,revoked_at").eq("id", deviceId).maybeSingle();
      if (error || !device || device.revoked_at) return reply(404, { error: "DEVICE_NOT_FOUND" });
      const isOwner = await admin.from("family_members").select("id").eq("id", device.member_id).eq("user_id", user.id).maybeSingle();
      if (!isOwner.data) return reply(403, { error: "DEVICE_OWNER_REQUIRED" });
      const { data, error: updateError } = await admin.from("child_devices").update({
        location_sharing_enabled: input.location_enabled === true,
        usage_sharing_enabled: input.usage_enabled === true,
      }).eq("id", deviceId).select("id,location_sharing_enabled,usage_sharing_enabled").single();
      if (updateError) throw updateError;
      return reply(200, { device: data });
    }

    if (action === "revoke_device") {
      const deviceId = String(input.device_id ?? "");
      const { data: device, error } = await admin.from("child_devices").select("id,family_id").eq("id", deviceId).maybeSingle();
      if (error || !device) return reply(404, { error: "DEVICE_NOT_FOUND" });
      await requireParent(device.family_id, user.id);
      const { error: updateError } = await admin.from("child_devices").update({ revoked_at: new Date().toISOString(), location_sharing_enabled: false, usage_sharing_enabled: false }).eq("id", deviceId);
      if (updateError) throw updateError;
      return reply(200, { revoked: true });
    }

    if (action === "save_schedule") {
      const familyId = String(input.family_id ?? "");
      await requireParent(familyId, user.id);
      const memberId = String(input.member_id ?? "");
      const { data: member } = await admin.from("family_members").select("id").eq("id", memberId).eq("family_id", familyId).maybeSingle();
      if (!member) return reply(404, { error: "MEMBER_NOT_FOUND" });
      const title = String(input.title ?? "").trim();
      const days = Array.isArray(input.days_of_week) ? input.days_of_week.map(Number).filter((n) => n >= 0 && n <= 6) : [];
      if (!title || !days.length || !/^\d{2}:\d{2}$/.test(String(input.start_local)) || !/^\d{2}:\d{2}$/.test(String(input.end_local))) return reply(400, { error: "INVALID_SCHEDULE" });
      const { data, error } = await admin.from("family_schedules").insert({
        family_id: familyId, member_id: memberId, title, days_of_week: days,
        start_local: input.start_local, end_local: input.end_local,
        timezone: String(input.timezone ?? "Europe/Berlin"), enabled: input.enabled !== false, created_by: user.id,
      }).select("*").single();
      if (error) throw error;
      return reply(200, { schedule: data });
    }

    return reply(400, { error: "UNKNOWN_ACTION" });
  } catch (error) {
    const message = error instanceof Error ? error.message : "SERVER_ERROR";
    const status = message.includes("AUTH") || message.includes("SESSION") ? 401 : message.includes("ACCESS_REQUIRED") ? 403 : 400;
    return reply(status, { error: message });
  }
});
