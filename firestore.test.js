import { test, before, after, beforeEach } from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} from "@firebase/rules-unit-testing";
import {
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  collection,
  getDocs,
  serverTimestamp,
  writeBatch,
} from "firebase/firestore";

const PROJECT_ID = "demo-no-project";
const DB_ID = "ai-studio-android-bizmaste-11eb864f-ae71-4cc0-ab25-2831271b87aa";
const BIZ_ID = "biz-malawi-1";
const OTHER_BIZ = "biz-other-2";

let testEnv;

before(async () => {
  const rules = fs.readFileSync("firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      databaseId: DB_ID,
      rules,
      host: "127.0.0.1",
      port: 8085,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

function ctxDb(uid, token = {}) {
  return testEnv.authenticatedContext(uid, token).firestore(DB_ID);
}

async function seedBusiness({ ownerUid = "owner-1", bizId = BIZ_ID, members = [], devices = [] } = {}) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore(DB_ID);
    await setDoc(doc(db, `businesses/${bizId}`), {
      ownerUid,
      name: "Chitipa General Store",
      currencyCode: "MWK",
      defaultCountryCode: "MW",
      taxSystem: "VAT",
      createdAt: new Date("2026-01-01T00:00:00Z"),
      updatedAt: new Date("2026-01-01T00:00:00Z"),
    });
    await setDoc(doc(db, `businesses/${bizId}/members/${ownerUid}`), {
      userId: ownerUid,
      email: "owner@example.com",
      displayName: "Owner",
      role: "OWNER",
      branchIds: ["hq"],
      status: "ACTIVE",
      invitedBy: ownerUid,
      createdAt: new Date("2026-01-01T00:00:00Z"),
      updatedAt: new Date("2026-01-01T00:00:00Z"),
    });
    await setDoc(doc(db, `businesses/${bizId}/devices/dev-owner`), {
      deviceId: "dev-owner",
      userId: ownerUid,
      userEmail: "owner@example.com",
      deviceName: "Owner Phone",
      platform: "Android",
      appVersion: "1.0",
      role: "OWNER",
      status: "ACTIVE",
      lastSeenAt: new Date("2026-01-01T00:00:00Z"),
      createdAt: new Date("2026-01-01T00:00:00Z"),
      updatedAt: new Date("2026-01-01T00:00:00Z"),
    });
    for (const m of members) {
      await setDoc(doc(db, `businesses/${bizId}/members/${m.uid}`), {
        userId: m.uid,
        email: `${m.uid}@example.com`,
        displayName: m.uid,
        role: m.role,
        branchIds: ["hq"],
        status: m.status || "ACTIVE",
        invitedBy: ownerUid,
        createdAt: new Date("2026-01-01T00:00:00Z"),
        updatedAt: new Date("2026-01-01T00:00:00Z"),
      });
    }
    for (const d of devices) {
      await setDoc(doc(db, `businesses/${bizId}/devices/${d.id}`), {
        deviceId: d.id,
        userId: d.uid,
        userEmail: `${d.uid}@example.com`,
        deviceName: d.id,
        platform: "Android",
        appVersion: "1.0",
        role: d.role,
        status: d.status || "ACTIVE",
        lastSeenAt: new Date("2026-01-01T00:00:00Z"),
        createdAt: new Date("2026-01-01T00:00:00Z"),
        updatedAt: new Date("2026-01-01T00:00:00Z"),
      });
    }
  });
}

test("unauthenticated users are denied all access", async () => {
  await seedBusiness();
  const unauth = testEnv.unauthenticatedContext().firestore(DB_ID);
  await assertFails(getDoc(doc(unauth, `businesses/${BIZ_ID}`)));
  await assertFails(getDocs(collection(unauth, `businesses/${BIZ_ID}/products`)));
  await assertFails(setDoc(doc(unauth, `businesses/x`), { ownerUid: "x" }));
});

