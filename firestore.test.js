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
  const past = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("public_profiles").where("discoverable", "==", true).get());
  await assertFails(unauthDb.collection("chats").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      preferredLanguage: "fr",
      themeMode: "system",
      notificationsEnabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Private user profile PII isolation and partial updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      preferredLanguage: "fr",
      themeMode: "dark",
      notificationsEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob cannot read Alice's private profile (PII)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Alice can update language and theme, preserving createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "sg",
      themeMode: "light",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Shadow update with ghost key must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Tampered future timestamp must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Public profiles: discoverable filter query succeeds, unfiltered query fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice K.",
      searchName: "alice k.",
      roleLabel: "Étudiante",
      discoverable: true,
      online: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Filtered query matching rule succeeds
  await assertSucceeds(
    bobDb.collection("public_profiles").where("discoverable", "==", true).get()
  );

  // Unfiltered list fails
  await assertFails(bobDb.collection("public_profiles").get());
});

test("Chats and messages: member access, read receipts, own-message delete, and outsider isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_1").set({
      title: "Groupe Maths",
      group: true,
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastMessageText: "Bonjour !",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: created,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Filtered query for member succeeds; unfiltered fails
  await assertSucceeds(
    bobDb.collection("chats").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(bobDb.collection("chats").get());
  await assertFails(charlieDb.collection("chats").doc("chat_1").get());

  // Alice sends message
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").set({
      chatId: "chat_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Voici le résumé du cours.",
      messageType: "text",
      memberUids: [ALICE_UID, BOB_UID],
      deliveredTo: [ALICE_UID],
      readBy: [ALICE_UID],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Charlie cannot read Alice/Bob messages via get, unfiltered list, or querying Alice's UID
  await assertFails(
    charlieDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").get()
  );
  await assertFails(
    charlieDb.collection("chats").doc("chat_1").collection("messages").get()
  );
  await assertFails(
    charlieDb.collection("chats").doc("chat_1").collection("messages")
      .where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(
    charlieDb.collection("chats").doc("chat_1").collection("messages").doc("msg_hack").set({
      chatId: "chat_1",
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      text: "Intrusion",
      messageType: "text",
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      deliveredTo: [CHARLIE_UID],
      readBy: [CHARLIE_UID],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob can read messages and update readBy receipt, but CANNOT delete Alice's message
  await assertSucceeds(
    bobDb.collection("chats").doc("chat_1").collection("messages")
      .where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").update({
      deliveredTo: [ALICE_UID, BOB_UID],
      readBy: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").delete()
  );

  // Alice can delete her own message
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").delete()
  );
});

test("Chat messages: delete for me and delete for everyone rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_del").set({
      title: "Revision",
      group: false,
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastMessageText: "Salut",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: created,
      createdAt: created,
      updatedAt: created,
    })
  );

  const aliceMsg = aliceDb.collection("chats").doc("chat_del").collection("messages").doc("msg_2");
  const bobMsg = bobDb.collection("chats").doc("chat_del").collection("messages").doc("msg_2");
  const charlieMsg = charlieDb.collection("chats").doc("chat_del").collection("messages").doc("msg_2");

  await assertSucceeds(
    aliceMsg.set({
      chatId: "chat_del",
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Message confidentiel",
      messageType: "text",
      memberUids: [ALICE_UID, BOB_UID],
      deliveredTo: [ALICE_UID],
      readBy: [ALICE_UID],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Outsider cannot hide or edit message
  await assertFails(charlieMsg.update({ deletedFor: [CHARLIE_UID], updatedAt: now }));

  // Bob cannot hide a message on behalf of Alice or both users at once
  await assertFails(bobMsg.update({ deletedFor: [ALICE_UID], updatedAt: now }));
  await assertFails(bobMsg.update({ deletedFor: [BOB_UID, ALICE_UID], updatedAt: now }));

  // Bob cannot tamper with text while updating deletedFor
  await assertFails(bobMsg.update({ deletedFor: [BOB_UID], text: "Modifie", updatedAt: now }));

  // Bob CAN hide Alice's message for himself
  await assertSucceeds(bobMsg.update({ deletedFor: [BOB_UID], updatedAt: now }));

  // Bob CANNOT inject Alice after he is already in deletedFor
  await assertFails(bobMsg.update({ deletedFor: [BOB_UID, ALICE_UID], updatedAt: now }));

  // Alice cannot remove Bob from deletedFor when hiding for herself
  await assertFails(aliceMsg.update({ deletedFor: [ALICE_UID], updatedAt: now }));

  // Alice CAN append herself to deletedFor
  await assertSucceeds(aliceMsg.update({ deletedFor: [BOB_UID, ALICE_UID], updatedAt: now }));

  // Bob (recipient) cannot delete Alice's message for everyone
  await assertFails(
    bobMsg.update({ text: "", messageType: "text", deletedForEveryone: true, updatedAt: now })
  );

  // Alice (sender) cannot mark deletedForEveryone while keeping text
  await assertFails(
    aliceMsg.update({ text: "Encore la", messageType: "text", deletedForEveryone: true, updatedAt: now })
  );

  // Alice CAN delete for everyone when scrubbing text and resetting type to text
  await assertSucceeds(
    aliceMsg.update({ text: "", messageType: "text", deletedForEveryone: true, updatedAt: now })
  );

  // Alice can also update chat lastMessageText preview
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_del").update({
      lastMessageText: "Ce message a été supprimé",
      updatedAt: now,
    })
  );
});

test("LTB AI sessions and messages: strict owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_sessions").doc("sess_1").set({
      userId: ALICE_UID,
      title: "Révision Physique",
      lastSnippet: "La loi d'Ohm...",
      messageCount: 2,
      pinned: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_messages").doc("aimsg_1").set({
      userId: ALICE_UID,
      sessionId: "sess_1",
      sessionTitle: "Révision Physique",
      role: "user",
      text: "Explique-moi la loi d'Ohm avec un exemple.",
      attachmentType: "none",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_messages").get()
  );

  // Bob cannot access Alice's AI sessions or messages
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("ai_sessions").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("ai_messages").get()
  );
});

