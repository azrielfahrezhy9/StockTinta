const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_001";
const ADMIN_AUTH_CLAIMS = {
  email: "azrielfahrezhy965@gmail.com",
  email_verified: true,
};
const ALICE_UID = "alice_uid_123";
const ALICE_CLAIMS = {
  email: "alice@example.com",
  email_verified: true,
};
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validInkPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    brand: "Epson",
    printerModel: "Epson L3210",
    inkCode: "003",
    colorType: "BLACK",
    inkType: "PIGMENT",
    division: "Office LIXIL",
    barcodeSku: "EPS-003-K",
    rackLocation: "Gudang Utama - Rak B2",
    unitPriceIdr: 0,
    stockBottles: 3,
    currentLevelPercent: 80,
    capacityMl: 65,
    yieldPagesPerUnit: 4500,
    lowStockThreshold: 1,
    sheetRowId: 4,
    extraSummary: "Status: Aktif",
    notes: "Rak B2",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validLogPayload(uid, inkId, overrides = {}) {
  return {
    userId: uid,
    inkId,
    inkLabel: "Epson 003 • Hitam",
    actionType: "PRINT",
    pagesCount: 120,
    coveragePercent: 15,
    deltaBottles: 0,
    deltaPercent: -8,
    reason: "Cetak laporan divisi",
    actorName: "Staf LIXIL",
    actorRole: "STAFF",
    createdAt: new Date(Date.now() - 1000),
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

test("Unauthenticated user: cannot read or write inks, print_logs, or workspace_members", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("inks").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("inks").doc("ink_1").set(validInkPayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("print_logs").get());
  await assertFails(unauthDb.collection("workspace_members").get());
});

test("Owner (Staff): can list, create, and update stock/rack/SKU, but cannot set unitPriceIdr or delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_CLAIMS).firestore();
  const inkRef = aliceDb.collection("users").doc(ALICE_UID).collection("inks").doc("ink_black");

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("inks").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("print_logs").get());

  // Staff cannot create with non-zero unitPriceIdr
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("inks").doc("ink_price").set(
      validInkPayload(ALICE_UID, { unitPriceIdr: 95000 })
    )
  );

  // Staff create with unitPriceIdr == 0 succeeds
  await assertSucceeds(inkRef.set(validInkPayload(ALICE_UID)));

  // Quick stock adjust / Stock Opname update
  await assertSucceeds(
    inkRef.update({
      stockBottles: 5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Print deduction / tank calibration
  await assertSucceeds(
    inkRef.update({
      stockBottles: 4,
      currentLevelPercent: 100,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Staff edit without touching unitPriceIdr succeeds
  await assertSucceeds(
    inkRef.update({
      brand: "Epson Original",
      printerModel: "Epson L3250",
      inkCode: "003-BK",
      colorType: "PHOTO_BLACK",
      inkType: "DYE",
      division: "Finance",
      barcodeSku: "EPS-003-PK",
      rackLocation: "Gudang Utama - Rak A1",
      photoBase64: "",
      stockBottles: 4,
      currentLevelPercent: 90,
      capacityMl: 70,
      yieldPagesPerUnit: 5000,
      lowStockThreshold: 2,
      sheetRowId: 5,
      extraSummary: "Lokasi: Lt 2",
      notes: "Gudang Utama",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Staff cannot edit unitPriceIdr
  await assertFails(
    inkRef.update({
      brand: "Epson Original",
      printerModel: "Epson L3250",
      inkCode: "003-BK",
      colorType: "PHOTO_BLACK",
      inkType: "DYE",
      division: "Finance",
      barcodeSku: "EPS-003-PK",
      rackLocation: "Gudang Utama - Rak A1",
      photoBase64: "",
      unitPriceIdr: 120000,
      stockBottles: 4,
      currentLevelPercent: 90,
      capacityMl: 70,
      yieldPagesPerUnit: 5000,
      lowStockThreshold: 2,
      sheetRowId: 5,
      extraSummary: "Lokasi: Lt 2",
      notes: "Gudang Utama",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Staff cannot delete ink
  await assertFails(inkRef.delete());
});

test("Bootstrapped Admin: can set/edit unitPriceIdr, delete inks/logs, and manage workspace_members", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, ADMIN_AUTH_CLAIMS).firestore();
  const inkRef = adminDb.collection("users").doc(ADMIN_UID).collection("inks").doc("ink_admin");

  await assertSucceeds(inkRef.set(validInkPayload(ADMIN_UID, { unitPriceIdr: 95000 })));
  await assertSucceeds(
    inkRef.update({
      brand: "Epson",
      printerModel: "Epson L3210",
      inkCode: "003",
      colorType: "BLACK",
      inkType: "PIGMENT",
      division: "Office LIXIL",
      barcodeSku: "EPS-003-K",
      rackLocation: "Gudang Utama - Rak B2",
      photoBase64: "",
      unitPriceIdr: 105000,
      stockBottles: 6,
      currentLevelPercent: 100,
      capacityMl: 65,
      yieldPagesPerUnit: 4500,
      lowStockThreshold: 1,
      sheetRowId: 4,
      extraSummary: "",
      notes: "Admin verified",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin can manage workspace_members
  const memberRef = adminDb.collection("workspace_members").doc(ALICE_UID);
  const now = new Date(Date.now() - 1000);
  await assertSucceeds(
    memberRef.set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      role: "STAFF",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(adminDb.collection("workspace_members").get());
  await assertSucceeds(memberRef.delete());

  // Admin can delete own ink
  await assertSucceeds(inkRef.delete());
});

test("Negative bounds: rejects @DocumentId 'id', ghost fields, invalid colorType, out-of-range numbers, and immutable tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_CLAIMS).firestore();
  const inksCol = aliceDb.collection("users").doc(ALICE_UID).collection("inks");

  await assertFails(inksCol.doc("ink_bad_id").set(validInkPayload(ALICE_UID, { id: "ink_bad_id" })));
  await assertFails(inksCol.doc("ink_ghost").set(validInkPayload(ALICE_UID, { isVerified: true })));
  await assertFails(inksCol.doc("ink_color").set(validInkPayload(ALICE_UID, { colorType: "GREEN" })));
  await assertFails(inksCol.doc("ink_pct").set(validInkPayload(ALICE_UID, { currentLevelPercent: 101 })));
  await assertFails(
    inksCol.doc("ink_future").set(validInkPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  const validRef = inksCol.doc("ink_immutable");
  await assertSucceeds(validRef.set(validInkPayload(ALICE_UID)));

  await assertFails(
    validRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    validRef.update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Cross-user isolation: Alice cannot read or write Bob's inks or logs", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(BOB_UID).collection("inks").doc("bob_ink").set(validInkPayload(BOB_UID));
    await db.collection("users").doc(BOB_UID).collection("print_logs").doc("bob_log").set(validLogPayload(BOB_UID, "bob_ink"));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_CLAIMS).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("inks").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("inks").doc("bob_ink").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("inks").doc("bob_ink").update({
      stockBottles: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("inks").doc("bob_ink").delete());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("print_logs").get());
});

test("Audit print_logs: supports DAMAGED/OPNAME, immutable against updates, only Admin can delete", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, ADMIN_AUTH_CLAIMS).firestore();
  const inkRef = adminDb.collection("users").doc(ADMIN_UID).collection("inks").doc("ink_cyan");
  const logCol = adminDb.collection("users").doc(ADMIN_UID).collection("print_logs");

  await assertFails(logCol.doc("log_orphan").set(validLogPayload(ADMIN_UID, "missing_ink")));
  await assertSucceeds(inkRef.set(validInkPayload(ADMIN_UID, { colorType: "CYAN" })));
  await assertSucceeds(
    logCol.doc("log_opname").set(
      validLogPayload(ADMIN_UID, "ink_cyan", {
        actionType: "OPNAME",
        deltaBottles: -1,
        reason: "Opname fisik 2 vs sistem 3",
        actorName: "Muhammad Azriel Fahrezhy",
        actorRole: "ADMIN",
      })
    )
  );
  await assertSucceeds(
    logCol.doc("log_damaged").set(
      validLogPayload(ADMIN_UID, "ink_cyan", {
        actionType: "DAMAGED",
        deltaBottles: -1,
        reason: "Botol bocor",
      })
    )
  );
  await assertSucceeds(logCol.orderBy("createdAt", "desc").limit(50).get());
  await assertFails(logCol.doc("log_opname").update({ pagesCount: 999 }));
  await assertSucceeds(logCol.doc("log_opname").delete());
});

test("Atomic batch: creating new ink + initial restock log in single writeBatch succeeds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_CLAIMS).firestore();
  const inkRef = aliceDb.collection("users").doc(ALICE_UID).collection("inks").doc("ink_batch_01");
  const logRef = aliceDb.collection("users").doc(ALICE_UID).collection("print_logs").doc("log_batch_01");

  const batch = aliceDb.batch();
  batch.set(inkRef, validInkPayload(ALICE_UID, { stockBottles: 3 }));
  batch.set(
    logRef,
    validLogPayload(ALICE_UID, "ink_batch_01", {
      actionType: "RESTOCK",
      pagesCount: 0,
      coveragePercent: 5,
      deltaBottles: 3,
      deltaPercent: 0,
      reason: "Input barang baru (Gudang Utama - Rak B2)",
    })
  );
  await assertSucceeds(batch.commit());
});

test("Multi-unit & Batch/FEFO fields: owner can save pack conversions, batchCode, and expiryDateMillis", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_CLAIMS).firestore();
  const inkRef = aliceDb.collection("users").doc(ALICE_UID).collection("inks").doc("ink_fefo_01");

  await assertSucceeds(
    inkRef.set(
      validInkPayload(ALICE_UID, {
        baseUnitName: "Botol",
        packUnitName: "Dus",
        unitsPerPack: 10,
        batchCode: "BATCH-2026-Q4",
        expiryDateMillis: Date.now() + 90 * 86400000,
        supplierId: "sup_epson_01",
      })
    )
  );

  // Reject out-of-range unitsPerPack
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("inks").doc("ink_bad_pack").set(
      validInkPayload(ALICE_UID, { unitsPerPack: 0 })
    )
  );
});

test("Approval workflow (stock_requests): Staff creates PENDING, only Admin can approve/reject", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_CLAIMS).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, ADMIN_AUTH_CLAIMS).firestore();
  const now = new Date(Date.now() - 1000);

  // Seed ink for Alice
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("inks").doc("ink_req_1").set(
      validInkPayload(ALICE_UID, { stockBottles: 5 })
    )
  );

  // Alice (Staff) can create PENDING request
  const aliceReqRef = aliceDb.collection("users").doc(ALICE_UID).collection("stock_requests").doc("req_1");
  await assertSucceeds(
    aliceReqRef.set({
      userId: ALICE_UID,
      inkId: "ink_req_1",
      inkLabel: "Epson 003 Hitam",
      requestedBottles: 2,
      reason: "Kebutuhan cetak Finance",
      requesterUid: ALICE_UID,
      requesterName: "Alice",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Staff cannot self-approve or create already-APPROVED request
  await assertFails(
    aliceReqRef.update({
      status: "APPROVED",
      reviewedByName: "Alice",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("stock_requests").doc("req_bypass").set({
      userId: ALICE_UID,
      inkId: "ink_req_1",
      inkLabel: "Epson 003 Hitam",
      requestedBottles: 1,
      requesterUid: ALICE_UID,
      requesterName: "Alice",
      status: "APPROVED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin can create & approve their own workspace request atomically with stock deduction
  const adminInkRef = adminDb.collection("users").doc(ADMIN_UID).collection("inks").doc("ink_admin_1");
  const adminReqRef = adminDb.collection("users").doc(ADMIN_UID).collection("stock_requests").doc("req_admin_1");
  await assertSucceeds(adminInkRef.set(validInkPayload(ADMIN_UID, { stockBottles: 6 })));
  await assertSucceeds(
    adminReqRef.set({
      userId: ADMIN_UID,
      inkId: "ink_admin_1",
      inkLabel: "Epson 003 Hitam",
      requestedBottles: 2,
      reason: "Pengeluaran Divisi HR",
      requesterUid: ADMIN_UID,
      requesterName: "Azriel Admin",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminReqRef.update({
      status: "APPROVED",
      reviewedByName: "Azriel Admin",
      reviewNote: "Disetujui kepala gudang",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Suppliers and Purchase Orders: owner CRUD and cross-user isolation enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_CLAIMS).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, ADMIN_AUTH_CLAIMS).firestore();
  const now = new Date(Date.now() - 1000);

  const supRef = aliceDb.collection("users").doc(ALICE_UID).collection("suppliers").doc("sup_1");
  await assertSucceeds(
    supRef.set({
      userId: ALICE_UID,
      name: "PT Epson Distributor Nusantara",
      contactPerson: "Budi",
      phone: "08123456789",
      leadTimeDays: 2,
      createdAt: now,
      updatedAt: now,
    })
  );

  const poRef = aliceDb.collection("users").doc(ALICE_UID).collection("purchase_orders").doc("po_1");
  await assertSucceeds(
    poRef.set({
      userId: ALICE_UID,
      poNumber: "PO-20261204-001",
      supplierId: "sup_1",
      supplierName: "PT Epson Distributor Nusantara",
      supplierPhone: "08123456789",
      status: "DRAFT",
      itemsJson: JSON.stringify([{ inkId: "ink1", inkLabel: "Epson 003", qtyBottles: 5, unitPriceIdr: 95000 }]),
      totalBottles: 5,
      totalEstimatedCostIdr: 475000,
      createdByName: "Alice",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cannot update PO status after creation if status invalid
  await assertFails(
    poRef.update({
      status: "INVALID_STATUS",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  await assertSucceeds(
    poRef.update({
      status: "RECEIVED",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Cross-user isolation on suppliers & POs
  await assertFails(adminDb.collection("users").doc(ALICE_UID).collection("suppliers").get());
  await assertFails(adminDb.collection("users").doc(ALICE_UID).collection("purchase_orders").get());
});

test("Section E: warehouses, stock_transfers, serial numbers, loans, bundles, bad_stock, recycle_bin, shift_profiles, RESTORE log", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_CLAIMS).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, ADMIN_AUTH_CLAIMS).firestore();
  const now = new Date(Date.now() - 1000);

  // 1. Multi-warehouse + Serial numbers on InkCartridge + Transfer
  const whRef = aliceDb.collection("users").doc(ALICE_UID).collection("warehouses").doc("wh_cabang");
  await assertSucceeds(
    whRef.set({
      userId: ALICE_UID,
      name: "Gudang Cabang",
      code: "WH-CBG",
      address: "Lt 2 Barat",
      defaultLocation: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  const srcInkRef = aliceDb.collection("users").doc(ALICE_UID).collection("inks").doc("ink_sn_src");
  const dstInkRef = aliceDb.collection("users").doc(ALICE_UID).collection("inks").doc("ink_sn_dst");
  await assertSucceeds(
    srcInkRef.set(
      validInkPayload(ALICE_UID, {
        warehouseName: "Gudang Utama",
        serialNumbersJson: JSON.stringify(["SN-001", "SN-002", "SN-003"]),
        stockBottles: 3,
      })
    )
  );
  await assertSucceeds(
    dstInkRef.set(
      validInkPayload(ALICE_UID, {
        warehouseName: "Gudang Cabang",
        serialNumbersJson: JSON.stringify(["SN-001"]),
        stockBottles: 1,
      })
    )
  );
  await assertSucceeds(
    srcInkRef.update({
      stockBottles: 2,
      serialNumbersJson: JSON.stringify(["SN-002", "SN-003"]),
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("stock_transfers").doc("tr_1").set({
      userId: ALICE_UID,
      sourceInkId: "ink_sn_src",
      targetInkId: "ink_sn_dst",
      inkLabel: "Epson 003 (K)",
      fromWarehouse: "Gudang Utama",
      toWarehouse: "Gudang Cabang",
      qtyBottles: 1,
      serialNumbers: "SN-001",
      notes: "Distribusi cabang",
      actorName: "Alice",
      createdAt: now,
    })
  );

  // 2. Item Loans & Return
  const loanRef = aliceDb.collection("users").doc(ALICE_UID).collection("item_loans").doc("loan_1");
  await assertSucceeds(
    loanRef.set({
      userId: ALICE_UID,
      inkId: "ink_sn_src",
      inkLabel: "Epson 003 (K)",
      borrowerName: "Budi IT",
      borrowerDivision: "IT Support",
      qtyBottles: 1,
      serialNumbers: "SN-002",
      status: "BORROWED",
      dueDateMillis: Date.now() + 7 * 86400000,
      returnedAtMillis: 0,
      notes: "Event pameran",
      actorName: "Alice",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    loanRef.update({
      status: "RETURNED",
      returnedAtMillis: Date.now(),
      notes: "Kembali baik",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // 3. Bundles (Kitting)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bundles").doc("bundle_1").set({
      userId: ALICE_UID,
      name: "Paket L3210 CMYK",
      bundleSku: "KIT-003-CMYK",
      itemsJson: JSON.stringify([{ inkId: "ink_sn_src", inkLabel: "Epson 003", qtyBottles: 1 }]),
      notes: "Standar divisi",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 4. Bad Stock & Return
  const badRef = aliceDb.collection("users").doc(ALICE_UID).collection("bad_stock").doc("bad_1");
  await assertSucceeds(
    badRef.set({
      userId: ALICE_UID,
      inkId: "ink_sn_src",
      inkLabel: "Epson 003 (K)",
      supplierId: "sup_1",
      supplierName: "PT Epson Nusantara",
      qtyBottles: 1,
      conditionType: "DAMAGED",
      status: "QUARANTINE",
      reason: "Segel pecah",
      actorName: "Alice",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    badRef.update({
      status: "REPLACED",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // 5. Recycle Bin (Admin only create/delete) & RESTORE log without active ink
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("recycle_bin").doc("trash_staff").set({
      userId: ALICE_UID,
      originalInkId: "ink_sn_src",
      inkLabel: "Epson 003",
      inkSnapshotJson: JSON.stringify({ brand: "Epson", printerModel: "L3210", inkCode: "003" }),
      deletedByName: "Alice",
      deletedAtMillis: Date.now() - 1000,
      expiresAtMillis: Date.now() + 30 * 86400000,
      createdAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).collection("recycle_bin").doc("trash_admin").set({
      userId: ADMIN_UID,
      originalInkId: "ink_deleted_1",
      inkLabel: "Epson 003 (K)",
      inkSnapshotJson: JSON.stringify({ brand: "Epson", printerModel: "L3210", inkCode: "003" }),
      deletedByName: "Azriel Admin",
      deletedAtMillis: Date.now() - 1000,
      expiresAtMillis: Date.now() + 30 * 86400000,
      createdAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).collection("print_logs").doc("log_restore").set(
      validLogPayload(ADMIN_UID, "ink_deleted_1", {
        actionType: "RESTORE",
        deltaBottles: 0,
        reason: "Dipulihkan dari Recycle Bin",
      })
    )
  );

  // 6. Shift Profiles + Cross-user isolation
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).collection("shift_profiles").doc("shift_1").set({
      userId: ADMIN_UID,
      staffName: "Petugas Gudang Pagi",
      role: "STAFF",
      pinHash: "a1b2c3d4e5f67890",
      activeShift: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(aliceDb.collection("users").doc(ADMIN_UID).collection("shift_profiles").get());
  await assertFails(aliceDb.collection("users").doc(ADMIN_UID).collection("warehouses").get());
  await assertFails(aliceDb.collection("users").doc(ADMIN_UID).collection("item_loans").get());
});


