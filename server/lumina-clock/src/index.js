import { verifyFirebaseToken } from "./auth.js";

const MAX_IMAGE_BYTES = 400_000;

const QUESTION = `This is a frame of a football (soccer) TV broadcast. Read the running match clock in the score graphic, \
such as 67:12, exactly as shown.
- It is not a clock of the day, a score, a date, or the small separate count of added time (such as +2:10).
- Set visible to false when there is no match clock, when any digit is unclear, or when the frame is an ad, a studio or a replay without it. Never guess.
- When visible is false, minutes and seconds are 0.`;

const SCHEMA = {
  type: "object",
  properties: {
    visible: { type: "boolean" },
    minutes: { type: "integer" },
    seconds: { type: "integer" },
  },
  required: ["visible", "minutes", "seconds"],
  additionalProperties: false,
};

const reply = (status, body) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json", "cache-control": "no-store" },
  });

/** The body, or null when it is over [limit]: the length header can be missing or wrong. */
async function readLimited(request, limit) {
  if (Number(request.headers.get("content-length") ?? 0) > limit || !request.body) return null;
  const chunks = [];
  let size = 0;
  for await (const chunk of request.body) {
    size += chunk.length;
    if (size > limit) return null;
    chunks.push(chunk);
  }
  const all = new Uint8Array(size);
  let at = 0;
  for (const chunk of chunks) {
    all.set(chunk, at);
    at += chunk.length;
  }
  return all;
}

function base64(data) {
  let text = "";
  for (let i = 0; i < data.length; i += 0x8000) text += String.fromCharCode(...data.subarray(i, i + 0x8000));
  return btoa(text);
}

export async function handle(request, env, options) {
  const url = new URL(request.url);
  if (url.pathname !== "/clock") return reply(404, { error: "not_found" });
  if (request.method !== "POST") return reply(405, { error: "method" });

  const token = /^Bearer (\S+)$/.exec(request.headers.get("authorization") ?? "")?.[1];
  if (!token) return reply(401, { error: "sign_in" });
  let claims;
  try {
    claims = await verifyFirebaseToken(token, env.FIREBASE_PROJECT, options);
  } catch {
    return reply(503, { error: "keys" });
  }
  if (!claims) return reply(401, { error: "sign_in" });
  const allowed = (env.ALLOWED_EMAIL ?? "").trim().toLowerCase();
  if (!allowed || claims.email_verified !== true || String(claims.email).toLowerCase() !== allowed) {
    return reply(403, { error: "not_allowed" });
  }

  const image = await readLimited(request, MAX_IMAGE_BYTES);
  if (!image) return reply(413, { error: "too_big" });
  if (image[0] !== 0xff || image[1] !== 0xd8) return reply(415, { error: "not_jpeg" });

  const answer = await env.CLAUDE.ask({
    app: "lumina-clock",
    model: "haiku",
    effort: "low",
    maxTokens: 2000,
    schema: SCHEMA,
    messages: [{
      role: "user",
      content: [
        { type: "image", source: { type: "base64", media_type: "image/jpeg", data: base64(image) } },
        { type: "text", text: QUESTION },
      ],
    }],
  }).catch(() => null);
  if (!answer?.ok) return reply(502, { error: String(answer?.error ?? "claude") });

  const { visible, minutes, seconds } = answer.json ?? {};
  const isClock = visible === true && Number.isInteger(minutes) && Number.isInteger(seconds) &&
    minutes >= 0 && minutes <= 130 && seconds >= 0 && seconds <= 59;
  return reply(200, isClock ? { visible: true, minutes, seconds } : { visible: false });
}

export default { fetch: (request, env) => handle(request, env) };
