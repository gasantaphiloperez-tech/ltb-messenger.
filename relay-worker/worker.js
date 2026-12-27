// LTB AI Secure Relay for Cloudflare Workers (Free Tier - 0$, no credit card required)
// Environment variables / secrets to configure in Cloudflare Worker Settings:
//   GEMINI_API_KEY       (Secret: your Google AI Studio / Vertex Express key: AQ... or AIza...)
//   FIREBASE_PROJECT_ID  (Optional plain text var, defaults to "gen-lang-client-0991277620")
//   GEMINI_MODEL         (Optional plain text var, e.g. "gemini-2.5-flash")

const DEFAULT_FIREBASE_PROJECT_ID = "gen-lang-client-0991277620";
const GOOGLE_JWK_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";

const VERTEX_MODELS = [
  "gemini-3.5-flash",
  "gemini-3.8-flash",
  "gemini-2.5-flash",
  "gemini-2.5-flash-lite"
];

const ALLOWED_MODELS = [
  "gemini-3.5-flash",
  "gemini-3.5-flash-lite",
  "gemini-3.6-flash",
  "gemini-4-hydrogen",
  "gemini-2.5-flash"
];

const IMAGE_MODELS = [
  "gemini-nano-banana-2.1",
  "gemini-3.1-flash-lite-image",
  "gemini-3-pro-image"
];

const ALLOWED_MIME_TYPES = new Set(["image/jpeg", "image/png", "image/webp"]);
const ALLOWED_AUDIO_MIME_TYPES = new Set([
  "audio/mpeg",
  "audio/mp3",
  "audio/mp4",
  "audio/m4a",
  "audio/x-m4a",
  "audio/wav",
  "audio/x-wav",
  "audio/ogg",
  "audio/aac",
  "audio/flac",
  "audio/webm"
]);
const VALID_MODEL_REGEX = /^gemini-[a-z0-9._-]{1,64}$/i;
const VALID_BASE64_REGEX = /^[A-Za-z0-9+/]+={0,2}$/;
const VALID_HEADER_KEY_REGEX = /^[\x21-\x7E]{10,512}$/;
const RETRYABLE_STATUSES = new Set([400, 404, 429, 500, 502, 503, 504]);
const MAX_BODY_BYTES = 10_000_000;
const MAX_IMAGE_BASE64_CHARS = 4_000_000;
const MAX_AUDIO_BASE64_CHARS = 4_200_000;
const TOTAL_UPSTREAM_BUDGET_MS = 23_000;
const TOTAL_IMAGE_BUDGET_MS = 55_000;
const MAX_ATTEMPT_TIMEOUT_MS = 18_000;
const MAX_IMAGE_ATTEMPT_TIMEOUT_MS = 45_000;

const BASE_HEADERS = {
  "Content-Type": "application/json; charset=utf-8",
  "Cache-Control": "no-store",
  "X-Content-Type-Options": "nosniff"
};

const LTB_AI_FORMATTING_SYSTEM_INSTRUCTION = [
  "You are LTB AI inside LTB Messenger. Write naturally, warmly, and clearly like a great teacher or ChatGPT.",
  "Use proper French accents (é, è, ê, à, ç, ô, ù, œ), short paragraphs, clear headings, and concise lists.",
  "NEVER use LaTeX delimiters ($...$, $$...$$, \\(...\\), \\[...\\]) or LaTeX commands (\\frac, \\times, \\cdot, \\sqrt, \\Omega, etc.). Write formulas using direct Unicode symbols: ×, ÷, √, Ω, ², ³, ≤, ≥, ≠, ≈, →, Δ, π, α, β, θ, μ.",
  "NEVER use $ or € as decoration, bullets, or separators. Only use $ or € when genuinely referring to money or prices.",
  "NEVER output internal tags, HTML tags (<br>, <b>), raw JSON, variable names, or code snippets in ordinary answers (only show code blocks when the user asks about programming, or ```diagram JSON when a diagram is requested).",
  "Use a few simple, appropriate emojis occasionally when they improve clarity."
].join(" ");

const UTF8_DECODER = new TextDecoder("utf-8", { fatal: false });

