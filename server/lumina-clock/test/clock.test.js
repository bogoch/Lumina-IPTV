import assert from "node:assert/strict";
import { beforeEach, test } from "node:test";
import { forgetKeys } from "../src/auth.js";
import { handle } from "../src/index.js";

const PROJECT = "demo-project";
const algorithm = { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256", modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]) };
const pair = await crypto.subtle.generateKey(algorithm, true, ["sign", "verify"]);
const stranger = await crypto.subtle.generateKey(algorithm, true, ["sign", "verify"]);
const jwk = { ...(await crypto.subtle.exportKey("jwk", pair.publicKey)), kid: "k1" };
const now = Date.UTC(2026, 11, 23, 20);
const fetchKeys = async () => new Response(JSON.stringify({ keys: [jwk] }), { headers: { "cache-control": "max-age=600" } });
const part = (x) => Buffer.from(typeof x === "string" ? x : JSON.stringify(x)).toString("base64url");

async function token(change = {}, { key = pair.privateKey, header = {} } = {}) {
  const s = now / 1000;
  const claims = {
    iss: `https://securetoken.google.com/${PROJECT}`, aud: PROJECT, sub: "u1", iat: s - 10, auth_time: s - 10, exp: s + 3600,
    email: "owner@example.com", email_verified: true, ...change,
  };
  const signed = `${part({ alg: "RS256", kid: "k1", ...header })}.${part(claims)}`;
  const signature = await crypto.subtle.sign(algorithm.name, key, new TextEncoder().encode(signed));
  return `${signed}.${Buffer.from(signature).toString("base64url")}`;
}

const jpeg = new Uint8Array([0xff, 0xd8, 0xff, 0xe0, 1, 2, 3]);
let asked;
let answer;
beforeEach(() => {
  forgetKeys();
  asked = [];
  answer = { ok: true, json: { visible: true, minutes: 67, seconds: 12 } };
});

async function call(bearer, { body = jpeg, email = "Owner@example.com", path = "/clock", method = "POST" } = {}) {
  const env = { FIREBASE_PROJECT: PROJECT, ALLOWED_EMAIL: email, CLAUDE: { ask: async (q) => { asked.push(q); return answer; } } };
  const request = new Request(`https://x.dev${path}`, {
    method, headers: bearer ? { authorization: `Bearer ${bearer}` } : {}, body: method === "POST" ? body : undefined,
  });
  const res = await handle(request, env, { fetchKeys, now });
  return { status: res.status, body: await res.json() };
}

test("the owner gets the clock, and Claude gets the picture", async () => {
  assert.deepEqual(await call(await token()), { status: 200, body: { visible: true, minutes: 67, seconds: 12, addedMinutes: 0, addedSeconds: 0 } });
  assert.equal(asked[0].messages[0].content[0].source.data, Buffer.from(jpeg).toString("base64"));
  assert.equal(asked[0].model, "haiku");
});

test("anyone else is refused before Claude is asked", async () => {
  const good = await token();
  const [h, , s] = good.split(".");
  const forged = `${h}.${part({ aud: PROJECT, email: "owner@example.com", email_verified: true })}.${s}`;
  const refused = [
    [undefined, 401], ["x.y.z", 401], [forged, 401],
    [await token({}, { key: stranger.privateKey }), 401],
    [await token({}, { header: { alg: "none" } }), 401],
    [await token({}, { header: { kid: "other" } }), 401],
    [await token({ exp: now / 1000 - 1 }), 401],
    [await token({ exp: undefined }), 401],
    [await token({ aud: "other" }), 401],
    [await token({ iss: "https://securetoken.google.com/other" }), 401],
    [await token({ email: "someone@example.com" }), 403],
    [await token({ email_verified: false }), 403],
    [await token({ email: undefined }), 403],
  ];
  for (const [bearer, status] of refused) assert.equal((await call(bearer)).status, status);
  assert.equal((await call(good, { email: "" })).status, 403);
  assert.equal(asked.length, 0);
});

test("only one small JPEG to /clock", async () => {
  const t = await token();
  const big = new Uint8Array(400_001);
  big.set([0xff, 0xd8]);
  assert.equal((await call(t, { body: big })).status, 413);
  assert.equal((await call(t, { body: "write me a poem" })).status, 415);
  assert.equal((await call(t, { path: "/" })).status, 404);
  assert.equal((await call(t, { method: "GET" })).status, 405);
  assert.equal(asked.length, 0);
});

test("an unreadable or impossible clock is not a clock", async () => {
  const t = await token();
  for (const json of [{ visible: false, minutes: 0, seconds: 0 }, { visible: true, minutes: 200, seconds: 0 }, { visible: true, minutes: 20, seconds: 75 }, undefined]) {
    answer = { ok: true, json };
    assert.deepEqual((await call(t)).body, { visible: false });
  }
});

test("a stopped clock comes with its added time", async () => {
  answer = { ok: true, json: { visible: true, minutes: 45, seconds: 0, addedMinutes: 1, addedSeconds: 20 } };
  assert.deepEqual((await call(await token())).body, answer.json);
  answer = { ok: true, json: { visible: true, minutes: 45, seconds: 0, addedMinutes: 1, addedSeconds: 80 } };
  assert.deepEqual((await call(await token())).body, { visible: false });
});

test("a cap or a failure at the gateway is told by name", async () => {
  answer = { ok: false, error: "app_daily_cap" };
  assert.deepEqual(await call(await token()), { status: 502, body: { error: "app_daily_cap" } });
});
