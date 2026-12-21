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

function pastDate(offsetMs = 10000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated user cannot read or write any user collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("bookmarks").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hacker",
      preferredLanguage: "ENGLISH",
      targetYear: 2027,
      questionsSolved: 0,
      correctAnswers: 0,
      currentStreak: 0,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("UserProfile create, valid partial update, and security bounds", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Aarav Sharma",
      preferredLanguage: "HINGLISH",
      targetYear: 2027,
      questionsSolved: 5,
      correctAnswers: 4,
      currentStreak: 3,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "ENGLISH",
      questionsSolved: 6,
      correctAnswers: 5,
      currentStreak: 4,
      updatedAt: pastDate(1000),
    })
  );

  // Cannot list /users
  await assertFails(alice.collection("users").get());

  // Cross-user denied
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(500),
    })
  );

  // Cannot set correctAnswers > questionsSolved
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      questionsSolved: 6,
      correctAnswers: 9,
      updatedAt: pastDate(500),
    })
  );

  // Cannot mutate createdAt
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Future timestamp rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Future User",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("StudySession and SessionMessage lifecycle & parent existence check", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Message without existing session fails
  await assertFails(
    alice
      .collection("users").doc(ALICE_UID)
      .collection("sessions").doc("missing_sess")
      .collection("messages").doc("msg_1")
      .set({
        userId: ALICE_UID,
        role: "USER",
        text: "Orphan message",
        hasImage: false,
        createdAt: created,
      })
  );

  // Valid session create (NO @DocumentId `id` field)
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set({
      userId: ALICE_UID,
      title: "Electrostatics Gauss Law",
      subject: "PHYSICS",
      chapter: "Electric Charges and Fields",
      language: "ENGLISH",
      messageCount: 1,
      lastPreview: "Explain Gauss Law intuition",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid message create
  await assertSucceeds(
    alice
      .collection("users").doc(ALICE_UID)
      .collection("sessions").doc("sess_1")
      .collection("messages").doc("msg_1")
      .set({
        userId: ALICE_UID,
        role: "USER",
        text: "Explain Gauss Law intuition",
        hasImage: false,
        createdAt: created,
      })
  );

  // Message updates are forbidden (immutable chat log)
  await assertFails(
    alice
      .collection("users").doc(ALICE_UID)
      .collection("sessions").doc("sess_1")
      .collection("messages").doc("msg_1")
      .update({ text: "Tampered" })
  );

  // Valid session list matches Kotlin query
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("sessions").get());
});

test("RevisionBookmark create, optional keys omitted, partial toggle & shadow field rejection", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  // Optional fields ncertRef & trick omitted
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1").set({
      userId: ALICE_UID,
      title: "N2O4 vs NO2 Trap",
      subject: "CHEMISTRY",
      chapter: "p-Block Elements",
      kind: "TRAP",
      content: "Check dimerization stability carefully.",
      mastered: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Optional fields included
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_2").set({
      userId: ALICE_UID,
      title: "C4 vs C3 Photorespiration",
      subject: "BIOLOGY",
      chapter: "Photosynthesis in Higher Plants",
      kind: "SHORTCUT",
      content: "Kranz anatomy keeps CO2 high near RuBisCO.",
      ncertRef: "Class 11 Bio, Ch 13",
      trick: "Think Bundle Sheath = CO2 bunker.",
      mastered: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update toggling mastered
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1").update({
      mastered: true,
      updatedAt: pastDate(1000),
    })
  );

  // Extra @DocumentId `id` field rejected on create
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_3").set({
      id: "bm_3",
      userId: ALICE_UID,
      title: "Bad payload",
      subject: "PHYSICS",
      chapter: "Optics",
      kind: "CONCEPT",
      content: "Should fail because id is inside body.",
      mastered: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Ghost field rejected on update
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1").update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );
});

test("DrillAttempt create & immutable enforcement", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("drillAttempts").doc("att_1").set({
      userId: ALICE_UID,
      subject: "BIOLOGY",
      chapter: "Cell Cycle and Division",
      questionType: "ASSERTION_REASON",
      questionText: "Assertion: Meiosis II resembles mitosis...",
      selectedOption: "A",
      correctOption: "A",
      correct: true,
      trapNote: "Watch for DNA replication mention before Meiosis II.",
      shortcut: "No S-phase between Meiosis I and II!",
      createdAt: created,
    })
  );

  // Cannot update historical attempt
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("drillAttempts").doc("att_1").update({
      correct: false,
    })
  );

  // Invalid subject enum rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("drillAttempts").doc("att_2").set({
      userId: ALICE_UID,
      subject: "GENERAL",
      chapter: "Mixed",
      questionType: "MCQ",
      questionText: "Invalid subject test",
      selectedOption: "B",
      correctOption: "A",
      correct: false,
      trapNote: "",
      shortcut: "",
      createdAt: created,
    })
  );

  // Valid list
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("drillAttempts").get());
});
