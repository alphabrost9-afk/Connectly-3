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
const CAROL_UID = "carol_uid_003";
const ADMIN_UID = "admin_uid_999";
const OWNER_EMAIL = "kulvinderkaur15081981@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowPast(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function userProfilePayload(uid, fullName, username, role = "user", blocked = false) {
  const ts = nowPast(5000);
  return {
    uid,
    fullName,
    username,
    usernameLower: username.toLowerCase(),
    nameLower: fullName.toLowerCase(),
    bio: "Hey there, I'm on Connectly!",
    avatarData: "",
    avatarUrl: "",
    online: true,
    blocked,
    role,
    lastActiveAt: ts,
    createdAt: ts,
    updatedAt: ts,
  };
}

async function seedUsersAndAdmin() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("usernames").doc("alice_dev").set({ uid: ALICE_UID, username: "alice_dev", createdAt: nowPast(9000) });
    await db.collection("users").doc(ALICE_UID).set(userProfilePayload(ALICE_UID, "Alice Doe", "alice_dev"));
    await db.collection("users").doc(ALICE_UID).collection("private").doc("account").set({
      email: "alice@example.com",
      notificationsEnabled: true,
      createdAt: nowPast(9000),
      updatedAt: nowPast(9000),
    });

    await db.collection("usernames").doc("bob_smith").set({ uid: BOB_UID, username: "bob_smith", createdAt: nowPast(9000) });
    await db.collection("users").doc(BOB_UID).set(userProfilePayload(BOB_UID, "Bob Smith", "bob_smith"));

    await db.collection("usernames").doc("carol_lee").set({ uid: CAROL_UID, username: "carol_lee", createdAt: nowPast(9000) });
    await db.collection("users").doc(CAROL_UID).set(userProfilePayload(CAROL_UID, "Carol Lee", "carol_lee"));

    await db.collection("admins").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      role: "admin",
      label: "Connectly Admin",
      createdAt: nowPast(10000),
    });
    await db.collection("usernames").doc("connectly_owner").set({ uid: ADMIN_UID, username: "connectly_owner", createdAt: nowPast(10000) });
    await db.collection("users").doc(ADMIN_UID).set(userProfilePayload(ADMIN_UID, "Owner Admin", "connectly_owner", "admin"));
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

test("Unauthenticated users are denied all access", async () => {
  await seedUsersAndAdmin();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").limit(10).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("chats").get());
  await assertFails(unauth.collection("admins").doc(ADMIN_UID).get());
});

test("User onboarding creates atomic username + profile and denies self-admin/blocked escalation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const ts = nowPast(4000);

  // Atomic batch: username reservation + profile
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("usernames").doc("alice_dev"), {
    uid: ALICE_UID,
    username: "alice_dev",
    createdAt: ts,
  });
  batch.set(aliceDb.collection("users").doc(ALICE_UID), userProfilePayload(ALICE_UID, "Alice Doe", "alice_dev", "user", false));
  await assertSucceeds(batch.commit());

  // Attempt role escalation on update -> denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: nowPast(1000),
    })
  );

  // Attempt unblocking/modifying blocked flag -> denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      blocked: true,
      updatedAt: nowPast(1000),
    })
  );

  // Attempt valid profile update -> allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bio: "Updated bio!",
      online: false,
      lastActiveAt: nowPast(1000),
      updatedAt: nowPast(1000),
    })
  );

  // Non-owner cannot claim /admins/{uid}
  await assertFails(
    aliceDb.collection("admins").doc(ALICE_UID).set({
      uid: ALICE_UID,
      role: "admin",
      label: "Fake Admin",
      createdAt: nowPast(1000),
    })
  );
});

test("Bootstrapped owner email requires email_verified=true to claim admin", async () => {
  const unverifiedOwnerDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: OWNER_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(
    unverifiedOwnerDb.collection("admins").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      role: "admin",
      label: "Connectly Admin",
      createdAt: nowPast(1000),
    })
  );

  const verifiedOwnerDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    verifiedOwnerDb.collection("admins").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      role: "admin",
      label: "Connectly Admin",
      createdAt: nowPast(1000),
    })
  );
});

test("Authorized admin hbpoint9@gmail.com requires email_verified=true and can manage users once verified", async () => {
  await seedUsersAndAdmin();
  const secondAdminUid = "admin_hbpoint_uid_001";
  const secondAdminEmail = "hbpoint9@gmail.com";

  // Unverified spoof attempt must fail
  const unverifiedDb = testEnv.authenticatedContext(secondAdminUid, {
    email: secondAdminEmail,
    email_verified: false,
  }).firestore();
  await assertFails(
    unverifiedDb.collection("admins").doc(secondAdminUid).set({
      uid: secondAdminUid,
      role: "admin",
      label: "Connectly Admin",
      createdAt: nowPast(1000),
    })
  );
  await assertFails(unverifiedDb.collection("users").get());

  // Verified Google login (including mixed-case email) succeeds for admin bootstrap and unrestricted users list
  const verifiedDb = testEnv.authenticatedContext(secondAdminUid, {
    email: "HbPoint9@gmail.com",
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    verifiedDb.collection("admins").doc(secondAdminUid).set({
      uid: secondAdminUid,
      role: "admin",
      label: "Connectly Admin",
      createdAt: nowPast(1000),
    })
  );
  await assertSucceeds(verifiedDb.collection("users").get());
  await assertSucceeds(
    verifiedDb.collection("users").doc(BOB_UID).update({
      blocked: true,
      updatedAt: nowPast(500),
    })
  );
});

test("PII private account email is strictly isolated to owner and admin", async () => {
  await seedUsersAndAdmin();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("account").get());
  await assertSucceeds(adminDb.collection("users").doc(ALICE_UID).collection("private").doc("account").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("private").doc("account").get());
});

