import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Content-Type": "application/json",
};

const VALID_CATEGORIES = [
  "Quick Weeknight",
  "Braai",
  "Comfort Food",
  "Salad & Sides",
  "Breakfast",
  "Baking & Treats",
];

function jsonResponse(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: corsHeaders });
}

interface MediaPart {
  mimeType: string;
  dataBase64: string;
}

interface ExtractRecipeRequest {
  url?: string;
  text?: string;
  images?: MediaPart[];
  audio?: MediaPart | null;
  availableCategories?: string[];
}

function isBlockedPrivateHost(hostname: string): boolean {
  const lower = hostname.toLowerCase();
  if (
    lower === "localhost" ||
    lower === "::1" ||
    lower.endsWith(".local") ||
    lower.endsWith(".internal")
  ) {
    return true;
  }
  const ipv4Match = /^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$/.exec(lower);
  if (!ipv4Match) return false;
  const a = Number(ipv4Match[1]);
  const b = Number(ipv4Match[2]);
  if (a === 10 || a === 127 || a === 0) return true;
  if (a === 169 && b === 254) return true;
  if (a === 192 && b === 168) return true;
  if (a === 172 && b >= 16 && b <= 31) return true;
  return false;
}

function decodeHtmlEntities(input: string): string {
  return input
    .replace(/&amp;/g, "&")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&quot;/g, '"')
    .replace(/&#39;|&apos;/g, "'")
    .replace(/&nbsp;/g, " ")
    .replace(/&#x([0-9a-f]+);/gi, (_, hex) => {
      const code = parseInt(hex, 16);
      return Number.isFinite(code) ? String.fromCharCode(code) : "";
    })
    .replace(/&#(\d+);/g, (_, num) => {
      const code = Number(num);
      return Number.isFinite(code) ? String.fromCharCode(code) : "";
    });
}

function extractMetaTag(html: string, key: string): string | null {
  const escaped = key.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
  const patterns = [
    new RegExp(`<meta[^>]+(?:property|name)=["']${escaped}["'][^>]+content=["']([\\s\\S]*?)["'][^>]*>`, "i"),
    new RegExp(`<meta[^>]+content=["']([\\s\\S]*?)["'][^>]+(?:property|name)=["']${escaped}["'][^>]*>`, "i"),
  ];
  for (const re of patterns) {
    const m = re.exec(html);
    if (m?.[1]?.trim()) {
      return decodeHtmlEntities(m[1].trim());
    }
  }
  return null;
}