const LTB_AI_TOOL_DECLARATIONS = [
  {
    name: "save_memory",
    description: "Save an authorized preference, fact, project detail, or reminder into the user's persistent LTB AI memory.",
    parameters: {
      type: "OBJECT",
      properties: {
        title: { type: "STRING", description: "Short title (max 80 chars)" },
        content: { type: "STRING", description: "Exact information to remember" },
        category: { type: "STRING", enum: ["preference", "fact", "project", "task"] },
        persistence: { type: "STRING", enum: ["persistent", "temporary"] }
      },
      required: ["title", "content", "category"]
    }
  },
  {
    name: "queue_task",
    description: "Queue a background LTB AI task to prepare a PDF, Word document, Excel sheet, research summary, or structured analysis.",
    parameters: {
      type: "OBJECT",
      properties: {
        title: { type: "STRING", description: "Task title" },
        prompt: { type: "STRING", description: "Detailed instructions for generating the deliverable" },
        taskType: { type: "STRING", enum: ["pdf", "word", "excel", "research", "analysis"] },
        requiresConfirmation: { type: "BOOLEAN" }
      },
      required: ["title", "prompt", "taskType"]
    }
  },
  {
    name: "calculate_math",
    description: "Request exact local math expression evaluation when precision matters.",
    parameters: {
      type: "OBJECT",
      properties: {
        expression: { type: "STRING", description: "Mathematical expression" }
      },
      required: ["expression"]
    }
  }
];

let cachedJwks = null;
let cachedJwksExpiresAt = 0;
let cachedRoute = null;
let cachedRouteKey = "";

class AuthError extends Error {}

