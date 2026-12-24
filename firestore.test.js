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
const ADMIN_UID = "admin_789";
const ADMIN_EMAIL = "sazzzzzzzat@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedAdminContext() {
  return testEnv.authenticatedContext("spoof_1", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Public draws: guest can read published draw, cannot read draft or write", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("draws").doc("draw_118").set({
      drawNumber: 118,
      drawDate: "31 January 2025",
      seriesNote: "All series",
      firstPrize: "0123456",
      secondPrize: "0654321",
      thirdPrizes: ["0111111", "0222222"],
      fourthPrizes: ["0333333", "0444444"],
      fifthPrizes: ["0555555"],
      firstAmount: 600000,
      secondAmount: 325000,
      thirdAmount: 100000,
      fourthAmount: 50000,
      fifthAmount: 10000,
      published: true,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("draws").doc("draw_119_draft").set({
      drawNumber: 119,
      drawDate: "30 April 2025",
      firstPrize: "0999999",
      secondPrize: "0888888",
      published: false,
      createdAt: past,
      updatedAt: past,
    });
  });

  const guestDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(guestDb.collection("draws").doc("draw_118").get());
  await assertSucceeds(
    guestDb.collection("draws").where("published", "==", true).get()
  );
  await assertFails(guestDb.collection("draws").doc("draw_119_draft").get());
  await assertFails(guestDb.collection("draws").get());
  await assertFails(
    guestDb.collection("draws").doc("draw_120").set({
      drawNumber: 120,
      drawDate: "31 July 2025",
      firstPrize: "0100000",
      secondPrize: "0200000",
      published: true,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Admin role & email spoofing guard: verified admin can write draws and sync config", async () => {
  const past = new Date(Date.now() - 5000);
  const adminDb = adminContext().firestore();
  const spoofDb = spoofedAdminContext().firestore();

  const drawPayload = {
    drawNumber: 121,
    drawDate: "31 October 2025",
    seriesNote: "Series A-Z",
    firstPrize: "0123456",
    secondPrize: "0234567",
    thirdPrizes: ["0345678"],
    fourthPrizes: ["0456789"],
    fifthPrizes: ["0567890"],
    firstAmount: 600000,
    secondAmount: 325000,
    thirdAmount: 100000,
    fourthAmount: 50000,
    fifthAmount: 10000,
    published: true,
    createdAt: past,
    updatedAt: past,
  };

  await assertFails(spoofDb.collection("draws").doc("draw_121").set(drawPayload));
  await assertSucceeds(adminDb.collection("draws").doc("draw_121").set(drawPayload));

  // Private admin_config denied for non-admin & spoofed admin
  await assertFails(
    testEnv.authenticatedContext(ALICE_UID).firestore().collection("admin_config").doc("sync").get()
  );
  await assertFails(spoofDb.collection("admin_config").doc("sync").get());
  await assertSucceeds(
    adminDb.collection("admin_config").doc("sync").set({
      sheetWebhookUrl: "https://script.google.com/macros/s/abc/exec",
      updatedAt: past,
    })
  );
  await assertSucceeds(
    adminDb.collection("admin_config").doc("sync").set({
      sheetWebhookUrl: "https://script.google.com/macros/s/abc/exec",
      sheetApiKey: "test-api-key-12345",
      updatedAt: past,
    })
  );
  await assertFails(
    adminDb.collection("admin_config").doc("sync").set({
      sheetWebhookUrl: "https://script.google.com/macros/s/abc/exec",
      sheetApiKey: "k".repeat(161),
      updatedAt: past,
    })
  );
  await assertSucceeds(
    adminDb.collection("admin_config").doc("sync").set({
      sheetWebhookUrl: "https://script.google.com/macros/s/abc/exec",
      sheetApiKey: "test-api-key-12345",
      customAppsScript: "function doPost(e) { return ContentService.createTextOutput('{}'); }",
      updatedAt: past,
    })
  );
  await assertFails(
    adminDb.collection("admin_config").doc("sync").set({
      sheetWebhookUrl: "https://script.google.com/macros/s/abc/exec",
      customAppsScript: "a".repeat(60001),
      updatedAt: past,
    })
  );
  await assertFails(
    spoofDb.collection("admin_config").doc("sync").set({
      sheetWebhookUrl: "https://script.google.com/macros/s/abc/exec",
      sheetApiKey: "spoof-key",
      updatedAt: past,
    })
  );
  await assertSucceeds(adminDb.collection("admin_config").doc("sync").get());
});

test("User profiles & saved bonds: strict PII isolation and no self-upgraded PAID_ACTIVE", async () => {
  const past = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      phone: "01700000000",
      alertMode: "FREE",
      paymentMethod: "NONE",
      paymentTrxId: "",
      paymentAmount: 0,
      bondCount: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // User cannot self-assign PAID_ACTIVE or spoof paidExpiresAt
  const oneYearLater = new Date(Date.now() + 365 * 24 * 60 * 60 * 1000);
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      alertMode: "PAID_ACTIVE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      paidExpiresAt: oneYearLater,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // User can request PAID_PENDING
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      alertMode: "PAID_PENDING",
      paymentMethod: "BKASH",
      paymentTrxId: "TRX998877",
      paymentAmount: 20,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot read Alice profile or list users
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Admin can list users and upgrade to PAID_ACTIVE with 1-year paidExpiresAt
  const adminDb = adminContext().firestore();
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      alertMode: "PAID_ACTIVE",
      paidExpiresAt: oneYearLater,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // After 1 year (or when renewing), PAID_ACTIVE user can submit PAID_PENDING renewal without touching paidExpiresAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      alertMode: "PAID_PENDING",
      paymentMethod: "ROCKET",
      paymentTrxId: "RKT2026RENEW",
      paymentAmount: 20,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Saved bond subcollection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bonds").doc("b1").set({
      userId: ALICE_UID,
      bondNumber: "0123456",
      series: "Kha",
      note: "Gift bond",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("bonds").doc("bad").set({
      userId: ALICE_UID,
      bondNumber: "123", // must be 7 digits
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("bonds").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("bonds").get());
});

test("Marketplace & Paid Requests: ownership and status enforcement", async () => {
  const past = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const guestDb = testEnv.unauthenticatedContext().firestore();
  const adminDb = adminContext().firestore();

  await assertSucceeds(
    aliceDb.collection("marketplace").doc("l1").set({
      sellerUid: ALICE_UID,
      bondNumber: "0123456",
      drawNumber: 118,
      prizeRank: "1st Prize",
      prizeAmount: 600000,
      askingPrice: 580000,
      sellerName: "Alice",
      sellerPhone: "01711111111",
      note: "Dhaka handover",
      status: "ACTIVE",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    guestDb.collection("marketplace").where("status", "==", "ACTIVE").get()
  );
  await assertFails(
    bobDb.collection("marketplace").doc("l1").update({
      askingPrice: 1000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Paid Request flow
  await assertSucceeds(
    aliceDb.collection("paid_requests").doc("r1").set({
      userId: ALICE_UID,
      userName: "Alice",
      userEmail: "alice@example.com",
      phone: "01711111111",
      paymentMethod: "BKASH",
      trxId: "BK123456",
      amount: 20,
      status: "PENDING",
      adminNote: "",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("paid_requests").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(bobDb.collection("paid_requests").doc("r1").get());
  await assertFails(
    aliceDb.collection("paid_requests").doc("r1").update({
      status: "APPROVED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    adminDb.collection("paid_requests").doc("r1").update({
      status: "APPROVED",
      adminNote: "Verified",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
