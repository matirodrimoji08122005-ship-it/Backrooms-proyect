const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const CREATOR_EMAIL = "matirodrimoji08122005@gmail.com";
const CREATOR_UID = "creator_mati_01";
const KID_UID = "kid_user_05";
const PRETEEN_UID = "preteen_user_13";
const ADULT_UID = "adult_user_19";
const ADULT2_UID = "adult_user_22";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const HASH_SAMPLE =
  "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function makeAccountPayload(uid, username, age, ageTier, ageField, verified = true) {
  const ts = pastDate(10000);
  return {
    userId: uid,
    username,
    passwordHash: HASH_SAMPLE,
    gender: "HOMBRE",
    birthYear: 2026 - age,
    birthMonth: 5,
    birthDay: 14,
    age,
    ageTier,
    ageField,
    ageVerifiedWithCamera: verified,
    chatApprovedByCreator: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function creatorContext() {
  return testEnv.authenticatedContext(CREATOR_UID, {
    email: CREATOR_EMAIL,
    email_verified: true,
  });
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

test("Unauthenticated users cannot read or write accounts, permissions, chat, or rooms", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("accounts").doc(KID_UID).get());
  await assertFails(
    db
      .collection("accounts")
      .doc(KID_UID)
      .set(makeAccountPayload(KID_UID, "KidPlayer", 9, "KIDS_REDACTED", "FIELD_KIDS_5_12"))
  );
  await assertFails(
    db.collection("chatChannels").doc("FIELD_16_PLUS").collection("messages").get()
  );
  await assertFails(db.collection("multiplayerRooms").get());
});

