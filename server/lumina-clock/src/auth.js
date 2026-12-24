const KEYS_URL = "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";
const CLOCK_SKEW_S = 60;

let cached = { keys: [], until: 0 };

const bytes = (b64url) => {
  const b64 = b64url.replace(/-/g, "+").replace(/_/g, "/");
  return Uint8Array.from(atob(b64), (c) => c.charCodeAt(0));
};
const json = (b64url) => JSON.parse(new TextDecoder().decode(bytes(b64url)));

async function googleKeys(fetchKeys, now) {
  if (now < cached.until) return cached.keys;
  const res = await fetchKeys(KEYS_URL);
  if (!res.ok) throw new Error("keys unavailable");
  const maxAge = Number(/max-age=(\d+)/.exec(res.headers.get("cache-control") ?? "")?.[1] ?? 300);
  cached = { keys: (await res.json()).keys ?? [], until: now + maxAge * 1000 };
  return cached.keys;
}

export const forgetKeys = () => { cached = { keys: [], until: 0 }; };

/** The verified claims of a Firebase ID token of [project], or null when anything about it is wrong. */
export async function verifyFirebaseToken(token, project, { fetchKeys = fetch, now = Date.now() } = {}) {
  const parts = token.split(".");
  if (parts.length !== 3 || token.length > 4096) return null;
  let header, claims, signature;
  try {
    header = json(parts[0]);
    claims = json(parts[1]);
    signature = bytes(parts[2]);
  } catch {
    return null;
  }
  if (header?.alg !== "RS256" || typeof header.kid !== "string" || !claims) return null;
  const seconds = now / 1000;
  const isCurrent = claims.exp > seconds && claims.iat <= seconds + CLOCK_SKEW_S && claims.auth_time <= seconds + CLOCK_SKEW_S;
  if (!isCurrent || claims.aud !== project || claims.iss !== `https://securetoken.google.com/${project}`) return null;
  if (typeof claims.sub !== "string" || !claims.sub) return null;

  const jwk = (await googleKeys(fetchKeys, now)).find((k) => k.kid === header.kid);
  if (!jwk) return null;
  const algorithm = { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" };
  const key = await crypto.subtle.importKey("jwk", { kty: jwk.kty, n: jwk.n, e: jwk.e }, algorithm, false, ["verify"]);
  const isSigned = await crypto.subtle.verify(algorithm, key, signature, new TextEncoder().encode(`${parts[0]}.${parts[1]}`));
  return isSigned ? claims : null;
}