function extractRecipeJsonLd(html: string): string[] {
  const results: string[] = [];
  const re = /<script[^>]+type=["']application\/ld\+json["'][^>]*>([\s\S]*?)<\/script>/gi;
  let m: RegExpExecArray | null;
  while ((m = re.exec(html)) !== null) {
    const raw = m[1]?.trim();
    if (!raw) continue;
    if (/"@type"\s*:\s*(?:\[[^\]]*["']Recipe["']|["']Recipe["'])/i.test(raw)) {
      results.push(raw.slice(0, 12000));
    }
  }
  return results;
}

async function fetchUrlSummary(rawUrl: string): Promise<{
  finalUrl: string;
  isSocialPlatform: boolean;
  looksBlocked: boolean;
  summaryText: string;
}> {
  let parsed: URL;
  try {
    parsed = new URL(rawUrl.trim());
  } catch {
    return {
      finalUrl: rawUrl,
      isSocialPlatform: false,
      looksBlocked: false,
      summaryText: "",
    };
  }

  if (parsed.protocol !== "http:" && parsed.protocol !== "https:") {
    return {
      finalUrl: rawUrl,
      isSocialPlatform: false,
      looksBlocked: false,
      summaryText: "",
    };
  }
  if (isBlockedPrivateHost(parsed.hostname)) {
    throw new Error("URL host is not allowed.");
  }

  const host = parsed.hostname.toLowerCase();
  const isSocialPlatform =
    host.includes("facebook.com") ||
    host.includes("fb.watch") ||
    host.includes("fb.com") ||
    host.includes("instagram.com") ||
    host.includes("tiktok.com");

  try {
    const resp = await fetch(parsed.toString(), {
      redirect: "follow",
      signal: AbortSignal.timeout(8000),
      headers: {
        "User-Agent":
          "Mozilla/5.0 (Linux; Android 15; SM-S938B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
        "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        "Accept-Language": "en-ZA,en;q=0.9,af;q=0.8",
      },
    });

    const contentType = resp.headers.get("content-type") ?? "";
    if (!resp.ok || !contentType.toLowerCase().includes("text/")) {
      return {
        finalUrl: resp.url || rawUrl,
        isSocialPlatform,
        looksBlocked: true,
        summaryText: "",
      };
    }

    const rawHtml = (await resp.text()).slice(0, 350_000);
    const titleMatch = /<title[^>]*>([\s\S]*?)<\/title>/i.exec(rawHtml);
    const pageTitle = titleMatch?.[1] ? decodeHtmlEntities(titleMatch[1].trim()) : null;
    const ogTitle = extractMetaTag(rawHtml, "og:title");
    const ogDesc = extractMetaTag(rawHtml, "og:description");
    const metaDesc = extractMetaTag(rawHtml, "description");
    const jsonLdBlocks = extractRecipeJsonLd(rawHtml);

    const strippedBody = decodeHtmlEntities(
      rawHtml
        .replace(/<script[\s\S]*?<\/script>/gi, "\n")
        .replace(/<style[\s\S]*?<\/style>/gi, "\n")
        .replace(/<br\s*\/?>/gi, "\n")
        .replace(/<\/(p|div|li|h1|h2|h3|h4|tr)>/gi, "\n")
        .replace(/<[^>]+>/g, " ")
        .replace(/[ \t]+/g, " ")
        .replace(/\n{3,}/g, "\n\n")
        .trim()
    ).slice(0, 8000);

    const parts: string[] = [];
    if (ogTitle || pageTitle) parts.push(`Page Title: ${ogTitle ?? pageTitle}`);
    if (ogDesc || metaDesc) parts.push(`Meta Description:\n${ogDesc ?? metaDesc}`);
    if (jsonLdBlocks.length > 0) {
      parts.push(`Structured Recipe JSON-LD:\n${jsonLdBlocks.join("\n\n")}`);
    } else if (strippedBody.length > 0) {
      parts.push(`Webpage Text:\n${strippedBody}`);
    }

    const summaryText = parts.join("\n\n");
    const lowerCombined = summaryText.toLowerCase();
    const looksLikeLoginWall =
      isSocialPlatform &&
      jsonLdBlocks.length === 0 &&
      (ogDesc?.length ?? 0) < 120 &&
      (lowerCombined.includes("log in") ||
        lowerCombined.includes("log into facebook") ||
        lowerCombined.includes("create new account") ||
        summaryText.length < 180);

    return {
      finalUrl: resp.url || rawUrl,
      isSocialPlatform,
      looksBlocked: looksLikeLoginWall,
      summaryText,
    };
  } catch {
    return {
      finalUrl: rawUrl,
      isSocialPlatform,
      looksBlocked: true,
      summaryText: "",
    };
  }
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
      .select("household_id")
      .eq("user_id", callerId)
      .limit(1)
      .maybeSingle();

    if (!callerMembership) {
      return jsonResponse({ error: "Household membership required." }, 403);
    }

    const geminiApiKey = Deno.env.get("GEMINI_API_KEY")?.trim();
    if (!geminiApiKey) {
      return jsonResponse(
        {
          error: "GEMINI_API_KEY secret is not configured in Supabase Edge Functions.",
          code: "missing_key",
        },
        503
      );
    }

    const payload = (await req.json()) as ExtractRecipeRequest;
    const rawUrl = payload.url?.trim() || "";
    const rawText = payload.text?.trim() || "";
    const images = Array.isArray(payload.images) ? payload.images.slice(0, 10) : [];
    const audio = payload.audio && payload.audio.dataBase64 ? payload.audio : null;
    const availableCategories = Array.isArray(payload.availableCategories)
      ? payload.availableCategories.filter((c) => typeof c === "string" && c.trim().length > 0)
      : [];

    if (!rawUrl && !rawText && images.length === 0 && !audio) {
      return jsonResponse({ error: "Provide a link, recipe text, screenshots, or a video." }, 400);
    }

    let urlFetchResult = {
      finalUrl: rawUrl,
      isSocialPlatform: false,
      looksBlocked: false,
      summaryText: "",
    };
    if (rawUrl) {
      urlFetchResult = await fetchUrlSummary(rawUrl);
    }

    // Fast helpful response if user ONLY sent a Facebook/social link and Facebook blocked it
    if (
      rawUrl &&
      !rawText &&
      images.length === 0 &&
      !audio &&
      urlFetchResult.looksBlocked &&
      urlFetchResult.summaryText.length < 180
    ) {
      return jsonResponse({
        foundRecipe: false,
        needsMoreContext: true,
        message:
          "Facebook hid this post or Reel behind a login screen. Copy & paste the post/comment text below, attach screenshots, or pick a short screen recording.",
        title: null,
        category: "Quick Weeknight",
        servings: 4,
        prepMinutes: 15,
        cookMinutes: 30,
        notes: rawUrl,
        ingredients: [],
        steps: [],
      });
    }

    const systemPrompt = [
      "You are a bilingual (Afrikaans & English) culinary recipe extraction assistant for a South African family grocery & meal-planning app (CartVR).",
      "Extract ONE complete, well-structured recipe from the provided text, webpage, screenshots, video keyframes, and/or spoken video audio.",
      "Rules:",
      "1. Preserve the original language of the recipe (keep Afrikaans recipes in Afrikaans and English recipes in English).",
      "2. Never invent or hallucinate ingredients or steps. If the input is a login wall, promo clip with no recipe shown/spoken, or does not contain enough ingredient information, set foundRecipe=false, needsMoreContext=true, and explain briefly in message what the user should paste or attach.",
      "3. Use South African metric & kitchen units where present: g, kg, ml, L, EL (tablespoon), tl (teaspoon), koppie (cup), tbsp, tsp, cup, tin, sachet, clove, or blank unit for countable items (e.g., 2 Eggs -> quantity=2, unit='', name='Eggs').",
      "4. Clean each ingredient name neatly, keeping helpful prep notes like '(fyn)' or '(melted)'. Put fractions as decimals (e.g. 0.5, 1.5, 0.25) in quantity when numeric, and put descriptive amounts like 'Na smaak' / 'To taste' / 'Handful' in quantityText with quantity=null.",
      `5. Choose category strictly from: ${VALID_CATEGORIES.join(", ")}.`,
      availableCategories.length > 0
        ? `6. For each ingredient's aisleHint, pick the best matching aisle name from: ${availableCategories.join(", ")}.`
        : "6. Leave aisleHint as a short generic supermarket aisle name (e.g. Produce, Dairy & Fridge, Bakery, Butcher & Meat, Pantry).",
      "7. Return clean numbered-free step sentences in the steps array.",
    ].join("\n");

    const textParts: string[] = [systemPrompt];
    if (rawUrl) textParts.push(`Source URL: ${urlFetchResult.finalUrl || rawUrl}`);
    if (urlFetchResult.summaryText) textParts.push(`Fetched Page Content:\n${urlFetchResult.summaryText}`);
    if (rawText) textParts.push(`Shared / Pasted Text:\n${rawText}`);
    if (images.length > 0) {
      textParts.push(`Attached ${images.length} image(s)/video keyframe(s) below. Read all visible ingredient text and titles carefully.`);
    }
    if (audio) {
      textParts.push("Attached spoken audio track from the cooking video below. Listen carefully for spoken ingredients, quantities, and steps.");
    }

    const geminiParts: Array<Record<string, unknown>> = [
      { text: textParts.join("\n\n---\n\n") },
    ];
    for (const img of images) {
      if (img?.dataBase64 && img?.mimeType) {
        geminiParts.push({
          inlineData: {
            mimeType: img.mimeType,
            data: img.dataBase64,
          },
        });
      }
    }
    if (audio?.dataBase64 && audio?.mimeType) {
      geminiParts.push({
        inlineData: {
          mimeType: audio.mimeType,
          data: audio.dataBase64,
        },
      });
    }

    const geminiBody = {
      contents: [{ role: "user", parts: geminiParts }],
      generationConfig: {
        temperature: 0.2,
        responseMimeType: "application/json",
        responseSchema: {
          type: "OBJECT",
          properties: {
            foundRecipe: { type: "BOOLEAN" },
            needsMoreContext: { type: "BOOLEAN" },
            message: { type: "STRING", nullable: true },
            title: { type: "STRING", nullable: true },
            category: { type: "STRING", enum: VALID_CATEGORIES },
            servings: { type: "INTEGER", nullable: true },
            prepMinutes: { type: "INTEGER", nullable: true },
            cookMinutes: { type: "INTEGER", nullable: true },
            notes: { type: "STRING", nullable: true },
            ingredients: {
              type: "ARRAY",
              items: {
                type: "OBJECT",
                properties: {
                  name: { type: "STRING" },
                  quantity: { type: "NUMBER", nullable: true },
                  unit: { type: "STRING", nullable: true },
                  quantityText: { type: "STRING", nullable: true },
                  aisleHint: { type: "STRING", nullable: true },
                },
                required: ["name"],
              },
            },
            steps: {
              type: "ARRAY",
              items: { type: "STRING" },
            },
          },
          required: ["foundRecipe", "needsMoreContext", "category", "ingredients", "steps"],
        },
      },
    };

    const isVertexExpressKey = geminiApiKey.startsWith("AQ.");
    const geminiUrl = isVertexExpressKey
      ? `https://aiplatform.googleapis.com/v1/publishers/google/models/gemini-2.5-flash:generateContent?key=${encodeURIComponent(geminiApiKey)}`
      : `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${encodeURIComponent(geminiApiKey)}`;
    const geminiResp = await fetch(geminiUrl, {
      method: "POST",
      signal: AbortSignal.timeout(60000),
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(geminiBody),
    });

    if (!geminiResp.ok) {
      const errText = await geminiResp.text();
      return jsonResponse(
        { error: `Gemini AI request failed (${geminiResp.status}): ${errText.slice(0, 300)}` },
        502
      );
    }

    const geminiJson = await geminiResp.json();
    const rawJsonText =
      geminiJson?.candidates?.[0]?.content?.parts?.[0]?.text ?? "";
    if (!rawJsonText) {
      return jsonResponse({ error: "Gemini returned an empty response." }, 502);
    }

    const parsed = JSON.parse(rawJsonText);
    if (rawUrl && parsed.foundRecipe) {
      const existingNotes = typeof parsed.notes === "string" ? parsed.notes.trim() : "";
      if (!existingNotes.includes(rawUrl)) {
        parsed.notes = existingNotes ? `${existingNotes}\nSource: ${rawUrl}` : `Source: ${rawUrl}`;
      }
    }

    return jsonResponse(parsed);
  } catch (err) {
    const message = err instanceof Error ? err.message : "Unknown error";
    return jsonResponse({ error: message }, 500);
  }
});