test("Account CRUD: owner can create and partially update; cannot self-approve chat or spoof userId or include id field", async () => {
  const kidDb = testEnv.authenticatedContext(KID_UID).firestore();
  const payload = makeAccountPayload(
    KID_UID,
    "KidExplorer",
    9,
    "KIDS_REDACTED",
    "FIELD_KIDS_5_12",
    false
  );

  await assertSucceeds(kidDb.collection("accounts").doc(KID_UID).set(payload));

  // Partial update camera verification works
  await assertSucceeds(
    kidDb.collection("accounts").doc(KID_UID).update({
      ageVerifiedWithCamera: true,
      updatedAt: pastDate(1000),
    })
  );

  // Reject self-approval of chatApprovedByCreator
  await assertFails(
    kidDb.collection("accounts").doc(KID_UID).update({
      chatApprovedByCreator: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject modifying immutable createdAt
  await assertFails(
    kidDb.collection("accounts").doc(KID_UID).update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Reject unexpected @DocumentId `id` key on create
  const preteenDb = testEnv.authenticatedContext(PRETEEN_UID).firestore();
  await assertFails(
    preteenDb.collection("accounts").doc(PRETEEN_UID).set({
      id: PRETEEN_UID,
      ...makeAccountPayload(
        PRETEEN_UID,
        "TeenRunner",
        13,
        "PRETEEN_REDACTED",
        "FIELD_12_15"
      ),
    })
  );

  // Cross-user read & unfiltered list rejected for non-creator
  await assertFails(preteenDb.collection("accounts").doc(KID_UID).get());
  await assertFails(kidDb.collection("accounts").get());
  await assertSucceeds(
    kidDb.collection("accounts").where("userId", "==", KID_UID).get()
  );
});

test("Kids (5-12) chat requires Creator approval and blocks unapproved kids & non-creator approvals", async () => {
  const kidDb = testEnv.authenticatedContext(KID_UID).firestore();
  const preteenDb = testEnv.authenticatedContext(PRETEEN_UID).firestore();
  const creatorDb = creatorContext().firestore();

  await assertSucceeds(
    kidDb
      .collection("accounts")
      .doc(KID_UID)
      .set(makeAccountPayload(KID_UID, "KidPlayer", 9, "KIDS_REDACTED", "FIELD_KIDS_5_12", true))
  );

  // Kid requests permission
  await assertSucceeds(
    kidDb.collection("chatPermissions").doc(KID_UID).set({
      userId: KID_UID,
      username: "KidPlayer",
      age: 9,
      ageField: "FIELD_KIDS_5_12",
      status: "PENDING",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Cannot chat while PENDING
  await assertFails(
    kidDb
      .collection("chatChannels")
      .doc("FIELD_KIDS_5_12")
      .collection("messages")
      .doc("msg_1")
      .set({
        senderId: KID_UID,
        senderName: "KidPlayer",
        ageField: "FIELD_KIDS_5_12",
        text: "Hola",
        createdAt: pastDate(1000),
      })
  );

  // Another user cannot approve the kid's request
  await assertFails(
    preteenDb.collection("chatPermissions").doc(KID_UID).update({
      status: "APPROVED",
      updatedAt: pastDate(500),
    })
  );

  // Kid cannot self-approve
  await assertFails(
    kidDb.collection("chatPermissions").doc(KID_UID).update({
      status: "APPROVED",
      updatedAt: pastDate(500),
    })
  );

  // Creator approves the kid's request & updates account flag
  await assertSucceeds(
    creatorDb.collection("chatPermissions").doc(KID_UID).update({
      status: "APPROVED",
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    creatorDb.collection("accounts").doc(KID_UID).update({
      chatApprovedByCreator: true,
      updatedAt: pastDate(400),
    })
  );

  // Now kid can read & send in FIELD_KIDS_5_12 only
  await assertSucceeds(
    kidDb
      .collection("chatChannels")
      .doc("FIELD_KIDS_5_12")
      .collection("messages")
      .doc("msg_2")
      .set({
        senderId: KID_UID,
        senderName: "KidPlayer",
        ageField: "FIELD_KIDS_5_12",
        text: "Ya tengo permiso",
        createdAt: pastDate(200),
      })
  );
  await assertSucceeds(
    kidDb
      .collection("chatChannels")
      .doc("FIELD_KIDS_5_12")
      .collection("messages")
      .orderBy("createdAt", "asc")
      .get()
  );

  // Kid STILL cannot enter 12-15 or 16+ chat or create multiplayer rooms
  await assertFails(
    kidDb.collection("chatChannels").doc("FIELD_12_15").collection("messages").get()
  );
  await assertFails(
    kidDb.collection("multiplayerRooms").doc("room_kid").set({
      hostUid: KID_UID,
      roomName: "Sala Kid",
      ageField: "FIELD_KIDS_5_12",
      levelId: "LEVEL_0",
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
});

test("12-15 and 16+ age fields are strictly isolated across chat and multiplayer, and require camera verification", async () => {
  const preteenDb = testEnv.authenticatedContext(PRETEEN_UID).firestore();
  const adultDb = testEnv.authenticatedContext(ADULT_UID).firestore();
  const adult2Db = testEnv.authenticatedContext(ADULT2_UID).firestore();

  // Adult2 starts WITHOUT camera verification
  await assertSucceeds(
    adult2Db
      .collection("accounts")
      .doc(ADULT2_UID)
      .set(makeAccountPayload(ADULT2_UID, "Unverified16", 19, "FULL_UNREDACTED", "FIELD_16_PLUS", false))
  );
  await assertSucceeds(
    preteenDb
      .collection("accounts")
      .doc(PRETEEN_UID)
      .set(makeAccountPayload(PRETEEN_UID, "Teen13", 13, "PRETEEN_REDACTED", "FIELD_12_15", true))
  );
  await assertSucceeds(
    adultDb
      .collection("accounts")
      .doc(ADULT_UID)
      .set(makeAccountPayload(ADULT_UID, "Adult19", 19, "FULL_UNREDACTED", "FIELD_16_PLUS", true))
  );

  // Unverified user cannot chat or create rooms
  await assertFails(
    adult2Db
      .collection("chatChannels")
      .doc("FIELD_16_PLUS")
      .collection("messages")
      .doc("m_unv")
      .set({
        senderId: ADULT2_UID,
        senderName: "Unverified16",
        ageField: "FIELD_16_PLUS",
        text: "Test",
        createdAt: pastDate(1000),
      })
  );
  await assertFails(
    adult2Db.collection("multiplayerRooms").doc("room_unv").set({
      hostUid: ADULT2_UID,
      roomName: "Unverified Room",
      ageField: "FIELD_16_PLUS",
      levelId: "LEVEL_0",
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Verified 12-15 user can chat & create 12-15 room immediately without creator approval
  await assertSucceeds(
    preteenDb
      .collection("chatChannels")
      .doc("FIELD_12_15")
      .collection("messages")
      .doc("m_teen")
      .set({
        senderId: PRETEEN_UID,
        senderName: "Teen13",
        ageField: "FIELD_12_15",
        text: "Buscando sala 12-15",
        createdAt: pastDate(1000),
      })
  );
  await assertSucceeds(
    preteenDb.collection("multiplayerRooms").doc("room_teen").set({
      hostUid: PRETEEN_UID,
      roomName: "Sala Preteen",
      ageField: "FIELD_12_15",
      levelId: "LEVEL_0",
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Verified 16+ user creates 16+ room & spawns player pose
  await assertSucceeds(
    adultDb.collection("multiplayerRooms").doc("room_adult").set({
      hostUid: ADULT_UID,
      roomName: "Sala Infinita 16+",
      ageField: "FIELD_16_PLUS",
      levelId: "LEVEL_0",
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    adultDb
      .collection("multiplayerRooms")
      .doc("room_adult")
      .collection("players")
      .doc(ADULT_UID)
      .set({
        userId: ADULT_UID,
        username: "Adult19",
        gender: "HOMBRE",
        ageField: "FIELD_16_PLUS",
        levelId: "LEVEL_0",
        x: 0.0,
        z: 10.5,
        yawDeg: 0.0,
        voiceSpeaking: true,
        voiceMicLevel: 0.45,
        updatedAt: pastDate(500),
      })
  );

  // Cross-field isolation checks:
  // Preteen cannot read 16+ chat or 16+ room players
  await assertFails(
    preteenDb.collection("chatChannels").doc("FIELD_16_PLUS").collection("messages").get()
  );
  await assertFails(
    preteenDb.collection("multiplayerRooms").where("ageField", "==", "FIELD_16_PLUS").get()
  );
  await assertFails(
    preteenDb.collection("multiplayerRooms").doc("room_adult").collection("players").get()
  );

  // Filtered query matching own ageField succeeds
  await assertSucceeds(
    adultDb.collection("multiplayerRooms").where("ageField", "==", "FIELD_16_PLUS").get()
  );
  await assertSucceeds(
    adultDb.collection("multiplayerRooms").doc("room_adult").collection("players").get()
  );
  // Unfiltered room list query fails for non-creator
  await assertFails(adultDb.collection("multiplayerRooms").get());

  // Tampered future timestamp rejected
  await assertFails(
    adultDb
      .collection("multiplayerRooms")
      .doc("room_adult")
      .collection("players")
      .doc(ADULT_UID)
      .update({
        x: 5.0,
        updatedAt: new Date(Date.now() + 60000),
      })
  );
});
