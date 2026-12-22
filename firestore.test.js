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