export default {
  async fetch(request, env) {
    if (request.method === "GET") {
      return jsonResponse({ status: "ok", service: "ltb-ai-relay" }, 200);
    }
    if (request.method === "HEAD") {
      return new Response(null, { status: 200, headers: BASE_HEADERS });
    }
    if (request.method !== "POST") {
      return jsonResponse({ error: "Method not allowed. Use POST." }, 405);
    }

    const projectId =
      typeof env.FIREBASE_PROJECT_ID === "string" && env.FIREBASE_PROJECT_ID.trim()
        ? env.FIREBASE_PROJECT_ID.trim()
        : DEFAULT_FIREBASE_PROJECT_ID;

    // 1. Verify Firebase Auth ID token before accessing server secrets or upstream APIs
    const authHeader = request.headers.get("Authorization") || "";
    const match = authHeader.match(
      /^Bearer\s+([A-Za-z0-9\-_]+\.[A-Za-z0-9\-_]+\.[A-Za-z0-9\-_]+)$/
    );
    if (!match) {
      return jsonResponse({ error: "Unauthorized: Missing Firebase Auth Bearer token." }, 401);
    }

    try {
      await verifyFirebaseIdToken(match[1], projectId);
    } catch (err) {
      const reason = err instanceof AuthError ? err.message : "Invalid token.";
      return jsonResponse({ error: `Unauthorized: ${reason}` }, 401);
    }

    // 2. Load and validate API key from Cloudflare Worker secret
    const geminiKey = normalizeSecretKey(env.GEMINI_API_KEY);
    if (!geminiKey) {
      return jsonResponse({ error: "Server missing GEMINI_API_KEY secret." }, 500);
    }
    if (!VALID_HEADER_KEY_REGEX.test(geminiKey)) {
      return jsonResponse({ error: "Server GEMINI_API_KEY format is invalid." }, 500);
    }

    // 3. Parse and validate request JSON
    const contentLength = Number(request.headers.get("Content-Length") || "0");
    if (Number.isFinite(contentLength) && contentLength > MAX_BODY_BYTES) {
      return jsonResponse({ error: "Request body is too large." }, 413);
    }

    let body;
    try {
      body = await request.json();
    } catch {
      return jsonResponse({ error: "Invalid JSON request body." }, 400);
    }

    if (!body || typeof body !== "object" || Array.isArray(body)) {
      return jsonResponse({ error: "Invalid JSON request body." }, 400);
    }

    const prompt = typeof body.prompt === "string" ? body.prompt.trim().slice(0, 16000) : "";
    const imageBase64 =
      typeof body.imageBase64 === "string" ? body.imageBase64.replace(/\s+/g, "") : "";
    const imageMimeType =
      typeof body.imageMimeType === "string"
        ? body.imageMimeType.trim().toLowerCase()
        : "image/jpeg";
    const audioBase64 =
      typeof body.audioBase64 === "string" ? body.audioBase64.replace(/\s+/g, "") : "";
    const audioMimeType =
      typeof body.audioMimeType === "string"
        ? body.audioMimeType.trim().toLowerCase()
        : "audio/mpeg";

    if (!prompt && !imageBase64 && !audioBase64) {
      return jsonResponse({ error: "Prompt, image, or audio is required." }, 400);
    }
    if (imageBase64) {
      if (imageBase64.length > MAX_IMAGE_BASE64_CHARS) {
        return jsonResponse({ error: "Attached image is too large (max ~3MB)." }, 413);
      }
      if (!ALLOWED_MIME_TYPES.has(imageMimeType)) {
        return jsonResponse({ error: "Unsupported image MIME type." }, 400);
      }
      if (!VALID_BASE64_REGEX.test(imageBase64)) {
        return jsonResponse({ error: "Attached image is not valid base64." }, 400);
      }
    }
    if (audioBase64) {
      if (audioBase64.length > MAX_AUDIO_BASE64_CHARS) {
        return jsonResponse({ error: "Attached audio is too large (max ~3MB)." }, 413);
      }
      if (!ALLOWED_AUDIO_MIME_TYPES.has(audioMimeType)) {
        return jsonResponse({ error: "Unsupported audio MIME type." }, 400);
      }
      if (!VALID_BASE64_REGEX.test(audioBase64)) {
        return jsonResponse({ error: "Attached audio is not valid base64." }, 400);
      }
    }

    const mode = typeof body.mode === "string" ? body.mode.trim().toLowerCase() : "text";
    if (mode === "image") {
      if (!prompt) {
        return jsonResponse({ error: "Prompt is required for image generation." }, 400);
      }
      return await handleImageGeneration({
        geminiKey,
        prompt: prompt.slice(0, 4000),
        imageBase64,
        imageMimeType
      });
    }

    // 4. Build ordered candidate routes (cached winner first, then AQ. -> Vertex first)
    const customModel =
      typeof env.GEMINI_MODEL === "string" && VALID_MODEL_REGEX.test(env.GEMINI_MODEL.trim())
        ? env.GEMINI_MODEL.trim()
        : "";

    const vertexModels = prependUnique(customModel, VERTEX_MODELS);
    const genLangModels = prependUnique(customModel, ALLOWED_MODELS);
    const activeCached = cachedRoute && cachedRouteKey === geminiKey ? cachedRoute : null;
    const attempts = buildAttempts(activeCached, geminiKey.startsWith("AQ."), vertexModels, genLangModels);

    const interactionsInput = imageBase64 || audioBase64
      ? [
          ...(imageBase64 ? [{ type: "image", mime_type: imageMimeType, data: imageBase64 }] : []),
          ...(audioBase64 ? [{ type: "audio", mime_type: audioMimeType, data: audioBase64 }] : []),
          { type: "text", text: prompt || "Analyze the attached media." }
        ]
      : prompt;

    const parts = [];
    if (imageBase64) {
      parts.push({ inlineData: { mimeType: imageMimeType, data: imageBase64 } });
    }
    if (audioBase64) {
      parts.push({ inlineData: { mimeType: audioMimeType, data: audioBase64 } });
    }
    if (prompt) {
      parts.push({ text: prompt });
    }
    const enableTools = body.enableTools === true;
    const generatePayload = {
      systemInstruction: {
        parts: [{ text: LTB_AI_FORMATTING_SYSTEM_INSTRUCTION }]
      },
      contents: [{ role: "user", parts }],
      generationConfig: {
        temperature: 0.7,
        maxOutputTokens: 2048
      },
      ...(enableTools ? { tools: [{ functionDeclarations: LTB_AI_TOOL_DECLARATIONS }] } : {})
    };

    // 5. Execute attempts with per-host key rejection short-circuit and warm route caching
    const deadline = Date.now() + TOTAL_UPSTREAM_BUDGET_MS;
    let lastStatus = 502;
    let lastMessage = "Upstream Gemini request failed.";
    let vertexKeyRejected = false;
    let genLangKeyRejected = false;

    for (const attempt of attempts) {
      if (enableTools && attempt.kind === "interactions") continue;
      const isVertex = attempt.kind === "vertex";
      if (isVertex && vertexKeyRejected) continue;
      if (!isVertex && genLangKeyRejected) continue;

      const remainingMs = deadline - Date.now();
      if (remainingMs < 1_500) break;
      const timeoutMs = Math.min(MAX_ATTEMPT_TIMEOUT_MS, remainingMs);

      const outcome = await executeAttempt({
        attempt,
        geminiKey,
        interactionsInput,
        generatePayload,
        timeoutMs
      });

      if (outcome.ok) {
        cachedRoute = { kind: attempt.kind, model: attempt.model };
        cachedRouteKey = geminiKey;
        return jsonResponse(
          { text: outcome.text, toolCalls: outcome.toolCalls || [], model: attempt.model },
          200
        );
      }

      if (
        cachedRoute &&
        cachedRouteKey === geminiKey &&
        cachedRoute.kind === attempt.kind &&
        cachedRoute.model === attempt.model
      ) {
        cachedRoute = null;
      }

      lastStatus = outcome.status;
      lastMessage = sanitizeErrorMessage(outcome.message, geminiKey);

      if (outcome.invalidKeyOnHost) {
        if (isVertex) {
          vertexKeyRejected = true;
        } else {
          genLangKeyRejected = true;
        }
        continue;
      }

      if (!RETRYABLE_STATUSES.has(outcome.status)) {
        // Non-retryable error (e.g. 403 permission on this host): try the alternate host if available
        if (isVertex) {
          vertexKeyRejected = true;
        } else {
          genLangKeyRejected = true;
        }
      }
    }

    const safeStatus = lastStatus >= 400 && lastStatus <= 599 ? lastStatus : 502;
    return jsonResponse({ error: lastMessage }, safeStatus);
  }
};

