const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const CHARLIE_UID = "charlie_uid_003";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function validUserProfile(uid, ts = pastDate()) {
  return {
    userId: uid,
    displayName: "Aarav Sharma",
    email: "aarav@example.com",
    targetExam: "UPSC CSE 2027",
    dailyGoalMinutes: 180,
    streakDays: 12,
    lastBackupEpochMs: Date.now() - 1000,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validApplication(uid, ts = pastDate()) {
  return {
    userId: uid,
    examName: "GATE CS 2027",
    conductingBody: "IIT Madras",
    category: "ENGINEERING",
    applicationNumber: "GATE27CS104928",
    loginPassword: "SavedPortalPass#99",
    portalUrl: "https://gate.iitm.ac.in",
    status: "APPLIED",
    lastDateEpochMs: Date.now() + 86400000 * 10,
    admitCardDateEpochMs: Date.now() + 86400000 * 40,
    examDateEpochMs: Date.now() + 86400000 * 60,
    resultDateEpochMs: Date.now() + 86400000 * 90,
    answerKeyNotes: "Official key releases 1 week after exam",
    resultSummary: "",
    scoreObtained: 0.0,
    totalMarks: 100.0,
    percentile: 0.0,
    questionPaperTitle: "",
    questionPaperUri: "",
    admitCardTitle: "",
    admitCardUri: "",
    notes: "Revise OS and DBMS",
    alertsEnabled: true,
    calendarSynced: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validAnalysis(uid, ts = pastDate()) {
  return {
    userId: uid,
    applicationId: "app_1",
    examTitle: "GATE CS Mock #4",
    examDateEpochMs: Date.now() - 86400000,
    positiveMark: 2.0,
    negativeMark: 0.66,
    totalQuestions: 65,
    correctCount: 44,
    wrongCount: 12,
    unattemptedCount: 9,
    scoreObtained: 80.08,
    maxScore: 130.0,
    accuracyPercent: 78.57,
    summary: "Strong algorithms performance; improve operating systems synchronization.",
    weakTopics: [
      {
        topic: "Operating Systems",
        accuracyPercent: 45.0,
        severity: "HIGH",
        recommendation: "Practice Banker's algorithm and paging numericals.",
      },
    ],
    wrongQuestions: [
      {
        questionNumber: 14,
        questionText: "Page fault rate under Belady anomaly",
        userAnswer: "B",
        correctAnswer: "C",
        topic: "Operating Systems",
        explanation: "FIFO suffers from Belady's anomaly whereas LRU does not.",
      },
    ],
    practiceQuestions: [
      {
        questionNumber: 1,
        topic: "Operating Systems",
        questionText: "Which page replacement algorithm never exhibits Belady's anomaly?",
        options: ["A) FIFO", "B) LRU", "C) Random", "D) Second Chance"],
        correctAnswer: "B",
        explanation: "LRU is a stack algorithm so increasing frames never increases page faults.",
      },
    ],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validStudyProfile(uid, ts = pastDate()) {
  return {
    userId: uid,
    displayName: "Aarav",
    targetExam: "GATE CS 2027",
    currentSubject: "Algorithms & DP",
    studyMode: "POMODORO",
    availabilityStatus: "ONLINE",
    bio: "Looking for 50/10 Pomodoro study partner for CS fundamentals.",
    streakDays: 12,
    publicVisible: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validStudyRoom(creatorUid, memberUids, ts = pastDate()) {
  return {
    creatorId: creatorUid,
    roomTitle: "GATE CS Sprint",
    targetExam: "GATE CS 2027",
    currentTopic: "Dynamic Programming",
    memberUids,
    memberNames: ["Aarav", "Priya"],
    roomStatus: "ACTIVE",
    focusMinutes: 50,
    createdAt: ts,
    updatedAt: ts,
  };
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

// 1. Unauthenticated denial across every collection
test("Unauthenticated users are blocked from all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("applications").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("analyses").get());
  await assertFails(unauth.collection("study_profiles").where("publicVisible", "==", true).get());
  await assertFails(unauth.collection("study_rooms").where("memberUids", "array-contains", ALICE_UID).get());
});

// 2. Private UserProfile CRUD + cross-user & ghost-field protection
test("UserProfile: owner CRUD succeeds; cross-user, future timestamp, and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID, created)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update preserving createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      targetExam: "UPSC CSE 2028",
      streakDays: 13,
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user PII read blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  // Immutable createdAt change blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
  // Ghost field blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );
  // Future timestamp blocked
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(validUserProfile(BOB_UID, new Date(Date.now() + 60000)))
  );
});

// 3. ExamApplication private subcollection CRUD, partial updates, and isolation
test("ExamApplication: owner create/list/partial-update/delete succeed; cross-user and extra @DocumentId fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const appsRef = aliceDb.collection("users").doc(ALICE_UID).collection("applications");

  await assertSucceeds(appsRef.doc("app_1").set(validApplication(ALICE_UID)));
  await assertSucceeds(appsRef.get());

  // Partial status + score update
  await assertSucceeds(
    appsRef.doc("app_1").update({
      status: "RESULT_DECLARED",
      scoreObtained: 82.5,
      percentile: 99.1,
      calendarSynced: true,
      updatedAt: pastDate(1000),
    })
  );

  // Invalid status enum fails
  await assertFails(
    appsRef.doc("app_1").update({
      status: "HACKED_STATUS",
      updatedAt: pastDate(500),
    })
  );

  // Extra `id` field fails (protects @DocumentId contract)
  await assertFails(
    appsRef.doc("app_2").set({
      ...validApplication(ALICE_UID),
      id: "app_2",
    })
  );

  // Cross-user access fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("applications").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("applications").doc("app_1").get());

  await assertSucceeds(appsRef.doc("app_1").delete());
});

// 4. AnswerKeyAnalysis subcollection CRUD + bounds checks
test("AnswerKeyAnalysis: owner create/list/delete succeed; cross-user and oversized fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("analyses");

  await assertSucceeds(ref.doc("an_1").set(validAnalysis(ALICE_UID)));
  await assertSucceeds(ref.get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("analyses").get());
  await assertFails(
    ref.doc("an_2").set({
      ...validAnalysis(ALICE_UID),
      accuracyPercent: 150.0,
    })
  );
  await assertSucceeds(ref.doc("an_1").delete());
});

// 5. Public zero-PII StudyProfile discovery + query alignment
test("StudyProfile: public discovery query succeeds; unfiltered query and cross-user write fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("study_profiles").doc(ALICE_UID).set(validStudyProfile(ALICE_UID)));

  // Filtered discovery query matching rules
  await assertSucceeds(bobDb.collection("study_profiles").where("publicVisible", "==", true).get());
  // Unfiltered query must fail
  await assertFails(bobDb.collection("study_profiles").get());
  // Bob cannot overwrite Alice's profile
  await assertFails(
    bobDb.collection("study_profiles").doc(ALICE_UID).update({
      bio: "Hijacked",
      updatedAt: pastDate(500),
    })
  );
  // Owner can check own non-existent profile doc
  await assertSucceeds(bobDb.collection("study_profiles").doc(BOB_UID).get());
});

// 6. StudyRoom & Messages member-scoped access + terminal state locking
test("StudyRoom and Messages: members can chat and end session; non-members and post-end updates fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  const members = [ALICE_UID, BOB_UID];
  await assertSucceeds(aliceDb.collection("study_rooms").doc("room_1").set(validStudyRoom(ALICE_UID, members)));

  // Member-filtered list succeeds; unfiltered fails
  await assertSucceeds(bobDb.collection("study_rooms").where("memberUids", "array-contains", BOB_UID).get());
  await assertFails(bobDb.collection("study_rooms").get());
  // Non-member get fails
  await assertFails(charlieDb.collection("study_rooms").doc("room_1").get());

  // Member sends message
  const msgPayload = {
    roomId: "room_1",
    senderId: BOB_UID,
    senderName: "Priya",
    text: "Starting 50 min DP sprint now!",
    messageType: "CHAT",
    memberUids: members,
    createdAt: pastDate(2000),
  };
  await assertSucceeds(
    bobDb.collection("study_rooms").doc("room_1").collection("messages").doc("msg_1").set(msgPayload)
  );
  await assertSucceeds(
    aliceDb
      .collection("study_rooms")
      .doc("room_1")
      .collection("messages")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );

  // Non-member cannot send message
  await assertFails(
    charlieDb.collection("study_rooms").doc("room_1").collection("messages").doc("msg_2").set({
      ...msgPayload,
      senderId: CHARLIE_UID,
      memberUids: [...members, CHARLIE_UID],
    })
  );

  // End room (terminal lock)
  await assertSucceeds(
    aliceDb.collection("study_rooms").doc("room_1").update({
      roomStatus: "ENDED",
      updatedAt: pastDate(1000),
    })
  );

  // Subsequent update after ENDED must fail
  await assertFails(
    aliceDb.collection("study_rooms").doc("room_1").update({
      currentTopic: "Trying to reopen",
      updatedAt: pastDate(500),
    })
  );
});

// 7. StudyRoom Shared Resources & Encrypted Vault Password tests
test("StudyRoom Resources: members can share & list resources; non-members and invalid types fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  const members = [ALICE_UID, BOB_UID];
  await assertSucceeds(aliceDb.collection("study_rooms").doc("room_res_1").set(validStudyRoom(ALICE_UID, members)));

  const validRes = {
    roomId: "room_res_1",
    senderId: ALICE_UID,
    senderName: "Aarav",
    title: "OS Deadlock & Paging Cheatsheet",
    resourceType: "FORMULA",
    contentOrUrl: "Belady anomaly happens in FIFO, never in LRU or Optimal stack algorithms.",
    memberUids: members,
    createdAt: pastDate(2000),
  };

  await assertSucceeds(
    aliceDb.collection("study_rooms").doc("room_res_1").collection("resources").doc("res_1").set(validRes)
  );
  await assertSucceeds(
    bobDb
      .collection("study_rooms")
      .doc("room_res_1")
      .collection("resources")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Invalid resourceType rejected
  await assertFails(
    aliceDb.collection("study_rooms").doc("room_res_1").collection("resources").doc("res_bad").set({
      ...validRes,
      resourceType: "EXECUTABLE",
    })
  );

  // Non-member cannot read or create resources
  await assertFails(
    charlieDb.collection("study_rooms").doc("room_res_1").collection("resources").doc("res_1").get()
  );
  await assertFails(
    bobDb.collection("study_rooms").doc("room_res_1").collection("resources").doc("res_1").delete()
  );
  // Sender can delete own shared resource
  await assertSucceeds(
    aliceDb.collection("study_rooms").doc("room_res_1").collection("resources").doc("res_1").delete()
  );

  // Encrypted AES-GCM payload stored safely in loginPassword
  const encryptedPass = "enc:v1:" + "A".repeat(16) + ":" + "B".repeat(180);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("applications").doc("app_enc_1").set({
      ...validApplication(ALICE_UID),
      loginPassword: encryptedPass,
    })
  );
});

// 8. Syllabus Checklist, Flashcard Decks & Timed Mock Test Attempts
test("Prep Hub (Syllabus, Flashcards, Mock Attempts): owner CRUD succeeds; cross-user and invalid data fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Syllabus Chapter
  const syllabusRef = aliceDb.collection("users").doc(ALICE_UID).collection("syllabus");
  const chapterPayload = {
    userId: ALICE_UID,
    examName: "GATE CS 2027",
    subject: "Operating Systems",
    chapterTitle: "Deadlocks & Banker's Algorithm",
    status: "IN_PROGRESS",
    priority: "HIGH",
    notes: "Revise safe sequence edge cases",
    completed: false,
    createdAt: pastDate(2000),
    updatedAt: pastDate(2000),
  };
  await assertSucceeds(syllabusRef.doc("ch_1").set(chapterPayload));
  await assertSucceeds(
    syllabusRef.doc("ch_1").update({
      status: "COMPLETED",
      completed: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("syllabus").get());
  await assertSucceeds(syllabusRef.doc("ch_1").delete());

  // Flashcard Deck
  const deckRef = aliceDb.collection("users").doc(ALICE_UID).collection("flashcards");
  const deckPayload = {
    userId: ALICE_UID,
    title: "Polity Fundamental Rights",
    subject: "UPSC GS2",
    sourceSnippet: "Articles 12 to 35 cover Fundamental Rights...",
    cards: [
      {
        front: "Which article abolishes untouchability?",
        back: "Article 17 of the Indian Constitution.",
        topic: "Right to Equality",
        difficulty: "EASY",
        mastered: false,
      },
    ],
    masteredCount: 0,
    createdAt: pastDate(2000),
    updatedAt: pastDate(2000),
  };
  await assertSucceeds(deckRef.doc("deck_1").set(deckPayload));
  await assertSucceeds(
    deckRef.doc("deck_1").update({
      masteredCount: 1,
      cards: [{ ...deckPayload.cards[0], mastered: true }],
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("flashcards").doc("deck_1").get());
  await assertSucceeds(deckRef.doc("deck_1").delete());

  // Mock Test Attempt
  const mockRef = aliceDb.collection("users").doc(ALICE_UID).collection("mock_attempts");
  const mockPayload = {
    userId: ALICE_UID,
    examTitle: "GATE CS Timed Sprint",
    topics: "OS, DBMS",
    durationSeconds: 600,
    timeTakenSeconds: 420,
    positiveMark: 2.0,
    negativeMark: 0.5,
    totalQuestions: 5,
    correctCount: 4,
    wrongCount: 1,
    unattemptedCount: 0,
    scoreObtained: 7.5,
    maxScore: 10.0,
    accuracyPercent: 80.0,
    topicBreakdowns: [
      {
        topic: "OS",
        totalCount: 5,
        correctCount: 4,
        wrongCount: 1,
        skippedCount: 0,
        accuracyPercent: 80.0,
      },
    ],
    createdAt: pastDate(2000),
    updatedAt: pastDate(2000),
  };
  await assertSucceeds(mockRef.doc("mock_1").set(mockPayload));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("mock_attempts").get());
  await assertFails(mockRef.doc("mock_1").update({ scoreObtained: 10.0, updatedAt: pastDate(500) }));
  await assertSucceeds(mockRef.doc("mock_1").delete());
});

// 9. Subscription Plans & Cloud PDF Vault rules
test("Subscription & Cloud PDF Vault: owner CRUD succeeds; cross-user and invalid tiers/sizes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const subRef = aliceDb.collection("users").doc(ALICE_UID).collection("subscription").doc("current");
  const validSub = {
    userId: ALICE_UID,
    planTier: "PRO",
    billingCycle: "YEARLY",
    status: "ACTIVE",
    preloadedAiEnabled: true,
    dailyAiCredits: 150,
    monthlyAiCredits: 2500,
    pdfStorageQuotaMb: 2048,
    pdfStorageUsedBytes: 0,
    renewAtEpochMs: Date.now() + 86400000 * 365,
    createdAt: pastDate(2000),
    updatedAt: pastDate(2000),
  };
  await assertSucceeds(subRef.set(validSub));
  await assertSucceeds(
    subRef.update({
      planTier: "SCHOLAR",
      dailyAiCredits: 500,
      monthlyAiCredits: 10000,
      pdfStorageQuotaMb: 10240,
      updatedAt: pastDate(1000),
    })
  );
  // Invalid plan tier rejected
  await assertFails(subRef.update({ planTier: "UNLIMITED_HACK", updatedAt: pastDate(500) }));
  // Cross-user read/write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("subscription").doc("current").get());

  // Cloud PDF Vault
  const pdfRef = aliceDb.collection("users").doc(ALICE_UID).collection("pdf_vault").doc("pdf_1");
  const validPdf = {
    userId: ALICE_UID,
    title: "UPSC Admit Card 2027.pdf",
    category: "ADMIT_CARD",
    examName: "UPSC CSE",
    sizeBytes: 1024,
    payloadBase64: "JVBERi0xLjQK",
    createdAt: pastDate(2000),
    updatedAt: pastDate(2000),
  };
  await assertSucceeds(pdfRef.set(validPdf));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("pdf_vault").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("pdf_vault").get());
  // Oversized PDF payload > 512 KB rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("pdf_vault").doc("pdf_big").set({
      ...validPdf,
      sizeBytes: 900000,
    })
  );
  await assertSucceeds(pdfRef.delete());
});

