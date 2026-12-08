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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function makeSeat(seatIndex, color, uid = "", name = "", bot = false) {
  return {
    seatIndex,
    color,
    uid,
    name: name || (bot ? `Bot ${seatIndex + 1}` : `Player ${seatIndex + 1}`),
    bot,
    difficulty: "MEDIUM",
    aiTakeover: false,
    connected: uid.length > 0,
    lastSeenMs: Date.now(),
    tokens: [-1, -1, -1, -1],
    rank: 0,
  };
}

function makeRoomPayload(roomCode, hostUid, nowDate) {
  return {
    roomCode,
    hostUid,
    status: "WAITING",
    playerCount: 4,
    memberUids: [hostUid],
    seats: [
      makeSeat(0, "RED", hostUid, "Alice"),
      makeSeat(1, "GREEN", "", "Open"),
      makeSeat(2, "YELLOW", "", "Open"),
      makeSeat(3, "BLUE", "", "Open"),
    ],
    currentTurnSeat: 0,
    diceValue: 0,
    rolled: false,
    consecutiveSixes: 0,
    turnStartedAt: nowDate,
    turnTimeoutSeconds: 15,
    lastAction: "Room created",
    finishedCount: 0,
    createdAt: nowDate,
    updatedAt: nowDate,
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

test("Unauthenticated users cannot read or write users, rooms, or messages", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("rooms").doc("482915").get());
  await assertFails(unauthDb.collection("rooms").get());
  await assertFails(unauthDb.collection("rooms").doc("482915").set(makeRoomPayload("482915", ALICE_UID, now)));
});

test("UserProfile: owner create/update succeeds; cross-user and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      gamesPlayed: 0,
      gamesWon: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      gamesPlayed: 1,
      gamesWon: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: new Date(Date.now() - 1000) }));

  // Ghost field denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("LudoRoom: create, join, start, gameplay move, terminal lock, and filtered list", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Invalid room code rejected
  await assertFails(aliceDb.collection("rooms").doc("BAD1").set(makeRoomPayload("BAD1", ALICE_UID, created)));

  // Valid 6-digit room create
  await assertSucceeds(aliceDb.collection("rooms").doc("482915").set(makeRoomPayload("482915", ALICE_UID, created)));

  // Unfiltered list fails; filtered memberUids list succeeds
  await assertFails(aliceDb.collection("rooms").get());
  await assertSucceeds(aliceDb.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get());

  // Bob joins waiting room
  await assertSucceeds(
    bobDb.collection("rooms").doc("482915").update({
      memberUids: [ALICE_UID, BOB_UID],
      seats: [
        makeSeat(0, "RED", ALICE_UID, "Alice"),
        makeSeat(1, "GREEN", BOB_UID, "Bob"),
        makeSeat(2, "YELLOW", "", "Bot 3", true),
        makeSeat(3, "BLUE", "", "Bot 4", true),
      ],
      lastAction: "Bob joined",
      updatedAt: new Date(Date.now() - 4000),
    })
  );

  // Non-host Bob cannot start the game
  await assertFails(
    bobDb.collection("rooms").doc("482915").update({
      status: "PLAYING",
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  // Host Alice starts the game
  await assertSucceeds(
    aliceDb.collection("rooms").doc("482915").update({
      status: "PLAYING",
      turnStartedAt: new Date(Date.now() - 2500),
      lastAction: "Match started",
      updatedAt: new Date(Date.now() - 2500),
    })
  );

  // Non-member Charlie cannot update playing room
  await assertFails(
    charlieDb.collection("rooms").doc("482915").update({
      diceValue: 6,
      rolled: true,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Member Alice rolls dice and finishes game
  await assertSucceeds(
    aliceDb.collection("rooms").doc("482915").update({
      diceValue: 6,
      rolled: true,
      consecutiveSixes: 1,
      status: "FINISHED",
      finishedCount: 1,
      lastAction: "Alice won!",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: no further updates allowed after FINISHED
  await assertFails(
    aliceDb.collection("rooms").doc("482915").update({
      diceValue: 3,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("ChatMessage: room members can send and query; non-members are denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("rooms").doc("991122").set(makeRoomPayload("991122", ALICE_UID, created)));

  await assertSucceeds(
    aliceDb.collection("rooms").doc("991122").collection("messages").doc("msg_1").set({
      roomId: "991122",
      senderUid: ALICE_UID,
      senderName: "Alice",
      senderColor: "RED",
      text: "Well played!",
      kind: "QUICK",
      memberUids: [ALICE_UID],
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Filtered memberUids query succeeds for Alice
  await assertSucceeds(
    aliceDb.collection("rooms").doc("991122").collection("messages").where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Unfiltered query fails
  await assertFails(aliceDb.collection("rooms").doc("991122").collection("messages").get());

  // Non-member Charlie cannot send spoofed message
  await assertFails(
    charlieDb.collection("rooms").doc("991122").collection("messages").doc("msg_2").set({
      roomId: "991122",
      senderUid: CHARLIE_UID,
      senderName: "Charlie",
      senderColor: "BLUE",
      text: "Intruder!",
      kind: "TEXT",
      memberUids: [ALICE_UID, CHARLIE_UID],
      createdAt: new Date(Date.now() - 1000),
    })
  );
});
