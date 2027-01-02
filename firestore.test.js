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

test("Channels: only admin can create channels/posts, edit info, or delete; followers can follow & react", async () => {
  const adminUid = "admin_msakuzi";
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "msakuzihub@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 3000);

  // Regular user CANNOT create a channel
  await assertFails(
    aliceDb.collection("channels").doc("ch_alice").set({
      name: "Unauthorized Channel",
      description: "Test",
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

  // Admin cannot self-verify on create
  await assertFails(
    adminDb.collection("channels").doc("ch_bad").set({
      name: "Fake Verified",
      description: "Test",
      avatarColor: 0xFF008069,
      createdBy: adminUid,
      adminUids: [adminUid],
      followerUids: [adminUid],
      lastPostText: "",
      verified: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("channels").doc("ch_1").set({
      name: "Kuz Tech News",
      description: "Daily updates",
      avatarColor: 0xFF008069,
      createdBy: adminUid,
      adminUids: [adminUid],
      followerUids: [adminUid],
      lastPostText: "",
      verified: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin posts to channel
  await assertSucceeds(
    adminDb.collection("channels").doc("ch_1").collection("posts").doc("p_1").set({
      channelId: "ch_1",
      authorId: adminUid,
      authorName: "Admin",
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
      followerUids: [adminUid, BOB],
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

test("Phone index and admin-banned scam numbers enforce uniqueness and ban blocking", async () => {
  const adminUid = "admin_msakuzi";
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "msakuzihub@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice claims +255712345678
  await assertSucceeds(
    aliceDb.collection("phoneIndex").doc("255712345678").set({
      userId: ALICE,
      phoneNumber: "+255712345678",
      countryCode: "+255",
      createdAt: now,
    })
  );

  // Bob cannot delete Alice's phoneIndex entry or ban numbers
  await assertFails(bobDb.collection("phoneIndex").doc("255712345678").delete());
  await assertFails(
    bobDb.collection("bannedNumbers").doc("255799000111").set({
      digits: "255799000111",
      phoneNumber: "+255799000111",
      reason: "Fake ban",
      bannedBy: BOB,
      createdAt: now,
    })
  );

  // Admin bans a scam number and deletes Alice's index if needed
  await assertSucceeds(
    adminDb.collection("bannedNumbers").doc("255799000111").set({
      digits: "255799000111",
      phoneNumber: "+255799000111",
      reason: "Scam / Fraud",
      bannedBy: adminUid,
      originalUserId: BOB,
      createdAt: now,
    })
  );

  // Bob CANNOT register a banned scam number
  await assertFails(
    bobDb.collection("phoneIndex").doc("255799000111").set({
      userId: BOB,
      phoneNumber: "+255799000111",
      countryCode: "+255",
      createdAt: now,
    })
  );

  // Admin can remove Alice's phoneIndex
  await assertSucceeds(adminDb.collection("phoneIndex").doc("255712345678").delete());
});

test("Admin can suspend groups and suspended groups block new messages", async () => {
  const adminUid = "admin_msakuzi";
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "msakuzihub@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 4000);

  // Regular user CANNOT create a group
  await assertFails(
    aliceDb.collection("chats").doc("grp_alice").set({
      chatType: "group",
      title: "Unauthorized Group",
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

  // Admin CAN create a group
  await assertSucceeds(
    adminDb.collection("chats").doc("grp_1").set({
      chatType: "group",
      title: "Community Group",
      avatarColor: 0xFF008069,
      memberUids: [adminUid, ALICE, BOB],
      adminUids: [adminUid],
      createdBy: adminUid,
      lastMessageText: "",
      lastMessageType: "text",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Member cannot self-suspend
  await assertFails(
    aliceDb.collection("chats").doc("grp_1").update({
      suspended: true,
      suspendedReason: "Testing",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin can query groups and suspend grp_1
  await assertSucceeds(adminDb.collection("chats").where("chatType", "==", "group").get());
  await assertSucceeds(
    adminDb.collection("chats").doc("grp_1").update({
      suspended: true,
      suspendedReason: "Violation of community guidelines",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Sending a message to a suspended group MUST fail
  await assertFails(
    bobDb.collection("chats").doc("grp_1").collection("messages").doc("msg_blocked").set({
      chatId: "grp_1",
      senderId: BOB,
      senderName: "Bob",
      memberUids: [adminUid, ALICE, BOB],
      text: "Hello?",
      messageType: "text",
      reactions: [],
      readBy: [BOB],
      deletedForEveryone: false,
      edited: false,
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin unlocks group -> messages work again (including video messages)
  await assertSucceeds(
    adminDb.collection("chats").doc("grp_1").update({
      suspended: false,
      suspendedReason: "",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    bobDb.collection("chats").doc("grp_1").collection("messages").doc("msg_vid").set({
      chatId: "grp_1",
      senderId: BOB,
      senderName: "Bob",
      memberUids: [adminUid, ALICE, BOB],
      text: "Check this clip",
      messageType: "video",
      attachmentUri: "kuzmedia://vid_123",
      attachmentName: "clip.mp4",
      attachmentMeta: "1.2 MB",
      reactions: [],
      readBy: [BOB],
      deletedForEveryone: false,
      edited: false,
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Cloud media chunks and participant-only WebRTC call sessions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE).firestore();
  const now = new Date(Date.now() - 2000);

  // Media upload & read
  await assertSucceeds(
    aliceDb.collection("media").doc("med_1").set({
      ownerId: ALICE,
      mediaType: "voice",
      mimeType: "audio/mp4",
      fileName: "vn_1.m4a",
      chunkCount: 1,
      totalBytes: 1024,
      durationMs: 4200,
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("media").doc("med_1").collection("chunks").doc("0").set({
      ownerId: ALICE,
      index: 0,
      data: "AAAA",
      createdAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("media").doc("med_1").collection("chunks").doc("0").get());
  await assertFails(bobDb.collection("media").doc("med_1").delete());

  // Call session isolation
  await assertSucceeds(
    aliceDb.collection("callSessions").doc("call_1").set({
      callerId: ALICE,
      callerName: "Alice",
      callerAvatarColor: 0xFF008069,
      calleeId: BOB,
      calleeName: "Bob",
      callType: "video",
      status: "ringing",
      offerSdp: "v=0",
      offerType: "offer",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("callSessions").where("calleeId", "==", BOB).get());
  await assertFails(charlieDb.collection("callSessions").doc("call_1").get());
  await assertSucceeds(
    bobDb.collection("callSessions").doc("call_1").update({
      status: "accepted",
      answerSdp: "v=0",
      answerType: "answer",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("callSessions").doc("call_1").collection("callerCandidates").doc("c_0").set({
      callerId: ALICE,
      calleeId: BOB,
      senderId: ALICE,
      sdpMid: "0",
      sdpMLineIndex: 0,
      sdp: "candidate:1 1 UDP 2122252543 127.0.0.1 9999 typ host",
      createdAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(charlieDb.collection("callSessions").doc("call_1").collection("callerCandidates").doc("c_0").get());
});

test("Verified users can post free announcements; unverified users cannot", async () => {
  const bobDb = testEnv.authenticatedContext(BOB, { email: "bob@example.com", email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE, { email: "alice@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  // Seed Bob as verified and Alice as unverified
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users_public").doc(BOB).set({
      uid: BOB,
      displayName: "Verified Bob",
      about: "Business owner",
      avatarColor: 0xFF008069,
      online: true,
      verified: true,
      createdAt: now,
      updatedAt: now,
    });
    await ctx.firestore().collection("users_public").doc(ALICE).set({
      uid: ALICE,
      displayName: "Alice",
      about: "Regular user",
      avatarColor: 0xFF008069,
      online: true,
      verified: false,
      createdAt: now,
      updatedAt: now,
    });
  });

  // Unverified Alice CANNOT create announcement
  await assertFails(
    aliceDb.collection("announcements").doc("ann_alice").set({
      authorId: ALICE,
      authorName: "Alice",
      authorVerified: false,
      title: "Alice Promo",
      body: "Should be blocked",
      priority: "info",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Verified Bob CAN create announcement for free
  await assertSucceeds(
    bobDb.collection("announcements").doc("ann_bob_ok").set({
      authorId: BOB,
      authorName: "Verified Bob",
      authorVerified: true,
      title: "Big Sale!",
      body: "50% off this weekend",
      priority: "important",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice can read Bob's announcement, CANNOT delete it
  await assertSucceeds(aliceDb.collection("announcements").doc("ann_bob_ok").get());
  await assertFails(aliceDb.collection("announcements").doc("ann_bob_ok").delete());

  // Verified Bob can delete his own announcement
  await assertSucceeds(bobDb.collection("announcements").doc("ann_bob_ok").delete());
});

test("Multi-participant group calls and mesh signals enforce participantUids isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE).firestore();
  const outsiderDb = testEnv.authenticatedContext("outsider_999").firestore();
  const now = new Date(Date.now() - 2000);

  // Alice starts a 3-person group video call with Bob and Charlie
  await assertSucceeds(
    aliceDb.collection("groupCalls").doc("gcall_1").set({
      hostId: ALICE,
      hostName: "Alice",
      hostAvatarColor: 0xFF008069,
      title: "Weekend Catchup",
      callType: "video",
      participantUids: [ALICE, BOB, CHARLIE],
      joinedUids: [ALICE],
      status: "active",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invited participants can list and join; outsider is blocked
  await assertSucceeds(bobDb.collection("groupCalls").where("participantUids", "array-contains", BOB).get());
  await assertFails(outsiderDb.collection("groupCalls").doc("gcall_1").get());
  await assertSucceeds(
    bobDb.collection("groupCalls").doc("gcall_1").update({
      joinedUids: [ALICE, BOB],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Participant can send WebRTC mesh offer signal to another participant; outsider blocked
  await assertSucceeds(
    bobDb.collection("groupCalls").doc("gcall_1").collection("signals").doc("sig_1").set({
      participantUids: [ALICE, BOB, CHARLIE],
      fromUid: BOB,
      toUid: ALICE,
      signalType: "offer",
      sdp: "v=0",
      createdAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(charlieDb.collection("groupCalls").doc("gcall_1").collection("signals").doc("sig_1").get());
  await assertFails(outsiderDb.collection("groupCalls").doc("gcall_1").collection("signals").doc("sig_1").get());
});