// 10. Community Cloud Test Series (subscriber publish, free-for-all attempt & leaderboard)
test("CommunityMockTest & Leaderboard: subscribers publish; free aspirants read & submit own scores; forgery fails", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validCommunityTest = (uid, tier) => ({
    creatorId: uid,
    creatorName: uid === ALICE_UID ? "Aarav" : "Priya",
    creatorPlanTier: tier,
    examCategory: "UPSC CSE",
    examTitle: "UPSC Polity Sprint #1",
    topics: "Fundamental Rights, Parliament",
    durationSeconds: 600,
    positiveMark: 2.0,
    negativeMark: 0.66,
    questionCount: 1,
    questions: [
      {
        questionNumber: 1,
        questionText: "Which Article abolishes Untouchability?",
        options: ["Article 14", "Article 17", "Article 19", "Article 21"],
        correctAnswer: "B",
        explanation: "Article 17 abolishes untouchability.",
        topic: "Polity",
      },
    ],
    createdAt: pastDate(2000),
    updatedAt: pastDate(2000),
  });

  // Unauthenticated read must fail
  await assertFails(unauthDb.collection("community_mock_tests").get());

  // Non-subscriber (Bob has no paid subscription) CANNOT publish a cloud mock test
  await assertFails(bobDb.collection("community_mock_tests").doc("test_unsub").set(validCommunityTest(BOB_UID, "PRO")));

  // Activate PRO subscription for Alice
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("subscription").doc("current").set({
      userId: ALICE_UID,
      planTier: "PRO",
      billingCycle: "MONTHLY",
      status: "ACTIVE",
      preloadedAiEnabled: true,
      dailyAiCredits: 150,
      monthlyAiCredits: 2500,
      pdfStorageQuotaMb: 2048,
      pdfStorageUsedBytes: 0,
      renewAtEpochMs: Date.now() + 86400000 * 30,
      createdAt: pastDate(3000),
      updatedAt: pastDate(3000),
    })
  );

  // Paid subscriber Alice publishes test to cloud
  const testRef = aliceDb.collection("community_mock_tests").doc("test_upsc_1");
  await assertSucceeds(testRef.set(validCommunityTest(ALICE_UID, "PRO")));

  // Free user Bob can browse & read the published test
  await assertSucceeds(bobDb.collection("community_mock_tests").get());
  await assertSucceeds(bobDb.collection("community_mock_tests").doc("test_upsc_1").get());

  // Published test is immutable (updates rejected)
  await assertFails(testRef.update({ examTitle: "Tampered Title", updatedAt: pastDate(500) }));

  // Bob cannot delete Alice's test
  await assertFails(bobDb.collection("community_mock_tests").doc("test_upsc_1").delete());

  // Free user Bob submits his leaderboard score
  const bobEntryRef = bobDb
    .collection("community_mock_tests")
    .doc("test_upsc_1")
    .collection("leaderboard")
    .doc(BOB_UID);
  const bobEntry = {
    testId: "test_upsc_1",
    userId: BOB_UID,
    aspirantName: "Priya",
    examCategory: "UPSC CSE",
    scoreObtained: 2.0,
    maxScore: 2.0,
    accuracyPercent: 100.0,
    correctCount: 1,
    wrongCount: 0,
    unattemptedCount: 0,
    timeTakenSeconds: 45,
    attemptCount: 1,
    createdAt: pastDate(1500),
    updatedAt: pastDate(1500),
  };
  await assertSucceeds(bobEntryRef.set(bobEntry));

  // Bob updates his score on retake
  await assertSucceeds(
    bobEntryRef.update({
      scoreObtained: 2.0,
      timeTakenSeconds: 30,
      attemptCount: 2,
      updatedAt: pastDate(500),
    })
  );

  // Alice can read leaderboard scores
  await assertSucceeds(
    aliceDb.collection("community_mock_tests").doc("test_upsc_1").collection("leaderboard").get()
  );

  // Bob CANNOT forge Alice's leaderboard document
  await assertFails(
    bobDb
      .collection("community_mock_tests")
      .doc("test_upsc_1")
      .collection("leaderboard")
      .doc(ALICE_UID)
      .set({ ...bobEntry, userId: ALICE_UID })
  );

  // Creator Alice can delete her own published test
  await assertSucceeds(testRef.delete());
});

