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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate() {
  return new Date(Date.now() - 2000);
}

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

test("Unauthenticated user cannot read or write user profiles", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      planTier: "free",
      welcomeImageReady: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Authenticated user can create and update own profile with valid planTier", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@gmail.com",
      displayName: "Alice",
      planTier: "free",
      welcomeImageReady: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planTier: "pro",
      welcomeImageReady: true,
      welcomeImagePrompt: "Futuristic welcome for alice@gmail.com",
      updatedAt: pastDate(),
    })
  );
});

test("Profile rejects invalid planTier, ghost fields, and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  // Invalid planTier
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@gmail.com",
      displayName: "Alice",
      planTier: "enterprise_hacked",
      welcomeImageReady: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Ghost field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@gmail.com",
      displayName: "Alice",
      planTier: "pro",
      welcomeImageReady: false,
      isAdmin: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid seed for Alice, then Bob tries to read/write
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@gmail.com",
      displayName: "Alice",
      planTier: "spark",
      welcomeImageReady: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      planTier: "free",
      updatedAt: pastDate(),
    })
  );
});

test("Chat sessions and messages enforce parent existence and user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  // Message without parent chat fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("chats")
      .doc("chat_1")
      .collection("messages")
      .doc("msg_1")
      .set({
        userId: ALICE_UID,
        sender: "user",
        agentRole: "general",
        text: "Hola agente",
        createdAt: now,
      })
  );

  // Create parent chat
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("chats")
      .doc("chat_1")
      .set({
        userId: ALICE_UID,
        title: "Guión corto",
        agentRole: "video_director",
        lastMessage: "Hola agente",
        messageCount: 1,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Create message inside existing chat
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("chats")
      .doc("chat_1")
      .collection("messages")
      .doc("msg_1")
      .set({
        userId: ALICE_UID,
        sender: "user",
        agentRole: "video_director",
        text: "Hazme un guión de 45 segundos",
        createdAt: now,
      })
  );

  // Bob cannot list Alice's chats or messages
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("chats").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("chats")
      .doc("chat_1")
      .collection("messages")
      .get()
  );
});

test("Saved creations enforce ownership and schema bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("creations")
      .doc("creation_1")
      .set({
        userId: ALICE_UID,
        toolId: "short_video_script",
        toolTitle: "Guión Video Corto (30-60s)",
        category: "Video",
        promptInput: "IA en 2026",
        outputText: "Escena 1: Gancho...",
        isFavorite: false,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("creations").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("creations").get()
  );
});