test("Detailed private profile fields stay owner-only and enforce age bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice K.",
      firstName: "Alice",
      lastName: "Koyangbo",
      age: 17,
      address: "Bangui, Quartier Fouh",
      phone: "+236 75 00 00 00",
      className: "Terminale F3",
      studentId: "LTB-2026-001",
      schoolName: "Lycée Technique de Bangui",
      preferredLanguage: "fr",
      themeMode: "dark",
      notificationsEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invalid age rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      age: 5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot read Alice's private details (age, address, phone, studentId)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
});

test("LTB Bangui announcements: signed-in read/publish, no verifiedOfficial spoofing, author-only edit/delete", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Unauthenticated denied
  await assertFails(unauthDb.collection("announcements").get());

  // Spoofing verifiedOfficial = true from client must fail
  await assertFails(
    aliceDb.collection("announcements").doc("ann_spoof").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorRole: "Élève",
      title: "Fausse note officielle",
      body: "Test de spoofing",
      category: "URGENT",
      targetClass: "Toutes classes",
      pinned: true,
      verifiedOfficial: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid announcement create succeeds
  await assertSucceeds(
    aliceDb.collection("announcements").doc("ann_valid").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorRole: "Déléguée",
      title: "Réunion des délégués jeudi",
      body: "Rendez-vous dans la salle polyvalente à 15h.",
      category: "EVENEMENT",
      targetClass: "Terminale F3",
      pinned: false,
      verifiedOfficial: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob can read announcements
  await assertSucceeds(bobDb.collection("announcements").doc("ann_valid").get());
  await assertSucceeds(bobDb.collection("announcements").get());

  // Bob cannot edit or delete Alice's announcement
  await assertFails(
    bobDb.collection("announcements").doc("ann_valid").update({
      pinned: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("announcements").doc("ann_valid").delete());

  // Alice cannot elevate her own announcement to verifiedOfficial = true
  await assertFails(
    aliceDb.collection("announcements").doc("ann_valid").update({
      verifiedOfficial: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice can pin and delete her own announcement
  await assertSucceeds(
    aliceDb.collection("announcements").doc("ann_valid").update({
      pinned: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(aliceDb.collection("announcements").doc("ann_valid").delete());
});

test("Chat messages: reactions (own UID only), sender edit, and reply/forward", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_3").set({
      title: "Terminale F3",
      group: true,
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastMessageText: "Salut",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: created,
      createdAt: created,
      updatedAt: created,
    })
  );

  const aliceMsg = aliceDb.collection("chats").doc("chat_3").collection("messages").doc("msg_r1");
  const bobMsg = bobDb.collection("chats").doc("chat_3").collection("messages").doc("msg_r1");

  await assertSucceeds(
    aliceMsg.set({
      chatId: "chat_3",
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Original",
      messageType: "text",
      replyToMessageId: "msg_prev",
      replyToSenderName: "Bob",
      replyToText: "Question",
      forwarded: true,
      memberUids: [ALICE_UID, BOB_UID],
      deliveredTo: [ALICE_UID],
      readBy: [ALICE_UID],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob cannot react under Alice's UID
  await assertFails(bobMsg.update({ reactions: { [ALICE_UID]: "👍" }, updatedAt: now }));

  // Bob CAN react under his own UID
  await assertSucceeds(bobMsg.update({ reactions: { [BOB_UID]: "👍" }, updatedAt: now }));

  // Alice CAN add her own reaction without touching Bob's
  await assertSucceeds(aliceMsg.update({ reactions: { [BOB_UID]: "👍", [ALICE_UID]: "❤️" }, updatedAt: now }));

  // Bob CANNOT edit Alice's message text
  await assertFails(bobMsg.update({ text: "Piraté", edited: true, updatedAt: now }));

  // Alice CAN edit her own message
  await assertSucceeds(aliceMsg.update({ text: "Corrigé !", edited: true, updatedAt: now }));
});

test("LTB AI 3.0 memories and task queue: strict owner isolation and validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_memories").doc("mem_1").set({
      userId: ALICE_UID,
      title: "Filière scolaire",
      content: "Je suis en Terminale F3 électrotechnique.",
      category: "fact",
      persistence: "persistent",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob cannot read or write Alice's memories
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("ai_memories").doc("mem_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("ai_memories").get());

  // Invalid category rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_memories").doc("mem_bad").set({
      userId: ALICE_UID,
      title: "Bad",
      content: "Invalid category",
      category: "secret_admin",
      persistence: "persistent",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Task queue create and progress update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_tasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "Tableau Excel notes",
      prompt: "Crée un tableau de moyennes trimestrielles.",
      taskType: "excel",
      status: "pending",
      progress: 0,
      resultSummary: "",
      requiresConfirmation: false,
      confirmed: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_tasks").doc("task_1").update({
      status: "completed",
      progress: 100,
      resultSummary: "Fichier Excel généré.",
      outputFileName: "moyennes.xlsx",
      updatedAt: now,
    })
  );

  // Progress > 100 rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_tasks").doc("task_1").update({
      progress: 150,
      updatedAt: now,
    })
  );

  // Bob denied access to Alice's tasks
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("ai_tasks").get());
});