// 11. Daily Practice Quiz Offline-to-Cloud Synced Attempts (Owner-Private)
test("DailyQuizAttempt: owner sync create/update/list/delete succeed; unauth, cross-user, and ghost fields fail", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const attemptId = "2026-12-15_dq_pol_1";
  const aliceAttemptsRef = aliceDb.collection("users").doc(ALICE_UID).collection("daily_quiz_attempts");
  const created = pastDate(5000);
  const validPayload = {
    userId: ALICE_UID,
    dateKey: "2026-12-15",
    questionId: "dq_pol_1",
    topic: "Polity",
    selectedOptionIndex: 1,
    answeredCorrectly: true,
    hintUsed: false,
    attemptedAtMs: Date.now() - 4000,
    createdAt: created,
    updatedAt: created,
  };

  // Unauthenticated access denied
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("daily_quiz_attempts").doc(attemptId).set(validPayload)
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("daily_quiz_attempts").get()
  );

  // Owner creates & lists synced daily quiz attempt
  await assertSucceeds(aliceAttemptsRef.doc(attemptId).set(validPayload));
  await assertSucceeds(aliceAttemptsRef.get());

  // Owner updates attempt on retry/re-sync preserving createdAt
  await assertSucceeds(
    aliceAttemptsRef.doc(attemptId).update({
      topic: "Polity",
      selectedOptionIndex: 2,
      answeredCorrectly: false,
      hintUsed: true,
      attemptedAtMs: Date.now() - 1000,
      updatedAt: pastDate(500),
    })
  );

  // Cross-user read/write denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("daily_quiz_attempts").doc(attemptId).get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("daily_quiz_attempts").doc(attemptId).update({
      answeredCorrectly: false,
      updatedAt: pastDate(200),
    })
  );

  // Extra ghost field or @DocumentId `id` rejected
  await assertFails(
    aliceAttemptsRef.doc("2026-12-15_dq_pol_2").set({
      ...validPayload,
      id: "2026-12-15_dq_pol_2",
      questionId: "dq_pol_2",
    })
  );

  // Owner delete succeeds
  await assertSucceeds(aliceAttemptsRef.doc(attemptId).delete());
});




