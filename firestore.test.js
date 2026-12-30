const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const SESSION_ID = "session-001";
const MESSAGE_ID = "msg-001";
const PROMPT_ID = "prompt-001";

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

function validProfile(uid, ts) {
  return {
    userId: uid,
    userName: "Maya User",
    userBio: "Exploring futuristic AI",
    languageCode: "en",
    autoSpeakReplies: true,
    voiceStyleId: "soft",
    voicePitch: 1.12,
    speechRate: 0.96,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validSession(uid, ts) {
  return {
    userId: uid,
    title: "Plan my productive day",
    preview: "Sure! Let's start with your top 3 priorities.",
    languageCode: "en",
    messageCount: 2,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validMessage(uid, sessionId, ts) {
  return {
    userId: uid,
    sessionId,
    sender: "USER",
    text: "Namaste Maya!",
    samplePreview: false,
    createdAt: ts,
  };
}

function validStudioPrompt(uid, ts) {
  return {
    userId: uid,
    prompt: "Neon cyberpunk temple in rainy Tokyo",
    style: "Cyberpunk",
    aspectRatioId: "1:1",
    statusNote: "Blaze plan required for image generation",
    samplePreview: true,
    createdAt: ts,
  };
}

test("Unauthenticated user: denied across all paths", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, past))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc(SESSION_ID)
      .collection("messages")
      .get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("studioPrompts").get()
  );
});

test("User profile: owner create, partial update, immutable createdAt & ghost field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Listing all users is forbidden
  await assertFails(aliceDb.collection("users").get());

  // Partial update of allowed settings fields succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      languageCode: "hi",
      voiceStyleId: "bright",
      voicePitch: 1.18,
      speechRate: 1.04,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating immutable createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / role escalation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      userName: "Future User",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject invalid language enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      languageCode: "fr",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject storing `@DocumentId` key `id`
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .set({ ...validProfile(BOB_UID, created), id: BOB_UID })
  );
});

test("Cross-user isolation: Bob cannot read or mutate Alice's profile, sessions, messages, or studioPrompts", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, past));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc(SESSION_ID)
      .set(validSession(ALICE_UID, past));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc(SESSION_ID)
      .collection("messages")
      .doc(MESSAGE_ID)
      .set(validMessage(ALICE_UID, SESSION_ID, past));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("studioPrompts")
      .doc(PROMPT_ID)
      .set(validStudioPrompt(ALICE_UID, past));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ userName: "Hijacked", updatedAt: past })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc(SESSION_ID)
      .delete()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc(SESSION_ID)
      .collection("messages")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("studioPrompts")
      .doc(PROMPT_ID)
      .get()
  );
});

test("Chat sessions & messages: Kotlin CRUD, queries, immutability, and bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 8000);
  const sessionsRef = aliceDb.collection("users").doc(ALICE_UID).collection("sessions");

  // Create session & query ordered list (matches Kotlin repository)
  await assertSucceeds(sessionsRef.doc(SESSION_ID).set(validSession(ALICE_UID, created)));
  await assertSucceeds(sessionsRef.orderBy("updatedAt", "desc").get());

  // Empty subcollection list still allowed
  const messagesRef = sessionsRef.doc(SESSION_ID).collection("messages");
  await assertSucceeds(messagesRef.orderBy("createdAt", "asc").get());

  // Create valid message
  await assertSucceeds(
    messagesRef.doc(MESSAGE_ID).set(validMessage(ALICE_UID, SESSION_ID, created))
  );

  // Messages are immutable (cannot update)
  await assertFails(messagesRef.doc(MESSAGE_ID).update({ text: "Tampered" }));

  // Wrong sessionId inside message fails
  await assertFails(
    messagesRef
      .doc("msg-002")
      .set(validMessage(ALICE_UID, "other-session", created))
  );

  // Oversized message fails
  await assertFails(
    messagesRef.doc("msg-003").set({
      ...validMessage(ALICE_UID, SESSION_ID, created),
      text: "a".repeat(12001),
    })
  );

  // Session update succeeds on allowed fields
  await assertSucceeds(
    sessionsRef.doc(SESSION_ID).update({
      preview: "Updated preview",
      messageCount: 3,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject storing `id` inside session payload
  await assertFails(
    sessionsRef
      .doc("session-002")
      .set({ ...validSession(ALICE_UID, created), id: "session-002" })
  );

  // Owner can delete message and session
  await assertSucceeds(messagesRef.doc(MESSAGE_ID).delete());
  await assertSucceeds(sessionsRef.doc(SESSION_ID).delete());
});

test("Studio prompts: owner create, list, delete; reject bad aspectRatio", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 3000);
  const promptsRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("studioPrompts");

  await assertSucceeds(promptsRef.doc(PROMPT_ID).set(validStudioPrompt(ALICE_UID, created)));
  await assertSucceeds(promptsRef.orderBy("createdAt", "desc").get());
  await assertFails(
    promptsRef.doc("bad-ratio").set({
      ...validStudioPrompt(ALICE_UID, created),
      aspectRatioId: "99:1",
    })
  );
  await assertFails(promptsRef.doc(PROMPT_ID).update({ style: "Other" }));
  await assertSucceeds(promptsRef.doc(PROMPT_ID).delete());
});
