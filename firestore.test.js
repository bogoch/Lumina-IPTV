const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_lumina_123";
const BOB_UID = "bob_lumina_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

// --- 1. UNAUTHENTICATED ACCESS DENIAL ---
test("Unauthenticated users cannot read or write any Lumina TV subcollections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("playlists").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("watchHistory").get());

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_1").set({
      userId: ALICE_UID,
      name: "My IPTV",
      type: "XTREAM",
      serverUrl: "http://provider.example.com:8080",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

// --- 2. PLAYLISTS CRUD, PARTIAL UPDATES, AND RED TEAM BOUNDS ---
test("Owner can create, list, update, and delete playlists; invalid payloads and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);
  const playlistsCol = aliceDb.collection("users").doc(ALICE_UID).collection("playlists");

  // Empty list query succeeds
  await assertSucceeds(playlistsCol.get());

  // Valid Xtream create payload (mirrors Kotlin PlaylistProfile map without @DocumentId `id`)
  await assertSucceeds(
    playlistsCol.doc("pl_xtream_1").set({
      userId: ALICE_UID,
      name: "Home Fiber IPTV",
      type: "XTREAM",
      serverUrl: "http://tv.example.com:8080",
      username: "user01",
      password: "secret",
      epgUrl: "http://tv.example.com:8080/xmltv.php",
      active: true,
      lastSyncedAtMs: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update: toggle active flag
  await assertSucceeds(
    playlistsCol.doc("pl_xtream_1").update({
      active: false,
      updatedAt: updated,
    })
  );

  // Partial update: update lastSyncedAtMs
  await assertSucceeds(
    playlistsCol.doc("pl_xtream_1").update({
      lastSyncedAtMs: 1730000000000,
      updatedAt: updated,
    })
  );

  // Partial update: update pinnedCategories and hiddenCategories
  await assertSucceeds(
    playlistsCol.doc("pl_xtream_1").update({
      pinnedCategories: ["IL | SPORTS", "IL | HEBREW"],
      hiddenCategories: ["FR | KIDS", "DE | NEWS"],
      updatedAt: updated,
    })
  );

  // Reject invalid pinnedCategories type (non-list)
  await assertFails(
    playlistsCol.doc("pl_xtream_1").update({
      pinnedCategories: "not-a-list",
      hiddenCategories: [],
      updatedAt: updated,
    })
  );

  // Reject shadow/ghost field injection
  await assertFails(
    playlistsCol.doc("pl_ghost").set({
      userId: ALICE_UID,
      name: "Ghost",
      type: "M3U_URL",
      serverUrl: "http://example.com/list.m3u",
      active: true,
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject including @DocumentId `id` key in body
  await assertFails(
    playlistsCol.doc("pl_with_id").set({
      id: "pl_with_id",
      userId: ALICE_UID,
      name: "Bad ID",
      type: "M3U_URL",
      serverUrl: "http://example.com/list.m3u",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp tampering
  await assertFails(
    playlistsCol.doc("pl_future").set({
      userId: ALICE_UID,
      name: "Future",
      type: "M3U_URL",
      serverUrl: "http://example.com/list.m3u",
      active: true,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject immutable createdAt mutation on update
  await assertFails(
    playlistsCol.doc("pl_xtream_1").update({
      createdAt: updated,
      updatedAt: updated,
    })
  );

  // Reject invalid enum type
  await assertFails(
    playlistsCol.doc("pl_bad_enum").set({
      userId: ALICE_UID,
      name: "Bad Enum",
      type: "STALKER",
      serverUrl: "http://example.com",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(playlistsCol.doc("pl_xtream_1").delete());
});

// --- 3. FAVORITES CRUD & CROSS-USER ISOLATION ---
test("Owner can manage favorites; cross-user access is strictly denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const aliceFavs = aliceDb.collection("users").doc(ALICE_UID).collection("favorites");
  await assertSucceeds(
    aliceFavs.doc("live_101").set({
      userId: ALICE_UID,
      playlistId: "pl_xtream_1",
      itemKey: "101",
      contentType: "LIVE",
      title: "Sport 5 HD",
      category: "Sports",
      posterUrl: "http://example.com/logo.png",
      streamUrl: "http://example.com/live/101.m3u8",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceFavs.get());

  // Bob cannot list, read, write, or delete Alice's favorites
  const bobTargetingAlice = bobDb.collection("users").doc(ALICE_UID).collection("favorites");
  await assertFails(bobTargetingAlice.get());
  await assertFails(bobTargetingAlice.doc("live_101").get());
  await assertFails(bobTargetingAlice.doc("live_101").delete());
  await assertFails(
    bobTargetingAlice.doc("live_999").set({
      userId: BOB_UID,
      playlistId: "pl_1",
      itemKey: "999",
      contentType: "LIVE",
      title: "Hijack",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceFavs.doc("live_101").delete());
});

// --- 4. WATCH HISTORY CRUD & PROGRESS UPDATES ---
test("Owner can create and update watchHistory progress; negative durations rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);
  const histCol = aliceDb.collection("users").doc(ALICE_UID).collection("watchHistory");

  await assertSucceeds(
    histCol.doc("episode_554").set({
      userId: ALICE_UID,
      playlistId: "pl_xtream_1",
      itemKey: "554",
      contentType: "EPISODE",
      title: "Severance",
      subtitle: "S01E03",
      posterUrl: "http://example.com/poster.jpg",
      streamUrl: "http://example.com/series/554.mp4",
      positionMs: 120000,
      durationMs: 3100000,
      seriesId: "99",
      seasonNumber: 1,
      episodeNumber: 3,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Update playback position
  await assertSucceeds(
    histCol.doc("episode_554").update({
      positionMs: 450000,
      durationMs: 3100000,
      updatedAt: updated,
    })
  );

  // Negative position fails
  await assertFails(
    histCol.doc("episode_554").update({
      positionMs: -10,
      updatedAt: updated,
    })
  );

  await assertSucceeds(histCol.get());
});

// --- 5. ACCOUNT SETTINGS (HIGHLIGHTLY KEY SYNC) ---
test("Owner can save and read settings/app; other users, other doc ids and extra fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const aliceSettings = aliceDb.collection("users").doc(ALICE_UID).collection("settings");

  await assertSucceeds(aliceSettings.doc("app").set({ highlightlyKey: "abc123", updatedAt: now }));
  await assertSucceeds(aliceSettings.doc("app").get());
  // Deleting the key on purpose is stored as an empty string
  await assertSucceeds(aliceSettings.doc("app").set({ highlightlyKey: "", updatedAt: now }));

  // Only the "app" document, only the two known fields, bounded size, past timestamp
  await assertFails(aliceSettings.doc("other").set({ highlightlyKey: "abc", updatedAt: now }));
  await assertFails(aliceSettings.doc("app").set({ highlightlyKey: "abc", updatedAt: now, extra: true }));
  await assertFails(aliceSettings.doc("app").set({ highlightlyKey: "x".repeat(201), updatedAt: now }));
  await assertFails(aliceSettings.doc("app").set({ highlightlyKey: 42, updatedAt: now }));
  await assertFails(aliceSettings.doc("app").set({ highlightlyKey: "abc", updatedAt: new Date(Date.now() + 3600000) }));
  await assertFails(aliceSettings.get()); // no listing

  // Another signed-in user can neither read nor write it
  const bobView = bobDb.collection("users").doc(ALICE_UID).collection("settings").doc("app");
  await assertFails(bobView.get());
  await assertFails(bobView.set({ highlightlyKey: "evil", updatedAt: now }));

  // Signed-out access fails
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("settings").doc("app").get());
});