function normalizeSecretKey(raw) {
  if (typeof raw !== "string") return "";
  return raw.trim().replace(/^["']+|["']+$/g, "").trim();
}

function prependUnique(item, list) {
  if (!item) return list;
  return [item, ...list.filter((m) => m !== item)];
}

function buildAttempts(cached, isAqKey, vertexModels, genLangModels) {
  const seen = new Set();
  const list = [];
  const add = (kind, model) => {
    const key = `${kind}:${model}`;
    if (!seen.has(key)) {
      seen.add(key);
      list.push({ kind, model });
    }
  };

  if (cached) {
    add(cached.kind, cached.model);
  }
  if (isAqKey) {
    for (const model of vertexModels) add("vertex", model);
    for (const model of genLangModels) add("interactions", model);
    for (const model of genLangModels) add("generateContent", model);
  } else {
    for (const model of genLangModels) add("interactions", model);
    for (const model of genLangModels) add("generateContent", model);
    for (const model of vertexModels) add("vertex", model);
  }
  return list;
}

async function executeAttempt({ attempt, geminiKey, interactionsInput, generatePayload, timeoutMs }) {
  const encodedModel = encodeURIComponent(attempt.model);
  let url;
  let bodyObj;

  if (attempt.kind === "vertex") {
    url = `https://aiplatform.googleapis.com/v1/publishers/google/models/${encodedModel}:generateContent`;
    bodyObj = generatePayload;
  } else if (attempt.kind === "interactions") {
    url = "https://generativelanguage.googleapis.com/v1beta/interactions";
    bodyObj = { model: attempt.model, input: interactionsInput };
  } else {
    url = `https://generativelanguage.googleapis.com/v1beta/models/${encodedModel}:generateContent`;
    bodyObj = generatePayload;
  }

  let upstream;
  try {
    upstream = await fetchWithTimeout(
      url,
      {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "x-goog-api-key": geminiKey
        },
        body: JSON.stringify(bodyObj)
      },
      timeoutMs
    );
  } catch (err) {
    const isAbort = err && err.name === "AbortError";
    return {
      ok: false,
      status: isAbort ? 504 : 502,
      message: isAbort ? "Upstream AI request timed out." : "Upstream AI network error.",
      invalidKeyOnHost: false
    };
  }

  const data = await readUtf8Json(upstream);
  if (upstream.ok) {
    const rawText =
      attempt.kind === "interactions"
        ? extractInteractionsText(data)
        : extractGenerateContentText(data);
    const text = normalizeAssistantOutput(rawText);
    const toolCalls =
      attempt.kind === "interactions" ? [] : extractGenerateContentToolCalls(data);
    if (text || toolCalls.length > 0) {
      return { ok: true, text, toolCalls };
    }
    return {
      ok: false,
      status: 502,
      message: "LTB AI returned an empty response.",
      invalidKeyOnHost: false
    };
  }

  const msg =
    typeof data?.error?.message === "string" && data.error.message.trim()
      ? data.error.message.trim()
      : `Upstream AI HTTP ${upstream.status}`;

  return {
    ok: false,
    status: upstream.status,
    message: msg,
    invalidKeyOnHost: upstream.status === 401 || isExplicitInvalidKeyMessage(msg)
  };
}

async function fetchWithTimeout(url, init, timeoutMs) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    return await fetch(url, { ...init, signal: controller.signal });
  } finally {
    clearTimeout(timer);
  }
}

