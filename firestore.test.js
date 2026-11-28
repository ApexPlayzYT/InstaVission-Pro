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
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

function makeUserDoc(uid, username, overrides = {}) {
  const ts = pastTime(5000);
  return {
    uid,
    username,
    usernameLower: username.toLowerCase(),
    bio: "",
    photoUrl: "",
    followers: [],
    following: [],
    followersCount: 0,
    followingCount: 0,
    postsCount: 0,
    likedCategories: [],
    visibility: "public",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makePostDoc(creatorId, creatorUsername, overrides = {}) {
  const ts = pastTime(4000);
  return {
    creatorId,
    creatorUsername,
    creatorPhotoUrl: "",
    imageUrl: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
    caption: "Hello InstaVission Pro",
    likes: [],
    commentsCount: 0,
    visibility: "public",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makeReelDoc(creatorId, creatorUsername, overrides = {}) {
  const ts = pastTime(4000);
  return {
    creatorId,
    creatorUsername,
    creatorPhotoUrl: "",
    videoUrl: "https://example.com/reel.mp4",
    thumbnailUrl: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
    caption: "Creative transitions",
    category: "Creative",
    likes: [],
    reposts: [],
    commentsCount: 0,
    visibility: "public",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("posts").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("reels").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("stories").where("visibility", "==", "public").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(makeUserDoc(ALICE_UID, "alice"))
  );
});

test("User profile creation, private PII isolation, shadow field rejection, and follow toggle", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Create Alice & Bob public profiles
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(makeUserDoc(ALICE_UID, "alice_pro"))
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set(makeUserDoc(BOB_UID, "bob_creator"))
  );

  // Private PII doc: owner can write & read, other user cannot
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("account").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      createdAt: pastTime(2000),
      updatedAt: pastTime(1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("account").get()
  );

  // Reject ghost field / role escalation / future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isVerified: true,
      updatedAt: pastTime(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bio: "Future bio",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject unfiltered user list query
  await assertFails(aliceDb.collection("users").get());
  // Aligned public query succeeds
  await assertSucceeds(aliceDb.collection("users").where("visibility", "==", "public").get());

  // Alice follows Bob via batch write (mirrors FollowRepository)
  const followBatch = aliceDb.batch();
  followBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    following: [BOB_UID],
    followingCount: 1,
    updatedAt: pastTime(500),
  });
  followBatch.update(aliceDb.collection("users").doc(BOB_UID), {
    followers: [ALICE_UID],
    followersCount: 1,
    updatedAt: pastTime(500),
  });
  await assertSucceeds(followBatch.commit());

  // Bob cannot hijack Alice's bio or inject Charlie into Alice's followers
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      bio: "Hijacked",
      updatedAt: pastTime(300),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      followers: [CHARLIE_UID],
      followersCount: 1,
      updatedAt: pastTime(300),
    })
  );
});

test("Posts, likes, comments, and aligned queries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set(makePostDoc(ALICE_UID, "alice_pro"))
  );

  // Unfiltered posts query must fail; visibility-filtered query succeeds
  await assertFails(bobDb.collection("posts").get());
  await assertSucceeds(bobDb.collection("posts").where("visibility", "==", "public").get());

  // Bob likes Alice's post
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").update({
      likes: [BOB_UID],
      updatedAt: pastTime(500),
    })
  );

  // Bob cannot edit Alice's caption
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      caption: "Hacked caption",
      updatedAt: pastTime(400),
    })
  );

  // Bob adds a comment and increments commentsCount atomically
  const commentBatch = bobDb.batch();
  commentBatch.set(
    bobDb.collection("posts").doc("post_1").collection("comments").doc("c_1"),
    {
      userId: BOB_UID,
      username: "bob_creator",
      photoUrl: "",
      text: "Great shot!",
      visibility: "public",
      createdAt: pastTime(300),
    }
  );
  commentBatch.update(bobDb.collection("posts").doc("post_1"), {
    commentsCount: 1,
    updatedAt: pastTime(300),
  });
  await assertSucceeds(commentBatch.commit());

  // Bob cannot delete Alice's post
  await assertFails(bobDb.collection("posts").doc("post_1").delete());
});

test("Reels, reposts, and stories enforce ownership and validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("reels").doc("reel_1").set(makeReelDoc(ALICE_UID, "alice_pro"))
  );

  // Bob reposts Alice's reel onto his own profile via batch
  const repostBatch = bobDb.batch();
  repostBatch.update(bobDb.collection("reels").doc("reel_1"), {
    reposts: [BOB_UID],
    updatedAt: pastTime(300),
  });
  repostBatch.set(
    bobDb.collection("users").doc(BOB_UID).collection("reposts").doc("reel_1"),
    {
      reelId: "reel_1",
      videoUrl: "https://example.com/reel.mp4",
      thumbnailUrl: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
      caption: "Creative transitions",
      category: "Creative",
      creatorId: ALICE_UID,
      creatorUsername: "alice_pro",
      repostedAt: pastTime(300),
    }
  );
  await assertSucceeds(repostBatch.commit());

  // Stories create + aligned query
  await assertSucceeds(
    aliceDb.collection("stories").doc("story_1").set({
      userId: ALICE_UID,
      username: "alice_pro",
      userPhotoUrl: "",
      imageUrl: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
      caption: "Morning vibe",
      visibility: "public",
      createdAt: pastTime(500),
    })
  );
  await assertFails(bobDb.collection("stories").get());
  await assertSucceeds(bobDb.collection("stories").where("visibility", "==", "public").get());
});

test("1-on-1 chats isolate messages strictly to participants", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  const chatId = `${ALICE_UID}_${BOB_UID}`;
  const participants = [ALICE_UID, BOB_UID];
  const ts = pastTime(500);

  // Alice sends first message in batch creating chat thread + message
  const msgBatch = aliceDb.batch();
  msgBatch.set(aliceDb.collection("chats").doc(chatId), {
    participantIds: participants,
    lastMessage: "Hey Bob!",
    lastSenderId: ALICE_UID,
    createdAt: ts,
    updatedAt: ts,
  });
  msgBatch.set(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_1"),
    {
      participantIds: participants,
      senderId: ALICE_UID,
      text: "Hey Bob!",
      createdAt: ts,
    }
  );
  await assertSucceeds(msgBatch.commit());

  // Bob can query chats and messages scoped to his UID
  await assertSucceeds(
    bobDb.collection("chats").where("participantIds", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc(chatId)
      .collection("messages")
      .where("participantIds", "array-contains", BOB_UID)
      .get()
  );

  // Charlie cannot read or write in Alice & Bob's chat
  await assertFails(charlieDb.collection("chats").doc(chatId).get());
  await assertFails(
    charlieDb
      .collection("chats")
      .doc(chatId)
      .collection("messages")
      .where("participantIds", "array-contains", BOB_UID)
      .get()
  );
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages").doc("msg_2").set({
      participantIds: participants,
      senderId: CHARLIE_UID,
      text: "Intruder",
      createdAt: pastTime(100),
    })
  );
});