test("Bounded directory search works for users; unrestricted list works only for admin", async () => {
  await seedUsersAndAdmin();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").limit(50).get());
  await assertFails(aliceDb.collection("users").get());
  await assertSucceeds(adminDb.collection("users").get());

  // Admin can block & unblock Bob
  await assertSucceeds(
    adminDb.collection("users").doc(BOB_UID).update({
      blocked: true,
      updatedAt: nowPast(1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(BOB_UID).update({
      blocked: false,
      updatedAt: nowPast(500),
    })
  );
});

test("Friend requests: sender creates pending, recipient accepts, sender cannot self-accept, admin can view/manage", async () => {
  await seedUsersAndAdmin();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const ts = nowPast(3000);

  const reqId = `${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(
    aliceDb.collection("friend_requests").doc(reqId).set({
      fromUid: ALICE_UID,
      toUid: BOB_UID,
      fromName: "Alice Doe",
      fromUsername: "alice_dev",
      fromAvatarData: "",
      fromAvatarUrl: "",
      toName: "Bob Smith",
      toUsername: "bob_smith",
      toAvatarData: "",
      toAvatarUrl: "",
      participants: [ALICE_UID, BOB_UID],
      status: "pending",
      adminOrigin: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Third party cannot read or list
  await assertFails(carolDb.collection("friend_requests").doc(reqId).get());
  await assertSucceeds(aliceDb.collection("friend_requests").where("participants", "array-contains", ALICE_UID).get());
  await assertSucceeds(adminDb.collection("friend_requests").get());

  // Sender cannot accept own request
  await assertFails(
    aliceDb.collection("friend_requests").doc(reqId).update({
      status: "accepted",
      updatedAt: nowPast(1000),
    })
  );

  // Recipient accepts request
  await assertSucceeds(
    bobDb.collection("friend_requests").doc(reqId).update({
      status: "accepted",
      updatedAt: nowPast(1000),
    })
  );

  // Rejected request can be re-sent as pending by original sender
  const reqId2 = `${CAROL_UID}_${BOB_UID}`;
  await assertSucceeds(
    carolDb.collection("friend_requests").doc(reqId2).set({
      fromUid: CAROL_UID,
      toUid: BOB_UID,
      fromName: "Carol Lee",
      fromUsername: "carol_lee",
      fromAvatarData: "",
      fromAvatarUrl: "",
      toName: "Bob Smith",
      toUsername: "bob_smith",
      toAvatarData: "",
      toAvatarUrl: "",
      participants: [CAROL_UID, BOB_UID],
      status: "pending",
      adminOrigin: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("friend_requests").doc(reqId2).update({
      status: "rejected",
      updatedAt: nowPast(800),
    })
  );
  await assertSucceeds(
    carolDb.collection("friend_requests").doc(reqId2).update({
      status: "pending",
      updatedAt: nowPast(500),
    })
  );
});

test("Private chats and messages are strictly participant-only (even third-party admin blocked)", async () => {
  await seedUsersAndAdmin();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const ts = nowPast(4000);
  const chatId = `${ALICE_UID}_${BOB_UID}`;

  // Participants can check non-existent chat doc before creating it; third parties cannot
  await assertSucceeds(aliceDb.collection("chats").doc(chatId).get());
  await assertSucceeds(bobDb.collection("chats").doc(chatId).get());
  await assertFails(carolDb.collection("chats").doc(chatId).get());

  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set({
      participantIds: [ALICE_UID, BOB_UID],
      userAUid: ALICE_UID,
      userAName: "Alice Doe",
      userAUsername: "alice_dev",
      userAAvatarData: "",
      userAAvatarUrl: "",
      userARole: "user",
      userATyping: false,
      userBUid: BOB_UID,
      userBName: "Bob Smith",
      userBUsername: "bob_smith",
      userBAvatarData: "",
      userBAvatarUrl: "",
      userBRole: "user",
      userBTyping: false,
      adminChat: false,
      lastMessageText: "",
      lastMessageType: "none",
      lastMessageSenderId: "",
      lastMessageStatus: "none",
      lastMessageAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Non-participants (Carol AND even Admin!) cannot read private Alice-Bob chat
  await assertFails(carolDb.collection("chats").doc(chatId).get());
  await assertFails(adminDb.collection("chats").doc(chatId).get());

  // Alice sends message
  const msgRef = aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_001");
  await assertSucceeds(
    msgRef.set({
      senderId: ALICE_UID,
      senderName: "Alice Doe",
      senderRole: "user",
      receiverId: BOB_UID,
      participantIds: [ALICE_UID, BOB_UID],
      type: "text",
      text: "Hello Bob! 🚀",
      mediaData: "",
      mediaDurationSec: 0,
      status: "sent",
      createdAt: nowPast(2000),
    })
  );

  // Alice cannot spoof admin role
  await assertFails(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_spoof").set({
      senderId: ALICE_UID,
      senderName: "Alice Doe",
      senderRole: "admin",
      receiverId: BOB_UID,
      participantIds: [ALICE_UID, BOB_UID],
      type: "text",
      text: "Fake admin message",
      mediaData: "",
      mediaDurationSec: 0,
      status: "sent",
      createdAt: nowPast(1500),
    })
  );

  // Participants can list messages with aligned query; Carol & Admin cannot read Alice-Bob messages
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages")
      .where("participantIds", "array-contains", BOB_UID).get()
  );
  await assertFails(
    carolDb.collection("chats").doc(chatId).collection("messages").doc("msg_001").get()
  );
  await assertFails(
    carolDb.collection("chats").doc(chatId).collection("messages")
      .where("participantIds", "array-contains", ALICE_UID).get()
  );
  await assertFails(
    adminDb.collection("chats").doc(chatId).collection("messages").doc("msg_001").get()
  );
  await assertFails(
    adminDb.collection("chats").doc(chatId).collection("messages")
      .where("participantIds", "array-contains", ALICE_UID).get()
  );

  // Bob marks message seen; Bob cannot edit text
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_001").update({
      status: "seen",
      deliveredAt: nowPast(1000),
      seenAt: nowPast(500),
    })
  );
  await assertFails(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_001").update({
      text: "Tampered text",
    })
  );

  // Blocked user cannot send messages
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      blocked: true,
      updatedAt: nowPast(400),
    })
  );
  await assertFails(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_blocked").set({
      senderId: ALICE_UID,
      senderName: "Alice Doe",
      senderRole: "user",
      receiverId: BOB_UID,
      participantIds: [ALICE_UID, BOB_UID],
      type: "text",
      text: "Should be blocked",
      mediaData: "",
      mediaDurationSec: 0,
      status: "sent",
      createdAt: nowPast(200),
    })
  );
});

test("Admin can initiate transparent admin chat with any user and send admin-badged messages", async () => {
  await seedUsersAndAdmin();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowPast(4000);
  const chatId = `${ADMIN_UID}_${BOB_UID}`;

  await assertSucceeds(
    adminDb.collection("chats").doc(chatId).set({
      participantIds: [ADMIN_UID, BOB_UID],
      userAUid: ADMIN_UID,
      userAName: "Owner Admin",
      userAUsername: "connectly_owner",
      userAAvatarData: "",
      userAAvatarUrl: "",
      userARole: "admin",
      userATyping: false,
      userBUid: BOB_UID,
      userBName: "Bob Smith",
      userBUsername: "bob_smith",
      userBAvatarData: "",
      userBAvatarUrl: "",
      userBRole: "user",
      userBTyping: false,
      adminChat: true,
      lastMessageText: "",
      lastMessageType: "none",
      lastMessageSenderId: "",
      lastMessageStatus: "none",
      lastMessageAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    adminDb.collection("chats").doc(chatId).collection("messages").doc("msg_admin_1").set({
      senderId: ADMIN_UID,
      senderName: "Owner Admin",
      senderRole: "admin",
      receiverId: BOB_UID,
      participantIds: [ADMIN_UID, BOB_UID],
      type: "text",
      text: "Hello Bob, official Connectly support here.",
      mediaData: "",
      mediaDurationSec: 0,
      status: "sent",
      createdAt: nowPast(2000),
    })
  );

  await assertSucceeds(bobDb.collection("chats").doc(chatId).get());
});

test("Notifications are strictly recipient-scoped for reads and sender-authenticated for creates", async () => {
  await seedUsersAndAdmin();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("notifications").doc("notif_1").set({
      recipientId: BOB_UID,
      senderId: ALICE_UID,
      senderName: "Alice Doe",
      senderRole: "user",
      type: "message",
      title: "Alice Doe",
      body: "Hey Bob!",
      targetId: `${ALICE_UID}_${BOB_UID}`,
      read: false,
      createdAt: nowPast(2000),
    })
  );

  await assertFails(aliceDb.collection("notifications").doc("notif_1").get());
  await assertSucceeds(bobDb.collection("notifications").where("recipientId", "==", BOB_UID).get());
  await assertSucceeds(bobDb.collection("notifications").doc("notif_1").update({ read: true }));
});