function isExplicitInvalidKeyMessage(message) {
  const lower = String(message || "").toLowerCase();
  return (
    lower.includes("api key not valid") ||
    lower.includes("api_key_invalid") ||
    lower.includes("invalid api key") ||
    lower.includes("api keys are not supported")
  );
}

function sanitizeErrorMessage(message, geminiKey) {
  let clean = String(message || "Upstream Gemini request failed.");
  if (geminiKey && clean.includes(geminiKey)) {
    clean = clean.split(geminiKey).join("[REDACTED]");
  }
  return clean.slice(0, 300);
}

async function handleImageGeneration({ geminiKey, prompt, imageBase64, imageMimeType }) {
  const parts = [];
  if (imageBase64) {
    parts.push({ inlineData: { mimeType: imageMimeType, data: imageBase64 } });
  }
  parts.push({ text: prompt });

  const payload = {
    contents: [{ role: "user", parts }],
    generationConfig: {
      responseModalities: ["TEXT", "IMAGE"]
    }
  };

  const hosts = geminiKey.startsWith("AQ.")
    ? [
        { kind: "vertex", baseUrl: "https://aiplatform.googleapis.com/v1/publishers/google/models" },
        { kind: "genlang", baseUrl: "https://generativelanguage.googleapis.com/v1beta/models" }
      ]
    : [
        { kind: "genlang", baseUrl: "https://generativelanguage.googleapis.com/v1beta/models" },
        { kind: "vertex", baseUrl: "https://aiplatform.googleapis.com/v1/publishers/google/models" }
      ];

  const deadline = Date.now() + TOTAL_IMAGE_BUDGET_MS;
  let lastStatus = 502;
  let lastMessage = "Image generation failed.";

  for (const host of hosts) {
    let keyRejectedOnHost = false;
    for (const model of IMAGE_MODELS) {
      if (keyRejectedOnHost) break;
      const remainingMs = deadline - Date.now();
      if (remainingMs < 3_000) break;
      const timeoutMs = Math.min(MAX_IMAGE_ATTEMPT_TIMEOUT_MS, remainingMs);
      const url = `${host.baseUrl}/${encodeURIComponent(model)}:generateContent`;

      let upstream;
      try {
        upstream = await fetchWithTimeout(
          url,
          {
            method: "POST",
            headers: {
              "Content-Type": "application/json",
              "x-goog-api-key": geminiKey
            },
            body: JSON.stringify(payload)
          },
          timeoutMs
        );
      } catch (err) {
        const isAbort = err && err.name === "AbortError";
        lastStatus = isAbort ? 504 : 502;
        lastMessage = isAbort
          ? "Image generation timed out."
          : "Upstream AI network error during image generation.";
        continue;
      }

      const data = await readUtf8Json(upstream);
      if (upstream.ok) {
        const extracted = extractGenerateContentImage(data);
        if (extracted && extracted.imageBase64) {
          return jsonResponse(
            {
              imageBase64: extracted.imageBase64,
              imageMimeType: extracted.imageMimeType,
              text: normalizeAssistantOutput(extracted.text),
              model
            },
            200
          );
        }
        lastStatus = 502;
        lastMessage = "No image was returned by the model.";
        continue;
      }

      const msg =
        typeof data?.error?.message === "string" && data.error.message.trim()
          ? data.error.message.trim()
          : `Upstream image HTTP ${upstream.status}`;
      lastStatus = upstream.status;
      lastMessage = sanitizeErrorMessage(msg, geminiKey);

      if (upstream.status === 401 || isExplicitInvalidKeyMessage(msg) || !RETRYABLE_STATUSES.has(upstream.status)) {
        keyRejectedOnHost = true;
      }
    }
  }

  const safeStatus = lastStatus >= 400 && lastStatus <= 599 ? lastStatus : 502;
  return jsonResponse({ error: lastMessage }, safeStatus);
}

