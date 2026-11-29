import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Content-Type": "application/json",
};

function jsonResponse(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: corsHeaders });
}

function normalizeHouseholdRole(rawRole: unknown): "admin" | "member" | "kid" {
  const value = String(rawRole ?? "").trim().toLowerCase();
  if (value === "admin" || value === "member" || value === "kid") {
    return value;
  }
  return "member";
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  try {
    const authHeader = req.headers.get("Authorization") ?? "";
    const token = authHeader.replace(/^Bearer\s+/i, "").trim();
    if (!token) {
      return jsonResponse({ error: "Missing authorization token." }, 401);
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL")!;
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
    const admin = createClient(supabaseUrl, serviceRoleKey, {
      auth: { autoRefreshToken: false, persistSession: false },
    });

    const { data: userData, error: userErr } = await admin.auth.getUser(token);
    if (userErr || !userData.user) {
      return jsonResponse({ error: "Invalid session." }, 401);
    }

    const callerId = userData.user.id;
    const { data: callerMembership } = await admin
      .from("household_members")
      .select("household_id, role")
      .eq("user_id", callerId)
      .eq("role", "admin")
      .limit(1)
      .maybeSingle();

    if (!callerMembership) {
      return jsonResponse({ error: "Admin access required." }, 403);
    }

    const householdId = callerMembership.household_id;
    const payload = await req.json();
    const action = String(payload.action ?? "list");

    if (action === "list") {
      const { data: memberRows, error: memErr } = await admin
        .from("household_members")
        .select("user_id, role, joined_at")
        .eq("household_id", householdId)
        .order("joined_at", { ascending: true });

      if (memErr) {
        return jsonResponse({ error: memErr.message }, 400);
      }

      const userIds = (memberRows ?? []).map((m) => m.user_id);
      const { data: profileRows } = await admin
        .from("profiles")
        .select("user_id, display_name, email")
        .in("user_id", userIds.length > 0 ? userIds : ["00000000-0000-0000-0000-000000000000"]);

      const profileMap = new Map((profileRows ?? []).map((p) => [p.user_id, p]));
      const members = (memberRows ?? []).map((m) => {
        const p = profileMap.get(m.user_id);
        return {
          user_id: m.user_id,
          display_name: p?.display_name ?? "Family Member",
          email: p?.email ?? "",
          role: m.role,
          joined_at: m.joined_at,
        };
      });

      const nowIso = new Date().toISOString();
      const { data: invites } = await admin
        .from("family_invites")
        .select("id, household_id, code, invited_name, role, auto_list_ids, expires_at, created_at")
        .eq("household_id", householdId)
        .is("used_at", null)
        .is("revoked_at", null)
        .gt("expires_at", nowIso)
        .order("created_at", { ascending: false });

      return jsonResponse({ members, invites: invites ?? [] });
    }

    if (action === "create_member") {
      const displayName = String(payload.displayName ?? "").trim();
      const email = String(payload.email ?? "").trim().toLowerCase();
      const password = String(payload.password ?? "");
      const role = normalizeHouseholdRole(payload.role);
      const requestedListIds: string[] = Array.isArray(payload.autoListIds) ? payload.autoListIds : [];

      if (!displayName) {
        return jsonResponse({ error: "Name is required." }, 400);
      }
      if (!email.includes("@")) {
        return jsonResponse({ error: "Valid email is required." }, 400);
      }
      if (password.length < 6) {
        return jsonResponse({ error: "Password must be at least 6 characters." }, 400);
      }

      const { data: created, error: createErr } = await admin.auth.admin.createUser({
        email,
        password,
        email_confirm: true,
        user_metadata: { display_name: displayName },
      });

      if (createErr || !created.user) {
        return jsonResponse({ error: createErr?.message ?? "Could not create user." }, 400);
      }

      const newUserId = created.user.id;

      await admin.from("profiles").upsert({
        user_id: newUserId,
        display_name: displayName,
        email,
      });

      await admin.from("household_members").upsert({
        household_id: householdId,
        user_id: newUserId,
        role,
      });

      if (requestedListIds.length > 0) {
        const { data: allowedLists } = await admin
          .from("shopping_lists")
          .select("id")
          .in("id", requestedListIds)
          .eq("is_shared", true)
          .is("deleted_at", null);

        for (const listRow of allowedLists ?? []) {
          await admin.from("list_members").upsert(
            { list_id: listRow.id, user_id: newUserId, role: "member" },
            { onConflict: "list_id,user_id" }
          );
        }
      }

      return jsonResponse({
        success: true,
        user_id: newUserId,
        display_name: displayName,
        email,
      });
    }

    if (action === "remove_member") {
      const targetUserId = String(payload.targetUserId ?? "").trim();
      if (!targetUserId) {
        return jsonResponse({ error: "Target user ID is required." }, 400);
      }
      if (targetUserId === callerId) {
        return jsonResponse({ error: "You cannot remove yourself." }, 400);
      }

      const { data: targetMembership } = await admin
        .from("household_members")
        .select("user_id")
        .eq("household_id", householdId)
        .eq("user_id", targetUserId)
        .maybeSingle();

      if (!targetMembership) {
        return jsonResponse({ error: "User is not a member of this household." }, 404);
      }

      await admin.from("list_members").delete().eq("user_id", targetUserId);
      await admin
        .from("household_members")
        .delete()
        .eq("household_id", householdId)
        .eq("user_id", targetUserId);
      await admin.from("profiles").delete().eq("user_id", targetUserId);
      await admin.auth.admin.deleteUser(targetUserId);

      return jsonResponse({ success: true });
    }

    if (action === "update_role") {
      const targetUserId = String(payload.targetUserId ?? "").trim();
      const role = normalizeHouseholdRole(payload.role);
      if (!targetUserId) {
        return jsonResponse({ error: "Target user ID is required." }, 400);
      }
      if (targetUserId === callerId) {
        return jsonResponse({ error: "You cannot change your own admin role." }, 400);
      }

      const { error: updErr } = await admin
        .from("household_members")
        .update({ role })
        .eq("household_id", householdId)
        .eq("user_id", targetUserId);

      if (updErr) {
        return jsonResponse({ error: updErr.message }, 400);
      }

      return jsonResponse({ success: true });
    }

    return jsonResponse({ error: `Unsupported action: ${action}` }, 400);
  } catch (err) {
    return jsonResponse({ error: err instanceof Error ? err.message : "Unexpected error" }, 500);
  }
});
