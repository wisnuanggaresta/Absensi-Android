const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const ADMIN_UID = "admin_uid_1";
const ADMIN_EMAIL = "smpnegeri3ponggok@gmail.com";
const WALI_UID = "wali_uid_1";
const WALI_EMAIL = "wali7a@smp.belajar.id";
const PERPUS_UID = "perpus_uid_1";
const PERPUS_EMAIL = "perpus@smp.belajar.id";
const SISWA_A_UID = "siswa_a_uid";
const SISWA_A_EMAIL = "siswa.a@smp.belajar.id";
const SISWA_B_UID = "siswa_b_uid";
const SISWA_B_EMAIL = "siswa.b@smp.belajar.id";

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

async function seedAccountsAndBindings() {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_config").doc("main").set({
      bootstrapAdminEmail: ADMIN_EMAIL,
      schoolName: "UPT SMPN 3 Ponggok",
      latitude: -8.0238,
      longitude: 112.1419,
      geofenceRadiusMeters: 150,
      checkInStart: "06:00",
      checkInEnd: "07:30",
      checkOutStart: "13:00",
      checkOutEnd: "16:00",
      dzuhurAttendanceEnabled: true,
      prayerRegion: "Kab. Blitar / Jawa Timur (WIB)",
      subuhTime: "04:15",
      dzuhurTime: "11:45",
      asharTime: "15:05",
      maghribTime: "17:50",
      isyaTime: "19:00",
      bangunPagiStart: "04:00",
      bangunPagiEnd: "06:00",
      tidurCepatStart: "20:30",
      tidurCepatEnd: "22:00",
      g7kaihTimeLockEnabled: true,
      g7kaihReminderEnabled: true,
      g7kaihMorningAlarmTime: "04:30",
      g7kaihNightAlarmTime: "21:00",
      healthyMenuOptions: ["Nasi + Sayur Bayam + Tempe"],
      createdAt: past,
      updatedAt: past,
    });

    await db.collection("accounts").doc("acc_wali_1").set({
      email: WALI_EMAIL,
      username: "wali7a",
      passwordHash: "hash",
      passwordSalt: "salt",
      fullName: "Ibu Sari",
      role: "WALI_KELAS",
      nisnOrNip: "198501012010",
      className: "7A",
      religion: "Islam",
      active: true,
      mustChangeCredentials: false,
      googleLinked: true,
      linkedUid: WALI_UID,
      faceEmbeddingCsv: "",
      faceSampleCount: 0,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("user_bindings").doc(WALI_UID).set({
      userId: WALI_UID,
      accountId: "acc_wali_1",
      email: WALI_EMAIL,
      role: "WALI_KELAS",
      className: "7A",
      active: true,
      createdAt: past,
      updatedAt: past,
    });

    await db.collection("accounts").doc("acc_perpus_1").set({
      email: PERPUS_EMAIL,
      username: "perpus",
      passwordHash: "hash",
      passwordSalt: "salt",
      fullName: "Pak Budi Perpus",
      role: "PERPUSTAKAAN",
      nisnOrNip: "198702022011",
      className: "",
      religion: "Islam",
      active: true,
      mustChangeCredentials: false,
      googleLinked: true,
      linkedUid: PERPUS_UID,
      faceEmbeddingCsv: "",
      faceSampleCount: 0,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("user_bindings").doc(PERPUS_UID).set({
      userId: PERPUS_UID,
      accountId: "acc_perpus_1",
      email: PERPUS_EMAIL,
      role: "PERPUSTAKAAN",
      className: "",
      active: true,
      createdAt: past,
      updatedAt: past,
    });

    await db.collection("accounts").doc("acc_siswa_a").set({
      email: SISWA_A_EMAIL,
      username: "siswaa",
      passwordHash: "hash",
      passwordSalt: "salt",
      fullName: "Andi Pratama",
      role: "SISWA",
      nisnOrNip: "0091234567",
      className: "7A",
      religion: "Islam",
      active: true,
      mustChangeCredentials: false,
      googleLinked: true,
      linkedUid: SISWA_A_UID,
      faceEmbeddingCsv: "",
      faceSampleCount: 0,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("user_bindings").doc(SISWA_A_UID).set({
      userId: SISWA_A_UID,
      accountId: "acc_siswa_a",
      email: SISWA_A_EMAIL,
      role: "SISWA",
      className: "7A",
      active: true,
      createdAt: past,
      updatedAt: past,
    });

    await db.collection("accounts").doc("acc_siswa_b").set({
      email: SISWA_B_EMAIL,
      username: "siswab",
      passwordHash: "hash",
      passwordSalt: "salt",
      fullName: "Budi Santoso",
      role: "SISWA",
      nisnOrNip: "0097654321",
      className: "7B",
      religion: "Kristen",
      active: true,
      mustChangeCredentials: false,
      googleLinked: true,
      linkedUid: SISWA_B_UID,
      faceEmbeddingCsv: "",
      faceSampleCount: 0,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("user_bindings").doc(SISWA_B_UID).set({
      userId: SISWA_B_UID,
      accountId: "acc_siswa_b",
      email: SISWA_B_EMAIL,
      role: "SISWA",
      className: "7B",
      active: true,
      createdAt: past,
      updatedAt: past,
    });
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  await seedAccountsAndBindings();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("school_config").doc("main").get());
  await assertFails(unauthDb.collection("accounts").where("email", "==", SISWA_A_EMAIL).get());
  await assertFails(unauthDb.collection("attendance").where("userId", "==", SISWA_A_UID).get());
  await assertFails(unauthDb.collection("g7kaih_logs").where("userId", "==", SISWA_A_UID).get());
});

test("Bootstrap admin can manage school_config and accounts, spoofed unverified email rejected", async () => {
  const past = new Date(Date.now() - 5000);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    adminDb.collection("school_config").doc("main").set({
      bootstrapAdminEmail: ADMIN_EMAIL,
      schoolName: "UPT SMPN 3 Ponggok",
      latitude: -8.0238,
      longitude: 112.1419,
      geofenceRadiusMeters: 150,
      driveBridgeUrl: "https://script.google.com/macros/s/AKfycbx123/exec",
      driveBridgeSecret: "smpn3-secret",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Oversized driveBridgeUrl (> 300 chars) must fail
  await assertFails(
    adminDb.collection("school_config").doc("main").update({
      driveBridgeUrl: "https://script.google.com/" + "a".repeat(290),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Spoofed email without email_verified must fail
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(
    spoofDb.collection("school_config").doc("main").update({
      schoolName: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Student can read only own account/logs, cannot escalate role or read peer logs", async () => {
  await seedAccountsAndBindings();
  const past = new Date(Date.now() - 5000);
  const siswaADb = testEnv.authenticatedContext(SISWA_A_UID, {
    email: SISWA_A_EMAIL,
    email_verified: true,
  }).firestore();

  // Can query own account by email
  await assertSucceeds(
    siswaADb.collection("accounts").where("email", "==", SISWA_A_EMAIL).get()
  );

  // Cannot query someone else's account or list all accounts
  await assertFails(
    siswaADb.collection("accounts").where("email", "==", SISWA_B_EMAIL).get()
  );
  await assertFails(siswaADb.collection("accounts").get());

  // Cannot self-escalate role in user_bindings
  await assertFails(
    siswaADb.collection("user_bindings").doc(SISWA_A_UID).set({
      userId: SISWA_A_UID,
      accountId: "acc_siswa_a",
      email: SISWA_A_EMAIL,
      role: "ADMIN",
      className: "7A",
      active: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Can create own G7KAIH log (without @DocumentId "id" field)
  await assertSucceeds(
    siswaADb.collection("g7kaih_logs").doc("2026-12-13_acc_siswa_a").set({
      userId: SISWA_A_UID,
      studentAccountId: "acc_siswa_a",
      studentName: "Andi Pratama",
      className: "7A",
      dateKey: "2026-12-13",
      bangunPagiDone: true,
      bangunPagiTime: "04:45",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cannot create G7KAIH log for another student
  await assertFails(
    siswaADb.collection("g7kaih_logs").doc("2026-12-13_acc_siswa_b").set({
      userId: SISWA_B_UID,
      studentAccountId: "acc_siswa_b",
      studentName: "Budi Santoso",
      className: "7B",
      dateKey: "2026-12-13",
      bangunPagiDone: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Can query own G7KAIH logs & attendance
  await assertSucceeds(
    siswaADb.collection("g7kaih_logs").where("userId", "==", SISWA_A_UID).get()
  );
  await assertFails(siswaADb.collection("g7kaih_logs").get());
});

test("Wali Kelas can record Dzuhur attendance and sync G7KAIH; Student cannot fake attendance", async () => {
  await seedAccountsAndBindings();
  const past = new Date(Date.now() - 5000);
  const waliDb = testEnv.authenticatedContext(WALI_UID, {
    email: WALI_EMAIL,
    email_verified: true,
  }).firestore();
  const siswaADb = testEnv.authenticatedContext(SISWA_A_UID, {
    email: SISWA_A_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    waliDb.collection("attendance").doc("2026-12-13_acc_siswa_a").set({
      userId: SISWA_A_UID,
      studentAccountId: "acc_siswa_a",
      studentName: "Andi Pratama",
      studentNisn: "0091234567",
      className: "7A",
      dateKey: "2026-12-13",
      dzuhurTime: "11:50",
      dzuhurMethod: "WALI_KELAS_FACE_CAMERA",
      dzuhurRecordedBy: "Ibu Sari",
      status: "HADIR",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Student cannot write attendance directly
  await assertFails(
    siswaADb.collection("attendance").doc("2026-12-13_acc_siswa_a_self").set({
      userId: SISWA_A_UID,
      studentAccountId: "acc_siswa_a",
      studentName: "Andi Pratama",
      className: "7A",
      dateKey: "2026-12-13",
      status: "HADIR",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Perpustakaan manages books/loans/visits; Student requests loan & reads books", async () => {
  await seedAccountsAndBindings();
  const past = new Date(Date.now() - 5000);
  const perpusDb = testEnv.authenticatedContext(PERPUS_UID, {
    email: PERPUS_EMAIL,
    email_verified: true,
  }).firestore();
  const siswaADb = testEnv.authenticatedContext(SISWA_A_UID, {
    email: SISWA_A_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    perpusDb.collection("library_books").doc("book_1").set({
      bookCode: "BK-001",
      title: "IPA Terpadu Kelas 7",
      publisher: "Erlangga",
      category: "Sains",
      totalStock: 10,
      availableStock: 10,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(siswaADb.collection("library_books").get());
  await assertFails(
    siswaADb.collection("library_books").doc("book_2").set({
      bookCode: "BK-002",
      title: "Fake",
      publisher: "X",
      totalStock: 1,
      availableStock: 1,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    siswaADb.collection("library_loans").doc("loan_1").set({
      userId: SISWA_A_UID,
      bookId: "book_1",
      bookCode: "BK-001",
      bookTitle: "IPA Terpadu Kelas 7",
      studentAccountId: "acc_siswa_a",
      studentName: "Andi Pratama",
      studentNisn: "0091234567",
      className: "7A",
      status: "REQUESTED",
      borrowDateKey: "2026-12-13",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Perpus approves loan
  await assertSucceeds(
    perpusDb.collection("library_loans").doc("loan_1").update({
      status: "BORROWED",
      handledBy: "Pak Budi Perpus",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future tampered timestamp
  await assertFails(
    perpusDb.collection("library_visits").doc("visit_1").set({
      userId: SISWA_A_UID,
      studentAccountId: "acc_siswa_a",
      studentName: "Andi Pratama",
      dateKey: "2026-12-13",
      visitTime: "10:15",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
