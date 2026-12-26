const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_barta_1";
const BOB_UID = "bob_barta_2";
const ADMIN_EMAIL = "md.siyam.khan200617@gmail.com";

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

function ts(offsetMs = -1000) {
  return new Date(Date.now() + offsetMs);
}

test("Unauthenticated users cannot access profiles, private info, posts, or servers", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("user_profiles").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("private").doc("info").get());
  await assertFails(unauth.collection("posts").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauth.collection("servers").where("publicDiscoverable", "==", true).get());
});

test("User profile prevents self-verification and protects private PII", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = ts(-5000);

  await assertSucceeds(
    aliceDb.collection("user_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      bartaId: "BRT-100001",
      fullName: "Alice Rahman",
      username: "alice_r",
      bio: "Hello from Dhaka",
      verified: false,
      privateProfile: false,
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      suspended: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cannot self-verify blue badge
  await assertFails(
    aliceDb.collection("user_profiles").doc(ALICE_UID).update({
      verified: true,
      updatedAt: ts(-500),
    })
  );

  // Cannot inject @DocumentId 'id' or unknown ghost field
  await assertFails(
    bobDb.collection("user_profiles").doc(BOB_UID).set({
      id: BOB_UID,
      userId: BOB_UID,
      bartaId: "BRT-100002",
      fullName: "Bob",
      username: "bob_k",
      verified: false,
      privateProfile: false,
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      suspended: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Private PII strictly isolated
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("info").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      phoneNumber: "+8801700000000",
      phoneVerified: false,
      birthDate: "2002-04-12",
      minorAccount: false,
      gender: "Prefer not to say",
      themeMode: "SYSTEM",
      accountStatus: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("info").get()
  );

  // Admin with verified email CAN verify user profile
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    adminDb.collection("user_profiles").doc(ALICE_UID).update({
      verified: true,
      verificationLabel: "Face verified",
      updatedAt: ts(-200),
    })
  );

  // Spoofed unverified admin email is rejected
  const spoofAdmin = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(
    spoofAdmin.collection("user_profiles").doc(ALICE_UID).update({
      verified: false,
      updatedAt: ts(-100),
    })
  );
});

test("Posts enforce ownership, future timestamp denial, and query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = ts(-5000);

  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice Rahman",
      authorUsername: "alice_r",
      content: "Welcome to Barta!",
      mediaType: "TEXT",
      visibility: "PUBLIC",
      hashtags: ["barta"],
      mentions: [],
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      edited: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("posts").doc("post_future").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorUsername: "alice_r",
      content: "Future",
      mediaType: "TEXT",
      visibility: "PUBLIC",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      edited: false,
      createdAt: ts(60000),
      updatedAt: ts(60000),
    })
  );

  // Bob can query PUBLIC posts but not edit/delete Alice's post
  await assertSucceeds(bobDb.collection("posts").where("visibility", "==", "PUBLIC").get());
  await assertFails(bobDb.collection("posts").get());
  await assertFails(bobDb.collection("posts").doc("post_1").update({ content: "Hacked", updatedAt: ts(-500) }));
  await assertFails(bobDb.collection("posts").doc("post_1").delete());
});

test("Conversations isolate participants strictly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext("eve_3").firestore();
  const now = ts(-5000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").set({
      participantUids: [ALICE_UID, BOB_UID],
      initiatorId: ALICE_UID,
      lastMessage: "Hey Bob!",
      lastSenderId: ALICE_UID,
      requestStatus: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").set({
      senderId: ALICE_UID,
      senderName: "Alice",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "TEXT",
      text: "Hey Bob!",
      deliveryStatus: "SENT",
      deleted: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("conversations").doc("conv_1").get());
  await assertSucceeds(bobDb.collection("conversations").where("participantUids", "array-contains", BOB_UID).get());
  await assertFails(eveDb.collection("conversations").doc("conv_1").get());
  await assertFails(eveDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").get());
});

test("Barta Servers enforce membership, secrets isolation, notices, and moderation queue", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = ts(-5000);

  await assertSucceeds(
    aliceDb.collection("servers").doc("srv_1").set({
      serverCode: "SRV-800100",
      name: "Dhaka Builders",
      description: "Engineering & product community",
      ownerId: ALICE_UID,
      adminUids: [ALICE_UID],
      memberUids: [ALICE_UID],
      publicDiscoverable: true,
      memberCount: 1,
      joinOpenRequest: true,
      joinPasswordEnabled: true,
      joinInviteEnabled: true,
      joinFaceVerifyRequired: false,
      joinIdVerifyRequired: false,
      archiveExpiredNotices: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Only server owner/admin can read/write password hash secret
  await assertSucceeds(
    aliceDb.collection("servers").doc("srv_1").collection("secrets").doc("join").set({
      salt: "randomsalt123456",
      passwordHash: "a".repeat(64),
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("servers").doc("srv_1").collection("secrets").doc("join").get());

  // Non-member cannot post messages or announcements
  await assertFails(
    bobDb.collection("servers").doc("srv_1").collection("messages").doc("m1").set({
      serverId: "srv_1",
      senderId: BOB_UID,
      senderName: "Bob",
      messageType: "TEXT",
      text: "Intruder",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-member CAN submit a join request
  await assertSucceeds(
    bobDb.collection("servers").doc("srv_1").collection("join_requests").doc("jr_bob").set({
      serverId: "srv_1",
      userId: BOB_UID,
      userName: "Bob",
      method: "OPEN",
      note: "Please let me join",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner can publish pinned expiring announcement
  await assertSucceeds(
    aliceDb.collection("servers").doc("srv_1").collection("announcements").doc("n1").set({
      serverId: "srv_1",
      title: "Welcome!",
      description: "Read server rules before posting.",
      creatorId: ALICE_UID,
      creatorName: "Alice",
      expiresAtEpochMs: Date.now() + 86400000,
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Verification requests require explicit consent and block self-approval", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = ts(-5000);

  await assertFails(
    aliceDb.collection("verification_requests").doc("vr_bad").set({
      userId: ALICE_UID,
      userName: "Alice",
      username: "alice_r",
      requestType: "FACE_MATCH",
      consentAccepted: false,
      livenessFramesCount: 3,
      providerConfigured: false,
      status: "PENDING_PROVIDER",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("verification_requests").doc("vr_ok").set({
      userId: ALICE_UID,
      userName: "Alice",
      username: "alice_r",
      requestType: "FACE_MATCH",
      consentAccepted: true,
      livenessFramesCount: 3,
      providerConfigured: false,
      status: "PENDING_PROVIDER",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("verification_requests").doc("vr_ok").update({
      status: "APPROVED",
      updatedAt: ts(-200),
    })
  );
});
