const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const DB_ID = "ai-studio-android-mochyult-34e75c3d-c5ea-4396-8195-e513cfabc4fa";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are denied everywhere", async () => {
  const db = testEnv.unauthenticatedContext().firestore(DB_ID);
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("tracks").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("tracks").doc("t1").set({
      userId: ALICE_UID,
      title: "Hack",
      artist: "Anon",
      source: "AUDIUS",
      streamOrUri: "https://example.com/a.mp3",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create and partially update profile, tracks, playlists, and presets", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore(DB_ID);
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Aura Listener",
      email: "alice@example.com",
      templateId: "AURA",
      playerSkinId: "GLASS",
      blurIntensity: 0.7,
      cornerRadiusDp: 20,
      glowEnabled: true,
      lyricScale: 1.0,
      spotifyConnected: false,
      dailyStreak: 1,
      totalMinutesListened: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).update({
      templateId: "KINETIC",
      playerSkinId: "VINYL",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field shadow update
  await assertFails(
    db.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    db.collection("users").doc(ALICE_UID).update({
      templateId: "VELVET",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Track create, list, favorite toggle
  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).collection("tracks").doc("track_1").set({
      userId: ALICE_UID,
      title: "Midnight Neon",
      artist: "Aura Synth",
      album: "Nocturne",
      genre: "Electronic",
      durationMs: 210000,
      source: "AUDIUS",
      streamOrUri: "https://api.audius.co/v1/tracks/abc/stream",
      artworkUrl: "https://example.com/art.jpg",
      favorite: true,
      playCount: 1,
      cloudSyncStatus: "SYNCED",
      externalId: "abc",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).collection("tracks").get()
  );

  // Reject @DocumentId `id` field
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("tracks").doc("track_2").set({
      id: "track_2",
      userId: ALICE_UID,
      title: "Bad Track",
      artist: "Bad",
      source: "AUDIUS",
      streamOrUri: "https://example.com/b.mp3",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Playlist create
  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_1").set({
      userId: ALICE_UID,
      name: "Late Night Drive",
      description: "Moody neon cuts",
      source: "AI_DJ",
      trackIds: ["track_1"],
      moodTag: "Nocturnal",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Audio preset create
  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).collection("audioPresets").doc("preset_1").set({
      userId: ALICE_UID,
      name: "AirPods Warm",
      bandLevelsMb: [200, 100, 0, 150, 250],
      bassBoostStrength: 400,
      virtualizerStrength: 300,
      playbackSpeed: 1.0,
      playbackPitch: 1.0,
      spatial8dEnabled: false,
      crossfadeSec: 4,
      vinylCrackleEnabled: false,
      headphoneProfile: "AirPods Pro",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Listening log create (immutable)
  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).collection("listeningLogs").doc("log_1").set({
      userId: ALICE_UID,
      trackId: "track_1",
      title: "Midnight Neon",
      artist: "Aura Synth",
      genre: "Electronic",
      durationPlayedMs: 180000,
      playedAt: ts,
    })
  );
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("listeningLogs").doc("log_1").update({
      durationPlayedMs: 999999,
    })
  );
});

test("Cross-user isolation blocks reads and writes", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore(DB_ID).collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      templateId: "AURA",
      playerSkinId: "GLASS",
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 5000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore(DB_ID);
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tracks").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      templateId: "ACID",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