test("owner can atomically bootstrap business, owner membership, branch, and device", async () => {
  const db = ctxDb("owner-new", { email: "newowner@example.com", email_verified: true });
  const batch = writeBatch(db);
  batch.set(doc(db, `businesses/${BIZ_ID}`), {
    ownerUid: "owner-new",
    name: "Lilongwe Mart",
    currencyCode: "MWK",
    defaultCountryCode: "MW",
    taxSystem: "VAT",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  batch.set(doc(db, `businesses/${BIZ_ID}/members/owner-new`), {
    userId: "owner-new",
    email: "newowner@example.com",
    displayName: "New Owner",
    role: "OWNER",
    branchIds: ["hq"],
    status: "ACTIVE",
    invitedBy: "owner-new",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  batch.set(doc(db, `user_memberships/owner-new/businesses/${BIZ_ID}`), {
    businessId: BIZ_ID,
    businessName: "Lilongwe Mart",
    role: "OWNER",
    status: "ACTIVE",
    branchIds: ["hq"],
    joinedAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  batch.set(doc(db, `businesses/${BIZ_ID}/branches/hq`), {
    businessId: BIZ_ID,
    name: "Head Office",
    countryCode: "MW",
    countryName: "Malawi",
    currencyCode: "MWK",
    taxSystem: "VAT",
    active: true,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  batch.set(doc(db, `businesses/${BIZ_ID}/devices/dev-1`), {
    deviceId: "dev-1",
    userId: "owner-new",
    userEmail: "newowner@example.com",
    deviceName: "Pixel 8",
    platform: "Android",
    appVersion: "1.0",
    role: "OWNER",
    status: "ACTIVE",
    lastSeenAt: serverTimestamp(),
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await assertSucceeds(batch.commit());
});

test("cross-tenant isolation denies reading another business", async () => {
  await seedBusiness({ ownerUid: "owner-1", bizId: BIZ_ID });
  await seedBusiness({ ownerUid: "owner-2", bizId: OTHER_BIZ });
  const db1 = ctxDb("owner-1", { email: "owner@example.com", email_verified: true });
  await assertFails(getDoc(doc(db1, `businesses/${OTHER_BIZ}`)));
  await assertFails(getDocs(collection(db1, `businesses/${OTHER_BIZ}/sales`)));
});

test("verified-email invitee can accept invite; unverified or wrong email cannot", async () => {
  await seedBusiness();
  const ownerDb = ctxDb("owner-1", { email: "owner@example.com", email_verified: true });
  await assertSucceeds(
    setDoc(doc(ownerDb, `pending_invites/CODE123`), {
      businessId: BIZ_ID,
      businessName: "Chitipa General Store",
      email: "cashier@example.com",
      role: "CASHIER",
      branchIds: ["hq"],
      status: "PENDING",
      createdBy: "owner-1",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Unverified email rejected
  const unverified = ctxDb("u-cashier", { email: "cashier@example.com", email_verified: false });
  await assertFails(getDoc(doc(unverified, `pending_invites/CODE123`)));

  // Wrong verified email rejected
  const wrongUser = ctxDb("u-other", { email: "attacker@example.com", email_verified: true });
  await assertFails(getDoc(doc(wrongUser, `pending_invites/CODE123`)));

  // Legitimate verified invitee succeeds
  const cashier = ctxDb("u-cashier", { email: "cashier@example.com", email_verified: true });
  await assertSucceeds(getDoc(doc(cashier, `pending_invites/CODE123`)));
  await assertSucceeds(
    setDoc(doc(cashier, `businesses/${BIZ_ID}/members/u-cashier`), {
      userId: "u-cashier",
      email: "cashier@example.com",
      displayName: "Grace",
      role: "CASHIER",
      branchIds: ["hq"],
      status: "ACTIVE",
      invitedBy: "owner-1",
      inviteCode: "CODE123",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  // Cannot self-escalate to OWNER using CASHIER invite
  await assertFails(
    setDoc(doc(cashier, `businesses/${BIZ_ID}/members/u-cashier-2`), {
      userId: "u-cashier-2",
      email: "cashier@example.com",
      displayName: "Grace",
      role: "OWNER",
      branchIds: ["hq"],
      status: "ACTIVE",
      invitedBy: "owner-1",
      inviteCode: "CODE123",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
});

test("role permission matrix: CASHIER, STOCK_CONTROLLER, ACCOUNTANT, VIEWER", async () => {
  await seedBusiness({
    members: [
      { uid: "m-cashier", role: "CASHIER" },
      { uid: "m-stock", role: "STOCK_CONTROLLER" },
      { uid: "m-acct", role: "ACCOUNTANT" },
      { uid: "m-viewer", role: "VIEWER" },
      { uid: "m-revoked", role: "CASHIER", status: "REVOKED" },
    ],
    devices: [
      { id: "dev-cashier", uid: "m-cashier", role: "CASHIER" },
      { id: "dev-stock", uid: "m-stock", role: "STOCK_CONTROLLER" },
      { id: "dev-acct", uid: "m-acct", role: "ACCOUNTANT" },
      { id: "dev-viewer", uid: "m-viewer", role: "VIEWER" },
      { id: "dev-revoked-user", uid: "m-revoked", role: "CASHIER" },
    ],
  });

  const cashierDb = ctxDb("m-cashier");
  const stockDb = ctxDb("m-stock");
  const acctDb = ctxDb("m-acct");
  const viewerDb = ctxDb("m-viewer");
  const revokedDb = ctxDb("m-revoked");

  // Stock controller can create product; cashier cannot create product
  const prod = (uid, deviceId) => ({
    businessId: BIZ_ID,
    branchId: "hq",
    name: "Sugar 1kg",
    sku: "SUG1",
    category: "Groceries",
    buyingPrice: 1200,
    sellingPrice: 1500,
    quantity: 20,
    lowStockThreshold: 5,
    unit: "kg",
    notes: "",
    taxRatePercent: 0,
    localId: 1,
    deviceId,
    updatedByUid: uid,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await assertSucceeds(setDoc(doc(stockDb, `businesses/${BIZ_ID}/products/p1`), prod("m-stock", "dev-stock")));
  await assertFails(setDoc(doc(cashierDb, `businesses/${BIZ_ID}/products/p2`), prod("m-cashier", "dev-cashier")));

  // Cashier can decrement product quantity ONLY, not edit price
  await assertSucceeds(
    updateDoc(doc(cashierDb, `businesses/${BIZ_ID}/products/p1`), {
      quantity: 19,
      deviceId: "dev-cashier",
      updatedByUid: "m-cashier",
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    updateDoc(doc(cashierDb, `businesses/${BIZ_ID}/products/p1`), {
      sellingPrice: 1,
      deviceId: "dev-cashier",
      updatedByUid: "m-cashier",
      updatedAt: serverTimestamp(),
    })
  );

  // Cashier can create immutable sale; stock controller & viewer cannot
  const sale = (uid, deviceId, key) => ({
    businessId: BIZ_ID,
    branchId: "hq",
    receiptNumber: "BM-2026-0001",
    subtotal: 1500,
    discountAmount: 0,
    totalAmount: 1500,
    totalCost: 1200,
    amountPaid: 2000,
    changeGiven: 500,
    balanceDue: 0,
    paymentMethod: "CASH",
    cashierUid: uid,
    countryCode: "MW",
    currencyCode: "MWK",
    idempotencyKey: key,
    deviceId,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await assertSucceeds(setDoc(doc(cashierDb, `businesses/${BIZ_ID}/sales/idem-1`), sale("m-cashier", "dev-cashier", "idem-1")));
  await assertFails(setDoc(doc(stockDb, `businesses/${BIZ_ID}/sales/idem-2`), sale("m-stock", "dev-stock", "idem-2")));
  await assertFails(setDoc(doc(viewerDb, `businesses/${BIZ_ID}/sales/idem-3`), sale("m-viewer", "dev-viewer", "idem-3")));

  // Sales are immutable (even owner cannot rewrite)
  const ownerDb = ctxDb("owner-1");
  await assertFails(updateDoc(doc(ownerDb, `businesses/${BIZ_ID}/sales/idem-1`), { totalAmount: 0 }));
  await assertFails(deleteDoc(doc(ownerDb, `businesses/${BIZ_ID}/sales/idem-1`)));

  // Accountant can record expense; cashier & viewer cannot read/write expenses
  const exp = (uid, deviceId) => ({
    businessId: BIZ_ID,
    branchId: "hq",
    category: "Rent",
    description: "Monthly shop rent",
    amount: 50000,
    paymentMethod: "CASH",
    deviceId,
    recordedByUid: uid,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await assertSucceeds(setDoc(doc(acctDb, `businesses/${BIZ_ID}/expenses/e1`), exp("m-acct", "dev-acct")));
  await assertFails(setDoc(doc(cashierDb, `businesses/${BIZ_ID}/expenses/e2`), exp("m-cashier", "dev-cashier")));
  await assertFails(getDocs(collection(cashierDb, `businesses/${BIZ_ID}/expenses`)));

  // Viewer can read expenses & sales, cannot write
  await assertSucceeds(getDocs(collection(viewerDb, `businesses/${BIZ_ID}/expenses`)));
  await assertFails(setDoc(doc(viewerDb, `businesses/${BIZ_ID}/expenses/e3`), exp("m-viewer", "dev-viewer")));

  // Revoked member is blocked immediately
  await assertFails(getDoc(doc(revokedDb, `businesses/${BIZ_ID}`)));
  await assertFails(setDoc(doc(revokedDb, `businesses/${BIZ_ID}/sales/idem-rev`), sale("m-revoked", "dev-revoked-user", "idem-rev")));
});

test("owner device revocation blocks future writes from revoked device", async () => {
  await seedBusiness({
    members: [{ uid: "m-cashier", role: "CASHIER" }],
    devices: [{ id: "dev-cashier", uid: "m-cashier", role: "CASHIER", status: "ACTIVE" }],
  });
  const ownerDb = ctxDb("owner-1");
  const cashierDb = ctxDb("m-cashier");

  // Owner revokes cashier device
  await assertSucceeds(
    updateDoc(doc(ownerDb, `businesses/${BIZ_ID}/devices/dev-cashier`), {
      status: "REVOKED",
      updatedAt: serverTimestamp(),
    })
  );

  // Revoked device cannot reactivate itself
  await assertFails(
    updateDoc(doc(cashierDb, `businesses/${BIZ_ID}/devices/dev-cashier`), {
      status: "ACTIVE",
      updatedAt: serverTimestamp(),
    })
  );

  // Revoked device cannot record a sale
  await assertFails(
    setDoc(doc(cashierDb, `businesses/${BIZ_ID}/sales/idem-blocked`), {
      businessId: BIZ_ID,
      branchId: "hq",
      receiptNumber: "BM-BLOCKED",
      totalAmount: 1000,
      totalCost: 800,
      paymentMethod: "CASH",
      cashierUid: "m-cashier",
      countryCode: "MW",
      currencyCode: "MWK",
      idempotencyKey: "idem-blocked",
      deviceId: "dev-cashier",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
});

test("audit logs are append-only", async () => {
  await seedBusiness();
  const ownerDb = ctxDb("owner-1");
  await assertSucceeds(
    setDoc(doc(ownerDb, `businesses/${BIZ_ID}/audit_logs/l1`), {
      businessId: BIZ_ID,
      actorUid: "owner-1",
      actorName: "Owner",
      action: "BRANCH_CREATE",
      summary: "Created Blantyre branch",
      createdAt: serverTimestamp(),
    })
  );
  await assertFails(updateDoc(doc(ownerDb, `businesses/${BIZ_ID}/audit_logs/l1`), { summary: "tampered" }));
  await assertFails(deleteDoc(doc(ownerDb, `businesses/${BIZ_ID}/audit_logs/l1`)));
});

test("branch-level permissions block cross-branch reads and writes", async () => {
  await seedBusiness({
    members: [{ uid: "m-hq-cashier", role: "CASHIER" }],
    devices: [{ id: "dev-hq", uid: "m-hq-cashier", role: "CASHIER" }],
  });
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore(DB_ID);
    await setDoc(doc(db, `businesses/${BIZ_ID}/products/p-other-branch`), {
      businessId: BIZ_ID,
      branchId: "br-blantyre",
      name: "Cooking Oil",
      sku: "OIL1",
      category: "Groceries",
      buyingPrice: 3000,
      sellingPrice: 3600,
      quantity: 10,
      lowStockThreshold: 2,
      unit: "L",
      notes: "",
      taxRatePercent: 0,
      localId: 2,
      deviceId: "dev-owner",
      updatedByUid: "owner-1",
      createdAt: new Date("2026-01-01T00:00:00Z"),
      updatedAt: new Date("2026-01-01T00:00:00Z"),
    });
  });

  const hqCashierDb = ctxDb("m-hq-cashier");
  // Cannot read another branch's stock
  await assertFails(getDoc(doc(hqCashierDb, `businesses/${BIZ_ID}/products/p-other-branch`)));
  // Cannot create a sale for another branch
  await assertFails(
    setDoc(doc(hqCashierDb, `businesses/${BIZ_ID}/sales/idem-wrong-br`), {
      businessId: BIZ_ID,
      branchId: "br-blantyre",
      receiptNumber: "BM-WRONG-BR",
      totalAmount: 3600,
      totalCost: 3000,
      paymentMethod: "CASH",
      cashierUid: "m-hq-cashier",
      countryCode: "MW",
      currencyCode: "MWK",
      idempotencyKey: "idem-wrong-br",
      deviceId: "dev-hq",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  // Owner can still read across all branches
  const ownerDb = ctxDb("owner-1");
  await assertSucceeds(getDoc(doc(ownerDb, `businesses/${BIZ_ID}/products/p-other-branch`)));
});

test("employees cannot spoof OWNER role when registering a device", async () => {
  await seedBusiness({
    members: [{ uid: "m-cashier", role: "CASHIER" }],
  });
  const cashierDb = ctxDb("m-cashier");
  await assertFails(
    setDoc(doc(cashierDb, `businesses/${BIZ_ID}/devices/dev-spoof`), {
      deviceId: "dev-spoof",
      userId: "m-cashier",
      userEmail: "m-cashier@example.com",
      deviceName: "Spoof Phone",
      platform: "Android",
      appVersion: "1.0",
      role: "OWNER",
      status: "ACTIVE",
      lastSeenAt: serverTimestamp(),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    setDoc(doc(cashierDb, `businesses/${BIZ_ID}/devices/dev-real`), {
      deviceId: "dev-real",
      userId: "m-cashier",
      userEmail: "m-cashier@example.com",
      deviceName: "Real Phone",
      platform: "Android",
      appVersion: "1.0",
      role: "CASHIER",
      status: "ACTIVE",
      lastSeenAt: serverTimestamp(),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
});

test("cashier cannot increase product quantity", async () => {
  await seedBusiness({
    members: [
      { uid: "m-stock", role: "STOCK_CONTROLLER" },
      { uid: "m-cashier", role: "CASHIER" },
    ],
    devices: [
      { id: "dev-stock", uid: "m-stock", role: "STOCK_CONTROLLER" },
      { id: "dev-cashier", uid: "m-cashier", role: "CASHIER" },
    ],
  });
  const stockDb = ctxDb("m-stock");
  const cashierDb = ctxDb("m-cashier");
  await assertSucceeds(
    setDoc(doc(stockDb, `businesses/${BIZ_ID}/products/p-dec`), {
      businessId: BIZ_ID,
      branchId: "hq",
      name: "Salt",
      sku: "SLT1",
      category: "Groceries",
      buyingPrice: 300,
      sellingPrice: 500,
      quantity: 10,
      lowStockThreshold: 2,
      unit: "pcs",
      notes: "",
      taxRatePercent: 0,
      localId: 5,
      deviceId: "dev-stock",
      updatedByUid: "m-stock",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    updateDoc(doc(cashierDb, `businesses/${BIZ_ID}/products/p-dec`), {
      quantity: 50,
      deviceId: "dev-cashier",
      updatedByUid: "m-cashier",
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    updateDoc(doc(cashierDb, `businesses/${BIZ_ID}/products/p-dec`), {
      quantity: 9,
      deviceId: "dev-cashier",
      updatedByUid: "m-cashier",
      updatedAt: serverTimestamp(),
    })
  );
});
