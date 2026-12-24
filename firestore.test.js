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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

test("Unauthenticated users cannot read or write profiles or matchmaking", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("matchQueue").where("status", "==", "WAITING").get());
});

test("Owner can create and update their own UserProfile; cross-user access denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      preferredLanguage: "English",
      proficiencyLevel: "Intermediate",
      interests: ["Travel", "Daily Life"],
      subscriptionTier: "FREE",
      dailyAiSessionsUsed: 0,
      totalSpeakingMinutes: 0,
      completedConversations: 0,
      completedInterviews: 0,
      vocabScore: 52,
      grammarScore: 55,
      confidenceScore: 48,
      streakDays: 1,
      weeklyMinutes: [0, 0, 0, 0, 0, 0, 0],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "Spanish",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject cross-user read and immutable createdAt overwrite
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("User sessions are isolated and disallow ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set({
      userId: ALICE_UID,
      sessionType: "AI_PARTNER",
      title: "Cozy Cafe",
      category: "Daily Conversations",
      language: "English",
      proficiencyLevel: "Intermediate",
      durationSeconds: 180,
      messageCount: 5,
      confidenceScore: 78,
      grammarScore: 74,
      vocabularyScore: 80,
      fluencySummary: "Great flow!",
      strengths: ["Friendly tone"],
      improvements: ["Add more details"],
      betterStructureTip: "Use examples.",
      corrections: [],
      createdAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_bad").set({
      id: "sess_bad",
      userId: ALICE_UID,
      sessionType: "AI_PARTNER",
      title: "Bad",
      category: "Daily Conversations",
      language: "English",
      proficiencyLevel: "Intermediate",
      durationSeconds: 60,
      createdAt: now,
    })
  );
});

test("Matchmaking queue allows matching WAITING entries and denies unfiltered reads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("matchQueue").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      language: "English",
      proficiencyLevel: "Intermediate",
      activityType: "Daily Conversations",
      sessionMinutes: 10,
      interests: ["Travel"],
      status: "WAITING",
      roomId: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("matchQueue").where("status", "==", "WAITING").get());
  await assertFails(bobDb.collection("matchQueue").get());

  // Bob creates a room with Alice and marks Alice's queue entry MATCHED
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_1").set({
      memberUids: [BOB_UID, ALICE_UID],
      memberNames: ["Bob", "Alice"],
      hostUserId: BOB_UID,
      language: "English",
      proficiencyLevel: "Intermediate",
      activityType: "Daily Conversations",
      topicPrompt: "What made your week brighter?",
      durationMinutes: 10,
      status: "ACTIVE",
      videoEnabled: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("matchQueue").doc(ALICE_UID).update({
      status: "MATCHED",
      roomId: "room_1",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    bobDb.collection("rooms").doc("room_1").collection("messages").doc("msg_1").set({
      memberUids: [BOB_UID, ALICE_UID],
      senderId: BOB_UID,
      senderName: "Bob",
      text: "Hey Alice!",
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_1").collection("messages").where("memberUids", "array-contains", ALICE_UID).get()
  );
});

const DAY = 86400000;

async function seedUser(extra) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const past = new Date(Date.now() - 60 * DAY);
    await ctx.firestore().collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID, displayName: "Alice", preferredLanguage: "English",
      proficiencyLevel: "Intermediate", subscriptionTier: "FREE",
      createdAt: past, updatedAt: past, ...extra,
    });
  });
  return testEnv.authenticatedContext(ALICE_UID).firestore().collection("users").doc(ALICE_UID);
}

const premium = (daysAgo, extra = {}) => ({
  subscriptionTier: "PREMIUM",
  subscriptionStartedAt: new Date(Date.now() - daysAgo * DAY - 3600000),
  subscriptionEndsAt: new Date(Date.now() + (30 - daysAgo) * DAY),
  ...extra,
});

const claim = (ref) => {
  const app = require("firebase/compat/app");
  const { FieldValue } = (app.default || app).firestore;
  return ref.update({ lastInterviewAt: FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp() });
};

test("Users cannot grant themselves Premium or edit subscription dates", async () => {
  const ref = await seedUser({});
  await assertFails(ref.update({ subscriptionTier: "PREMIUM", updatedAt: new Date() }));
  await assertFails(ref.update({ subscriptionEndsAt: new Date(Date.now() + DAY), updatedAt: new Date() }));
});

test("Interview allowed once on day 0 and day 3", async () => {
  for (const day of [0, 3]) {
    const ref = await seedUser(premium(day));
    await assertSucceeds(claim(ref));
    await assertFails(claim(ref));
  }
});

test("Interview refused on off days, when expired, and for free users", async () => {
  for (const data of [premium(1), premium(2), premium(33), {}]) {
    await assertFails(claim(await seedUser(data)));
  }
});

test("Queue owner can read a missing entry, then delete and rejoin", async () => {
  const ref = testEnv.authenticatedContext(ALICE_UID).firestore().collection("matchQueue").doc(ALICE_UID);
  const entry = () => {
    const now = new Date(Date.now() - 1000);
    return {
      userId: ALICE_UID, displayName: "Alice", language: "English", proficiencyLevel: "Intermediate",
      activityType: "Daily Conversations", sessionMinutes: 10, interests: ["Travel"],
      status: "WAITING", roomId: "", createdAt: now, updatedAt: now,
    };
  };
  await assertSucceeds(ref.get());
  await assertSucceeds(ref.delete());
  await assertSucceeds(ref.set(entry()));
  await assertSucceeds(ref.delete());
  await assertSucceeds(ref.set(entry()));
});