function extractGenerateContentImage(data) {
  const parts = data?.candidates?.[0]?.content?.parts;
  if (!Array.isArray(parts)) return null;
  let imageBase64 = "";
  let imageMimeType = "image/png";
  const textParts = [];
  for (const part of parts) {
    if (!part || part.thought === true) continue;
    const inline = part.inlineData || part.inline_data;
    if (inline && typeof inline.data === "string" && inline.data.trim() && !imageBase64) {
      imageBase64 = inline.data.replace(/\s+/g, "");
      const rawMime = typeof inline.mimeType === "string" ? inline.mimeType : inline.mime_type;
      if (typeof rawMime === "string" && rawMime.trim().startsWith("image/")) {
        imageMimeType = rawMime.trim().toLowerCase();
      }
    } else if (typeof part.text === "string" && part.text.trim()) {
      textParts.push(part.text.trim());
    }
  }
  if (!imageBase64) return null;
  return {
    imageBase64,
    imageMimeType,
    text: textParts.join("\n").trim()
  };
}

function extractGenerateContentText(data) {
  const parts = data?.candidates?.[0]?.content?.parts;
  if (!Array.isArray(parts)) return "";
  return parts
    .filter((p) => p && p.thought !== true)
    .map((p) => (typeof p.text === "string" ? p.text : ""))
    .join("")
    .trim();
}

function extractGenerateContentToolCalls(data) {
  const parts = data?.candidates?.[0]?.content?.parts;
  if (!Array.isArray(parts)) return [];
  const calls = [];
  for (const part of parts) {
    const fc = part?.functionCall || part?.function_call;
    if (fc && typeof fc.name === "string" && fc.name.trim()) {
      calls.push({
        name: fc.name.trim(),
        args: fc.args && typeof fc.args === "object" && !Array.isArray(fc.args) ? fc.args : {}
      });
    }
  }
  return calls;
}

function extractInteractionsText(data) {
  if (typeof data?.output_text === "string" && data.output_text.trim()) {
    return data.output_text.trim();
  }
  if (Array.isArray(data?.outputs)) {
    const out = data.outputs
      .flatMap((o) => {
        const oType = typeof o?.type === "string" ? o.type.toLowerCase() : "";
        if (oType === "thought" || oType === "reasoning") return [];
        const collected = [];
        if ((oType === "" || oType === "text") && typeof o?.text === "string") {
          collected.push(o.text);
        }
        if (Array.isArray(o?.content)) {
          for (const c of o.content) {
            const cType = typeof c?.type === "string" ? c.type.toLowerCase() : "";
            if ((cType === "" || cType === "text") && typeof c?.text === "string") {
              collected.push(c.text);
            }
          }
        }
        return collected;
      })
      .join("")
      .trim();
    if (out) return out;
  }
  if (Array.isArray(data?.steps)) {
    const out = data.steps
      .filter((s) => {
        const role = typeof s?.role === "string" ? s.role.toLowerCase() : "";
        const sType = typeof s?.type === "string" ? s.type.toLowerCase() : "";
        return role !== "user" && sType !== "user_input" && sType !== "thought" && sType !== "reasoning";
      })
      .flatMap((s) => {
        if (Array.isArray(s?.content)) {
          return s.content
            .filter((c) => {
              const cType = typeof c?.type === "string" ? c.type.toLowerCase() : "";
              return cType === "" || cType === "text";
            })
            .map((c) => (typeof c?.text === "string" ? c.text : ""));
        }
        return typeof s?.text === "string" ? [s.text] : [];
      })
      .join("")
      .trim();
    if (out) return out;
  }
  return "";
}

async function readUtf8Json(response) {
  try {
    const bytes = await response.arrayBuffer();
    const text = UTF8_DECODER.decode(bytes);
    return text ? JSON.parse(text) : {};
  } catch {
    return {};
  }
}

