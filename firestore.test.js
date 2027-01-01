const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_123";
const BOB = "bob_456";
const CHARLIE = "charlie_789";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users_public").get());
  await assertFails(db.collection("statuses").get());
  await assertFails(db.collection("channels").get());
  await assertFails(db.collection("announcements").get());
  await assertFails(db.collection("chats").where("memberUids", "array-contains", ALICE).get());
  await assertFails(db.collection("users").doc(ALICE).get());
});

test("Saved contacts are strictly owner-only (PII phone numbers isolated)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("contacts").doc("c_1").set({
      name: "Jordan Lee",
      phoneNumber: "+255712345678",
      notes: "Work contact",
      avatarColor: 0xFF008069,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("contacts").doc("c_1").update({
      phoneNumber: "+255788000111",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE).collection("contacts").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("contacts").doc("c_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("contacts").doc("c_2").set({
      name: "Intruder",
      phoneNumber: "12345",
      avatarColor: 0xFF008069,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Channels: only admin can create posts, edit info, or delete; followers can follow & react", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 3000);

  // Alice creates a channel (cannot self-verify)
  await assertFails(
    aliceDb.collection("channels").doc("ch_bad").set({
      name: "Fake Verified",
      description: "Test",
      avatarColor: 0xFF008069,
      createdBy: ALICE,
      adminUids: [ALICE],
      followerUids: [ALICE],
      lastPostText: "",
      verified: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("channels").doc("ch_1").set({
      name: "Kuz Tech News",
      description: "Daily updates",
      avatarColor: 0xFF008069,
      createdBy: ALICE,
      adminUids: [ALICE],
      followerUids: [ALICE],
      lastPostText: "",
      verified: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin posts to channel
  await assertSucceeds(
    aliceDb.collection("channels").doc("ch_1").collection("posts").doc("p_1").set({
      channelId: "ch_1",
      authorId: ALICE,
      authorName: "Alice",
      text: "Welcome to our channel!",
      postType: "text",
      reactions: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can follow and react to post
  await assertSucceeds(
    bobDb.collection("channels").doc("ch_1").update({
      followerUids: [ALICE, BOB],
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    bobDb.collection("channels").doc("ch_1").collection("posts").doc("p_1").update({
      reactions: [`🔥|${BOB}`],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob CANNOT post, edit channel info, delete post, or delete channel
  await assertFails(
    bobDb.collection("channels").doc("ch_1").collection("posts").doc("p_bob").set({
      channelId: "ch_1",
      authorId: BOB,
      authorName: "Bob",
      text: "Unauthorized post",
      postType: "text",
      reactions: [],
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("channels").doc("ch_1").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("channels").doc("ch_1").collection("posts").doc("p_1").delete());
  await assertFails(bobDb.collection("channels").doc("ch_1").delete());
});

test("Video status updates are allowed and validated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_vid").set({
      authorId: ALICE,
      authorName: "Alice",
      authorAvatarColor: 0xFF008069,
      text: "Evening vibes!",
      bgColorHex: "#000000",
      statusType: "video",
      attachmentUri: "content://media/picker/video/123",
      viewerUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("statuses").doc("st_vid").update({
      viewerUids: [BOB],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(bobDb.collection("statuses").doc("st_vid").delete());
});

test("Chats and messages enforce memberUids isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE).firestore();
  const now = new Date(Date.now() - 5000);
  const chatId = `direct_${ALICE}_${BOB}`;

  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set({
      chatType: "direct",
      title: "Bob",
      avatarColor: 0xFF008069,
      memberUids: [ALICE, BOB],
      adminUids: [ALICE],
      createdBy: ALICE,
      lastMessageText: "",
      lastMessageType: "text",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("chats").where("memberUids", "array-contains", ALICE).get());
  await assertFails(charlieDb.collection("chats").doc(chatId).get());
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").set({
      chatId,
      senderId: BOB,
      senderName: "Bob",
      memberUids: [ALICE, BOB],
      text: "Hey Alice!",
      messageType: "text",
      reactions: [],
      readBy: [BOB],
      deletedForEveryone: false,
      edited: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Announcements: only verified admin can create/update/delete; all signed-in users can read", async () => {
  const adminUid = "admin_msakuzi";
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "msakuzihub@gmail.com",
    email_verified: true,
  }).firestore();
  const unverifiedAdminDb = testEnv.authenticatedContext("fake_admin", {
    email: "msakuzihub@gmail.com",
    email_verified: false,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  // Admin can create an announcement
  await assertSucceeds(
    adminDb.collection("announcements").doc("ann_1").set({
      authorId: adminUid,
      authorName: "Kuz Admin",
      title: "Welcome Update",
      body: "New features are now live for everyone on Kuz Chat!",
      priority: "important",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Any signed-in user can read and list announcements
  await assertSucceeds(bobDb.collection("announcements").doc("ann_1").get());
  await assertSucceeds(bobDb.collection("announcements").get());

  // Unverified email spoofing admin CANNOT create
  await assertFails(
    unverifiedAdminDb.collection("announcements").doc("ann_fake").set({
      authorId: "fake_admin",
      authorName: "Fake",
      title: "Spoof",
      body: "Should fail",
      priority: "info",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-admin user CANNOT create, update, or delete
  await assertFails(
    bobDb.collection("announcements").doc("ann_bob").set({
      authorId: BOB,
      authorName: "Bob",
      title: "Bob News",
      body: "Unauthorized announcement",
      priority: "info",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("announcements").doc("ann_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("announcements").doc("ann_1").delete());

  // Admin can update and delete
  await assertSucceeds(
    adminDb.collection("announcements").doc("ann_1").update({
      title: "Updated Welcome Notice",
      priority: "update",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(adminDb.collection("announcements").doc("ann_1").delete());
});

test("Verification requests: users submit pending MSAKUZI HUB payment; only admin can approve or set verified", async () => {
  const adminUid = "admin_msakuzi";
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "msakuzihub@gmail.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE, {
    email: "charlie@example.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  // Bob creates his public profile (cannot self-verify)
  await assertFails(
    bobDb.collection("users_public").doc(BOB).set({
      uid: BOB,
      displayName: "Bob",
      about: "Hi",
      avatarColor: 0xFF008069,
      online: true,
      verified: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("users_public").doc(BOB).set({
      uid: BOB,
      displayName: "Bob",
      about: "Hi",
      avatarColor: 0xFF008069,
      online: true,
      verified: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob CANNOT update verified on his own profile
  await assertFails(
    bobDb.collection("users_public").doc(BOB).update({
      verified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob CANNOT submit a request with wrong amount or wrong recipient
  await assertFails(
    bobDb.collection("verificationRequests").doc("vr_bad").set({
      userId: BOB,
      userName: "Bob",
      plan: "monthly",
      amountTsh: 500,
      amountUsdLabel: "~$0.20",
      paymentRef: "TX12345",
      recipientName: "MSAKUZI HUB",
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob submits valid yearly payment request to MSAKUZI HUB
  await assertSucceeds(
    bobDb.collection("verificationRequests").doc("vr_1").set({
      userId: BOB,
      userName: "Bob",
      userEmail: "bob@example.com",
      plan: "yearly",
      amountTsh: 10000,
      amountUsdLabel: "~$4.00",
      paymentRef: "M-PESA REF ABC999",
      recipientName: "MSAKUZI HUB",
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can query his own requests; Charlie CANNOT read Bob's request
  await assertSucceeds(bobDb.collection("verificationRequests").where("userId", "==", BOB).get());
  await assertFails(charlieDb.collection("verificationRequests").doc("vr_1").get());

  // Bob CANNOT self-approve his request
  await assertFails(
    bobDb.collection("verificationRequests").doc("vr_1").update({
      status: "approved",
      reviewedBy: BOB,
      reviewedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin can list all requests, approve Bob's request, and set Bob verified
  await assertSucceeds(adminDb.collection("verificationRequests").get());
  const reviewTime = new Date(Date.now() - 400);
  await assertSucceeds(
    adminDb.collection("verificationRequests").doc("vr_1").update({
      status: "approved",
      reviewedBy: adminUid,
      reviewedAt: reviewTime,
      updatedAt: reviewTime,
    })
  );
  const futureDate = new Date(Date.now() + 365 * 24 * 60 * 60 * 1000);
  await assertSucceeds(
    adminDb.collection("users_public").doc(BOB).update({
      verified: true,
      verifiedPlan: "yearly",
      verifiedUntil: futureDate,
      updatedAt: reviewTime,
    })
  );
});
