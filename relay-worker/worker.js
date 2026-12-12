// LTB AI Secure Relay for Cloudflare Workers (Free Tier - 0$, no credit card required)
// Environment variables / secrets to configure in Cloudflare Worker Settings:
//   GEMINI_API_KEY       (Secret: your Google AI Studio Gemini API key)
//   FIREBASE_PROJECT_ID  (Optional plain text var, defaults to "gen-lang-client-0991277620")

const DEFAULT_FIREBASE_PROJECT_ID = "gen-lang-client-0991277620";
const GOOGLE_JWK_URL = "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";
const ALLOWED_MODELS = ["gemini-3.5-flash", "gemini-3.5-flash-lite", "gemini-3.6-flash", "gemini-4-hydrogen"];
const ALLOWED_MIME_TYPES = new Set(["image/jpeg", "image/png", "image/webp"]);

let cachedJwks = null;
let cachedJwksExpiresAt = 0;

export default {
  async fetch(request, env) {
    if (request.method !== "POST") {
      return jsonResponse({ error: "Method not allowed. Use POST." }, 405);
    }

    const geminiKey = (env.GEMINI_API_KEY || "").trim();
    if (!geminiKey) {
      return jsonResponse({ error: "Server missing GEMINI_API_KEY secret." }, 500);
    }

    const projectId = (env.FIREBASE_PROJECT_ID || DEFAULT_FIREBASE_PROJECT_ID).trim();

    // 1. Verify Firebase Auth ID Token
    const authHeader = request.headers.get("Authorization") || "";
    const match = authHeader.match(/^Bearer\s+([A-Za-z0-9\-_]+\.[A-Za-z0-9\-_]+\.[A-Za-z0-9\-_]+)$/);
    if (!match) {
      return jsonResponse({ error: "Unauthorized: Missing Firebase Auth Bearer token." }, 401);
    }

    try {
      await verifyFirebaseIdToken(match[1], projectId);
    } catch (err) {
      return jsonResponse({ error: `Unauthorized: ${err.message}` }, 401);
    }

    // 2. Parse and validate request JSON
    let body;
    try {
      body = await request.json();
    } catch {
      return jsonResponse({ error: "Invalid JSON request body." }, 400);
    }

    const prompt = typeof body.prompt === "string" ? body.prompt.trim().slice(0, 16000) : "";
    const imageBase64 = typeof body.imageBase64 === "string" ? body.imageBase64.trim() : "";
    const imageMimeType = typeof body.imageMimeType === "string" ? body.imageMimeType.trim().toLowerCase() : "image/jpeg";

    if (!prompt && !imageBase64) {
      return jsonResponse({ error: "Prompt or image is required." }, 400);
    }
    if (imageBase64) {
      if (imageBase64.length > 4_000_000) {
        return jsonResponse({ error: "Attached image is too large (max ~3MB)." }, 413);
      }
      if (!ALLOWED_MIME_TYPES.has(imageMimeType)) {
        return jsonResponse({ error: "Unsupported image MIME type." }, 400);
      }
    }

    const preferredModel = typeof env.GEMINI_MODEL === "string" && /^gemini-[a-z0-9._-]+$/i.test(env.GEMINI_MODEL.trim())
      ? [env.GEMINI_MODEL.trim(), ...ALLOWED_MODELS.filter((m) => m !== env.GEMINI_MODEL.trim())]
      : ALLOWED_MODELS;

    let lastStatus = 502;
    let lastMessage = "Upstream Gemini request failed.";

    // 3a. Primary: Interactions API
    const interactionsInput = imageBase64
      ? [
          { type: "image", mime_type: imageMimeType, data: imageBase64 },
          { type: "text", text: prompt || "Analyze this image." }
        ]
      : prompt;

    for (const model of preferredModel) {
      const upstream = await fetch("https://generativelanguage.googleapis.com/v1beta/interactions", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "x-goog-api-key": geminiKey
        },
        body: JSON.stringify({ model, input: interactionsInput })
      });

      const data = await upstream.json().catch(() => ({}));
      if (upstream.ok) {
        const text = extractInteractionsText(data);
        if (text) {
          return jsonResponse({ text, model }, 200);
        }
      } else {
        lastStatus = upstream.status;
        lastMessage = data?.error?.message || `Gemini Interactions HTTP ${upstream.status}`;
        if (![400, 404, 429, 500, 503, 504].includes(upstream.status)) {
          return jsonResponse({ error: lastMessage }, lastStatus >= 400 ? lastStatus : 502);
        }
      }
    }

    // 3b. Fallback: generateContent API
    const parts = [];
    if (imageBase64) {
      parts.push({
        inlineData: {
          mimeType: imageMimeType,
          data: imageBase64
        }
      });
    }
    if (prompt) {
      parts.push({ text: prompt });
    }

    const payload = {
      contents: [{ role: "user", parts }],
      generationConfig: {
        temperature: 0.7,
        maxOutputTokens: 2048
      }
    };

    for (const model of preferredModel) {
      const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:generateContent`;
      const upstream = await fetch(endpoint, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "x-goog-api-key": geminiKey
        },
        body: JSON.stringify(payload)
      });

      const data = await upstream.json().catch(() => ({}));
      if (upstream.ok) {
        const text = (data?.candidates?.[0]?.content?.parts || [])
          .map((p) => p.text || "")
          .join("")
          .trim();
        if (!text) {
          return jsonResponse({ error: "LTB AI returned an empty response." }, 502);
        }
        return jsonResponse({ text, model }, 200);
      }

      lastStatus = upstream.status;
      lastMessage = data?.error?.message || `Gemini HTTP ${upstream.status}`;
      if (![400, 404, 429, 500, 503, 504].includes(upstream.status)) {
        break;
      }
    }

    return jsonResponse({ error: lastMessage }, lastStatus >= 400 ? lastStatus : 502);
  }
};

function extractInteractionsText(data) {
  if (typeof data?.output_text === "string" && data.output_text.trim()) {
    return data.output_text.trim();
  }
  if (Array.isArray(data?.outputs)) {
    const out = data.outputs
      .flatMap((o) => {
        if (typeof o?.text === "string") return [o.text];
        if (Array.isArray(o?.content)) return o.content.map((c) => c?.text || "");
        return [];
      })
      .join("")
      .trim();
    if (out) return out;
  }
  if (Array.isArray(data?.steps)) {
    const out = data.steps
      .filter((s) => s?.role !== "user" && s?.type !== "user_input")
      .flatMap((s) => (Array.isArray(s?.content) ? s.content.map((c) => c?.text || "") : [s?.text || ""]))
      .join("")
      .trim();
    if (out) return out;
  }
  return "";
}

function jsonResponse(obj, status) {
  return new Response(JSON.stringify(obj), {
    status,
    headers: { "Content-Type": "application/json; charset=utf-8" }
  });
}

async function getFirebaseJwks() {
  const now = Date.now();
  if (cachedJwks && now < cachedJwksExpiresAt) {
    return cachedJwks;
  }
  const resp = await fetch(GOOGLE_JWK_URL);
  if (!resp.ok) {
    throw new Error("Unable to fetch Firebase public keys.");
  }
  const cacheControl = resp.headers.get("Cache-Control") || "";
  const maxAgeMatch = cacheControl.match(/max-age=(\d+)/);
  const maxAgeMs = maxAgeMatch ? parseInt(maxAgeMatch[1], 10) * 1000 : 300_000;
  const json = await resp.json();
  cachedJwks = json.keys || [];
  cachedJwksExpiresAt = now + Math.max(60_000, maxAgeMs);
  return cachedJwks;
}

async function verifyFirebaseIdToken(token, projectId) {
  const [headerB64, payloadB64, sigB64] = token.split(".");
  const header = JSON.parse(decodeBase64UrlToString(headerB64));
  const claims = JSON.parse(decodeBase64UrlToString(payloadB64));

  if (header.alg !== "RS256" || !header.kid) {
    throw new Error("Invalid token header.");
  }

  const nowSec = Math.floor(Date.now() / 1000);
  if (typeof claims.exp !== "number" || claims.exp <= nowSec) {
    throw new Error("Token expired.");
  }
  if (typeof claims.iat !== "number" || claims.iat > nowSec + 300) {
    throw new Error("Invalid issued-at timestamp.");
  }
  if (claims.aud !== projectId) {
    throw new Error("Token audience mismatch.");
  }
  if (claims.iss !== `https://securetoken.google.com/${projectId}`) {
    throw new Error("Token issuer mismatch.");
  }
  if (typeof claims.sub !== "string" || !claims.sub.trim()) {
    throw new Error("Missing user subject.");
  }

  const keys = await getFirebaseJwks();
  const jwk = keys.find((k) => k.kid === header.kid);
  if (!jwk) {
    throw new Error("Unknown signing key.");
  }

  const cryptoKey = await crypto.subtle.importKey(
    "jwk",
    jwk,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"]
  );

  const signingInput = new TextEncoder().encode(`${headerB64}.${payloadB64}`);
  const signatureBytes = decodeBase64UrlToBytes(sigB64);
  const valid = await crypto.subtle.verify(
    "RSASSA-PKCS1-v1_5",
    cryptoKey,
    signatureBytes,
    signingInput
  );

  if (!valid) {
    throw new Error("Invalid token signature.");
  }
  return claims;
}

function decodeBase64UrlToBytes(b64Url) {
  const pad = "=".repeat((4 - (b64Url.length % 4)) % 4);
  const b64 = (b64Url + pad).replace(/-/g, "+").replace(/_/g, "/");
  const binary = atob(b64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

function decodeBase64UrlToString(b64Url) {
  return new TextDecoder().decode(decodeBase64UrlToBytes(b64Url));
}