function normalizeAssistantOutput(raw) {
  if (typeof raw !== "string" || !raw) return "";
  let text = raw
    .replace(/\r\n?/g, "\n")
    .replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F\uFEFF\u200B\u200C\u200D\u2060\uFFFD]/g, "")
    .replace(/<think>[\s\S]*?<\/think>/gi, "")
    .replace(/<\/?think>/gi, "");

  // Normalize only outside fenced code/diagram blocks
  const segments = text.split(/(```[\s\S]*?```)/g);
  for (let i = 0; i < segments.length; i++) {
    if (segments[i].startsWith("```")) continue;
    segments[i] = segments[i]
      .replace(/<!--[\s\S]*?-->/g, "")
      .replace(/<br\s*\/?>/gi, "\n")
      .replace(/^\s*(?:[\$€=~]{3,})\s*$/gm, "---")
      .replace(/(?<![\dA-Za-z])(?:\${2,}|€{2,})(?![\dA-Za-z])/g, "");
  }
  return segments.join("").normalize("NFC").trim();
}

function jsonResponse(obj, status) {
  return new Response(JSON.stringify(obj), {
    status,
    headers: BASE_HEADERS
  });
}

async function getFirebaseJwks(forceRefresh = false) {
  const now = Date.now();
  if (!forceRefresh && cachedJwks && now < cachedJwksExpiresAt) {
    return cachedJwks;
  }
  const resp = await fetchWithTimeout(GOOGLE_JWK_URL, { method: "GET" }, 8_000);
  if (!resp.ok) {
    throw new AuthError("Unable to fetch Firebase public keys.");
  }
  const cacheControl = resp.headers.get("Cache-Control") || "";
  const maxAgeMatch = cacheControl.match(/max-age=(\d+)/);
  const parsedMaxAgeMs = maxAgeMatch ? parseInt(maxAgeMatch[1], 10) * 1000 : 300_000;
  const clampedMaxAgeMs = Math.min(3_600_000, Math.max(60_000, parsedMaxAgeMs));
  const json = await resp.json();
  cachedJwks = Array.isArray(json?.keys) ? json.keys : [];
  cachedJwksExpiresAt = now + clampedMaxAgeMs;
  return cachedJwks;
}

async function verifyFirebaseIdToken(token, projectId) {
  const [headerB64, payloadB64, sigB64] = token.split(".");
  let header;
  let claims;
  try {
    header = JSON.parse(decodeBase64UrlToString(headerB64));
    claims = JSON.parse(decodeBase64UrlToString(payloadB64));
  } catch {
    throw new AuthError("Malformed token.");
  }

  if (!header || typeof header !== "object" || !claims || typeof claims !== "object") {
    throw new AuthError("Malformed token.");
  }
  if (header.alg !== "RS256" || typeof header.kid !== "string" || !header.kid || header.kid.length > 128) {
    throw new AuthError("Invalid token header.");
  }

  const nowSec = Math.floor(Date.now() / 1000);
  if (typeof claims.exp !== "number" || claims.exp <= nowSec) {
    throw new AuthError("Token expired.");
  }
  if (typeof claims.iat !== "number" || claims.iat > nowSec + 300) {
    throw new AuthError("Invalid issued-at timestamp.");
  }
  if (claims.auth_time !== undefined && (typeof claims.auth_time !== "number" || claims.auth_time > nowSec + 300)) {
    throw new AuthError("Invalid auth timestamp.");
  }
  if (claims.aud !== projectId) {
    throw new AuthError("Token audience mismatch.");
  }
  if (claims.iss !== `https://securetoken.google.com/${projectId}`) {
    throw new AuthError("Token issuer mismatch.");
  }
  if (typeof claims.sub !== "string" || !claims.sub.trim() || claims.sub.length > 128) {
    throw new AuthError("Missing user subject.");
  }

  let keys = await getFirebaseJwks(false);
  let jwk = keys.find((k) => k && k.kid === header.kid);
  if (!jwk) {
    keys = await getFirebaseJwks(true);
    jwk = keys.find((k) => k && k.kid === header.kid);
  }
  if (!jwk) {
    throw new AuthError("Unknown signing key.");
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
    throw new AuthError("Invalid token signature.");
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
