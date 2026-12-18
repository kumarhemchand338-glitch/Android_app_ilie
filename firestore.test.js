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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").where("accountPrivate", "==", false).get());
  await assertFails(unauthDb.collection("posts").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("jobs").where("status", "==", "OPEN").get());
});

test("Users profile create, owner update, PII isolation, and public list alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Alice creates public profile (no PII)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      fullName: "Alice Sharma",
      profession: "Electrician",
      skills: ["Solar Wiring", "Home Fitting"],
      experienceYears: 4,
      bio: "Certified electrician",
      country: "India",
      state: "Delhi",
      city: "New Delhi",
      preferredLanguage: "English",
      accountPrivate: false,
      profileCompleted: true,
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      rating: 0.0,
      reviewsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice writes private PII
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("info").set({
      uid: ALICE_UID,
      email: "alice@example.com",
      phoneNumber: "+919999999999",
      blockedUserIds: [],
      notifyLikes: true,
      notifyComments: true,
      notifyMessages: true,
      notifyJobs: true,
      notifyFollows: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's private PII
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("info").get()
  );

  // Bob cannot overwrite Alice's profile fields
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      fullName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Aligned public query succeeds, unfiltered query fails
  await assertSucceeds(
    bobDb.collection("users").where("accountPrivate", "==", false).get()
  );
  await assertFails(bobDb.collection("users").get());
});

test("Posts create, edit, like, comment, and ownership enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice Sharma",
      authorProfession: "Electrician",
      authorLocation: "Delhi",
      caption: "Completed a 5kW solar installation!",
      mediaUrls: [],
      hashtags: ["#solar"],
      skills: ["Solar Wiring"],
      taggedUserNames: [],
      location: "Delhi",
      visibility: "PUBLIC",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot edit or delete Alice's post
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      caption: "Tampered",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("posts").doc("post_1").delete());

  // Bob can like & comment
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").collection("likes").doc(BOB_UID).set({
      userId: BOB_UID,
      createdAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").collection("comments").doc("c_1").set({
      postId: "post_1",
      authorId: BOB_UID,
      authorName: "Bob Verma",
      authorProfession: "Plumber",
      text: "Clean panel routing!",
      createdAt: new Date(Date.now() - 500),
    })
  );

  // Aligned public feed query succeeds
  await assertSucceeds(
    bobDb.collection("posts").where("visibility", "==", "PUBLIC").get()
  );
});

test("FOLLOWERS posts require a real follower relationship", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("posts").doc("followers_post").set({
      authorId: ALICE_UID,
      authorName: "Alice Sharma",
      caption: "Followers-only update",
      visibility: "FOLLOWERS",
      createdAt: now,
      updatedAt: now,
    })
  );

  // A signed-in stranger must not read a followers-only post.
  await assertFails(bobDb.collection("posts").doc("followers_post").get());

  // The target user creates the follower edge under the author's profile.
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("followers").doc(BOB_UID).set({
      followerId: BOB_UID,
      createdAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("posts").doc("followers_post").get());
  await assertFails(charlieDb.collection("posts").doc("followers_post").get());
});

test("Jobs, Applications, Conversations, and Notifications isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("jobs").doc("job_1").set({
      createdBy: ALICE_UID,
      companyName: "Sharma Electricals",
      title: "Electrician Needed",
      category: "Trades",
      description: "Residential wiring specialist",
      requiredSkills: ["Home Wiring"],
      experienceRequired: "1-3 years",
      salaryRange: "$400 - $700 / mo",
      salaryMin: 400,
      jobType: "Full-time",
      remoteWork: false,
      location: "Delhi, India",
      deadline: "2026-12-31",
      status: "OPEN",
      applicantsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("jobs").doc("job_1").collection("applications").doc(BOB_UID).set({
      jobId: "job_1",
      jobTitle: "Electrician Needed",
      companyName: "Sharma Electricals",
      jobOwnerId: ALICE_UID,
      applicantId: BOB_UID,
      applicantName: "Bob Verma",
      applicantProfession: "Technician",
      coverNote: "Available immediately.",
      status: "SUBMITTED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Conversation scoped to participants
  const chatId = "alice_123_bob_456";
  await assertSucceeds(
    aliceDb.collection("conversations").doc(chatId).set({
      participantIds: [ALICE_UID, BOB_UID],
      lastMessage: "Hello Bob!",
      lastSenderId: ALICE_UID,
      activeRequest: false,
      acceptedBy: [ALICE_UID, BOB_UID],
      typingUserIds: [],
      createdAt: now,
      lastMessageAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(chatId).collection("messages").doc("msg_1").set({
      conversationId: chatId,
      participantIds: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      text: "Hello Bob!",
      mediaKind: "NONE",
      readBy: [ALICE_UID],
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").where("participantIds", "array-contains", BOB_UID).get()
  );

  // Notifications scoped to recipient
  await assertSucceeds(
    aliceDb.collection("notifications").doc("n_1").set({
      recipientId: BOB_UID,
      actorId: ALICE_UID,
      actorName: "Alice Sharma",
      type: "MESSAGE",
      targetId: chatId,
      message: "Sent you a message",
      unread: true,
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("notifications").where("recipientId", "==", BOB_UID).get()
  );
  await assertFails(
    aliceDb.collection("notifications").where("recipientId", "==", BOB_UID).get()
  );
});
