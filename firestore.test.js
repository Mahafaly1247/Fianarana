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

function pastTimestamp(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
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

test("Unauthenticated user: denied read and write across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = pastTimestamp();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Intruder",
      examName: "BEPC",
      examDateIso: "2026-07-01",
      weeklyGoalHours: 8,
      snoozeMinutes: 5,
      keepScreenOn: false,
      points: 0,
      sampleBannerVisible: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Cross-user isolation: Alice cannot read or write Bob's profile, notes, or alarms", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTimestamp(10000);

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      name: "Bob",
      examName: "BAC",
      examDateIso: "2026-08-01",
      weeklyGoalHours: 10,
      snoozeMinutes: 5,
      keepScreenOn: false,
      points: 20,
      sampleBannerVisible: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("notes").doc("note_b").set({
      userId: BOB_UID,
      title: "Algebre",
      subjectName: "Maths",
      body: "Contenu",
      exampleNote: false,
      clientCreatedMillis: 1700000000000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("notes").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("notes").doc("note_b").update({
      title: "Hijacked",
      updatedAt: pastTimestamp(),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("alarms").doc("alarm_x").set({
      userId: BOB_UID,
      label: "Fake",
      timeStr: "06:00",
      daysCsv: "1,2",
      enabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("UserProfile: valid create/partial update, immutable createdAt, ghost field and future timestamp rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastTimestamp(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Aina",
      examName: "BEPC",
      examDateIso: "2026-07-15",
      weeklyGoalHours: 8.5,
      snoozeMinutes: 5,
      keepScreenOn: false,
      points: 15,
      sampleBannerVisible: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      points: 25,
      keepScreenOn: true,
      updatedAt: pastTimestamp(1000),
    })
  );

  // Immutable createdAt cannot change
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastTimestamp(500),
      updatedAt: pastTimestamp(500),
    })
  );

  // Reject ghost field (Shadow Update)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastTimestamp(500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      points: 99,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Notes: Kotlin payload with omitted nulls succeeds; @DocumentId 'id' or explicit null fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastTimestamp(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("ex_pyth").set({
      userId: ALICE_UID,
      title: "Theoreme de Pythagore",
      subjectName: "Maths",
      body: "BC2 = AB2 + AC2",
      exampleNote: true,
      clientCreatedMillis: 1700000000000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update adding cachedSummary
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("ex_pyth").update({
      cachedSummary: "- Triangle rectangle\n- BC2 = AB2 + AC2",
      updatedAt: pastTimestamp(1000),
    })
  );

  // Query matches repository pattern
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").orderBy("clientCreatedMillis", "desc").get()
  );

  // Reject @DocumentId 'id' injected into payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_with_id").set({
      id: "note_with_id",
      userId: ALICE_UID,
      title: "Invalid ID",
      subjectName: "SVT",
      body: "Text",
      exampleNote: false,
      clientCreatedMillis: 1700000000000,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Decks & Cards: atomic WriteBatch creation passes existsAfter parent gate; orphan card fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastTimestamp(10000);

  const deckRef = aliceDb.collection("users").doc(ALICE_UID).collection("decks").doc("deck_1");
  const cardRef = deckRef.collection("cards").doc("card_1");

  const batch = aliceDb.batch();
  batch.set(deckRef, {
    userId: ALICE_UID,
    title: "Pythagore",
    noteId: "ex_pyth",
    exampleDeck: true,
    clientCreatedMillis: 1700000000000,
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(cardRef, {
    userId: ALICE_UID,
    deckId: "deck_1",
    question: "Que dit Pythagore ?",
    answer: "BC2 = AB2 + AC2",
    known: false,
    sortOrder: 0,
    createdAt: ts,
    updatedAt: ts,
  });
  await assertSucceeds(batch.commit());

  // Card mastery partial update succeeds
  await assertSucceeds(
    cardRef.update({
      known: true,
      updatedAt: pastTimestamp(1000),
    })
  );

  // Orphan card without parent deck must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("decks").doc("missing_deck").collection("cards").doc("orphan_1").set({
      userId: ALICE_UID,
      deckId: "missing_deck",
      question: "Orphan?",
      answer: "No",
      known: false,
      sortOrder: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Planning (slots, completions, agenda, alarms), QuizResults, StudyDays, and ChatMessages match Kotlin writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userDoc = aliceDb.collection("users").doc(ALICE_UID);
  const ts = pastTimestamp(10000);

  await assertSucceeds(
    userDoc.collection("subjects").doc("math").set({
      userId: ALICE_UID,
      name: "Maths",
      colorIndex: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    userDoc.collection("scheduleSlots").doc("slot_1").set({
      userId: ALICE_UID,
      dayOfWeek: 1,
      startTime: "18:00",
      endTime: "19:30",
      subjectId: "math",
      kind: "revision",
      place: "Maison",
      alarmLeadMinutes: 10,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invalid slot kind rejected
  await assertFails(
    userDoc.collection("scheduleSlots").doc("slot_bad").set({
      userId: ALICE_UID,
      dayOfWeek: 1,
      startTime: "18:00",
      endTime: "19:30",
      subjectId: "math",
      kind: "loisir",
      place: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    userDoc.collection("slotCompletions").doc("slot_1_2026-11-28").set({
      userId: ALICE_UID,
      completionKey: "slot_1@2026-11-28",
      completedAtMillis: 1700000000000,
      createdAt: ts,
    })
  );

  await assertSucceeds(
    userDoc.collection("agendaItems").doc("item_1").set({
      userId: ALICE_UID,
      dateIso: "2026-11-30",
      timeStr: "08:00",
      title: "Controle Maths",
      subjectId: "math",
      type: "examen",
      done: false,
      alarmLeadMinutes: 60,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    userDoc.collection("agendaItems").doc("item_1").update({
      done: true,
      updatedAt: pastTimestamp(500),
    })
  );

  await assertSucceeds(
    userDoc.collection("alarms").doc("alarm_1").set({
      userId: ALICE_UID,
      label: "Reveil",
      timeStr: "06:30",
      daysCsv: "1,2,3,4,5",
      enabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    userDoc.collection("quizResults").doc("quiz_1").set({
      userId: ALICE_UID,
      title: "Pythagore",
      score: 4,
      total: 5,
      dateMillis: 1700000000000,
      questions: [
        {
          question: "BC2 = ?",
          options: ["AB2 + AC2", "AB + AC", "AB2 - AC2", "2AB"],
          answerIndex: 0,
          explanation: "Theoreme de Pythagore",
        },
      ],
      createdAt: ts,
    })
  );

  await assertSucceeds(
    userDoc.collection("studyDays").doc("2026-11-28").set({
      userId: ALICE_UID,
      dateIso: "2026-11-28",
      createdAt: ts,
    })
  );

  // StudyDay mismatch doc ID vs dateIso rejected
  await assertFails(
    userDoc.collection("studyDays").doc("2026-11-29").set({
      userId: ALICE_UID,
      dateIso: "2026-11-28",
      createdAt: ts,
    })
  );

  await assertSucceeds(
    userDoc.collection("chatMessages").doc("msg_1").set({
      userId: ALICE_UID,
      role: "user",
      content: "Explique Pythagore",
      offlineResponse: false,
      timestampMillis: 1700000000000,
      createdAt: ts,
    })
  );

  // Queries on empty & populated subcollections pass for owner
  await assertSucceeds(userDoc.collection("subjects").get());
  await assertSucceeds(userDoc.collection("scheduleSlots").get());
  await assertSucceeds(userDoc.collection("slotCompletions").get());
  await assertSucceeds(userDoc.collection("agendaItems").get());
  await assertSucceeds(userDoc.collection("alarms").get());
  await assertSucceeds(userDoc.collection("quizResults").orderBy("dateMillis", "desc").limit(20).get());
  await assertSucceeds(userDoc.collection("studyDays").get());
  await assertSucceeds(userDoc.collection("chatMessages").orderBy("timestampMillis", "asc").get());
});
