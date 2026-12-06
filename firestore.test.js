const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const STUDENT_UID = "student_ali_01";
const OTHER_STUDENT_UID = "student_sana_02";
const DRIVER_UID = "driver_tariq_01";
const ADMIN_UID = "admin_uajk_01";
const ADMIN_EMAIL = "faizanshabbir.codes@gmail.com";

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

test("Unauthenticated users cannot read or write any UniRide collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("routes").where("active", "==", true).get());
  await assertFails(unauthDb.collection("buses").get());
  await assertFails(unauthDb.collection("users").doc(STUDENT_UID).get());
  await assertFails(
    unauthDb.collection("waiting_list_entries").doc(`${STUDENT_UID}_r1_s1`).set({
      studentId: STUDENT_UID,
    })
  );
});

test("Student registration enforces role=student and blocks self-escalation to driver or admin", async () => {
  const now = new Date(Date.now() - 1000);
  const studentDb = testEnv.authenticatedContext(STUDENT_UID, {
    email: "ali@student.uajk.edu.pk",
    email_verified: true,
  }).firestore();

  // Valid student registration succeeds
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      fullName: "Ali Raza",
      identifier: "2022-SE-014",
      email: "ali@student.uajk.edu.pk",
      role: "student",
      accountStatus: "active",
      section: "Boys",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student cannot update their own role to admin or driver
  await assertFails(
    studentDb.collection("users").doc(STUDENT_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Another user cannot self-register as admin or driver without a role_grant
  const rogueDb = testEnv.authenticatedContext("rogue_uid", {
    email: "rogue@gmail.com",
    email_verified: true,
  }).firestore();
  await assertFails(
    rogueDb.collection("users").doc("rogue_uid").set({
      userId: "rogue_uid",
      fullName: "Rogue",
      identifier: "ADM-999",
      email: "rogue@gmail.com",
      role: "admin",
      accountStatus: "active",
      section: "All",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Admin can manage routes, buses, trips, and helplines; students can only query active items", async () => {
  const now = new Date(Date.now() - 5000);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    adminDb.collection("routes").doc("route_chehla").set({
      routeName: "Chehla Campus - King Abdullah Campus",
      routeCode: "R-01",
      section: "Boys",
      active: true,
      orderedStopIds: ["stop_1", "stop_2"],
      estimatedDurationMinutes: 35,
      distanceKm: 12.5,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("buses").doc("bus_01").set({
      busCode: "UAJK-B01",
      registrationNumber: "AJK-4021",
      capacity: 40,
      availableSeats: 40,
      section: "Boys",
      assignedRouteId: "route_chehla",
      assignedDriverId: DRIVER_UID,
      assignedDriverName: "Tariq Mehmood",
      status: "on_time",
      createdAt: now,
      updatedAt: now,
    })
  );

  const studentDb = testEnv.authenticatedContext(STUDENT_UID, {
    email: "ali@student.uajk.edu.pk",
    email_verified: true,
  }).firestore();

  // Student filtered active route query succeeds
  await assertSucceeds(
    studentDb.collection("routes").where("active", "==", true).get()
  );

  // Student unfiltered route query (might include inactive routes) fails
  await assertFails(studentDb.collection("routes").get());

  // Student cannot modify bus seats
  await assertFails(
    studentDb.collection("buses").doc("bus_01").update({
      availableSeats: 10,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Assigned driver can transition trip Scheduled -> Active -> Completed and share GPS; terminal state locked", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(DRIVER_UID).set({
      userId: DRIVER_UID,
      fullName: "Tariq Mehmood",
      identifier: "DRV-101",
      email: "tariq@uajk.edu.pk",
      role: "driver",
      accountStatus: "active",
      section: "Boys",
      assignedBusId: "bus_01",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("routes").doc("route_01").set({
      routeName: "City Campus Express",
      routeCode: "R-02",
      section: "Boys",
      active: true,
      orderedStopIds: ["stop_1"],
      estimatedDurationMinutes: 25,
      distanceKm: 8.4,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("buses").doc("bus_01").set({
      busCode: "UAJK-B01",
      registrationNumber: "AJK-4021",
      capacity: 40,
      availableSeats: 40,
      section: "Boys",
      assignedRouteId: "route_01",
      assignedDriverId: DRIVER_UID,
      assignedDriverName: "Tariq Mehmood",
      status: "on_time",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("trips").doc("trip_01").set({
      busId: "bus_01",
      busCode: "UAJK-B01",
      registrationNumber: "AJK-4021",
      driverId: DRIVER_UID,
      driverName: "Tariq Mehmood",
      routeId: "route_01",
      routeName: "City Campus Express",
      section: "Boys",
      scheduledDeparture: "08:00 AM",
      tripDate: "2026-12-06",
      tripStatus: "scheduled",
      delayMinutes: 0,
      totalSeats: 40,
      availableSeats: 40,
      createdAt: now,
      updatedAt: now,
    });
  });

  const driverDb = testEnv.authenticatedContext(DRIVER_UID, {
    email: "tariq@uajk.edu.pk",
    email_verified: true,
  }).firestore();

  // Cannot skip directly from scheduled -> completed
  await assertFails(
    driverDb.collection("trips").doc("trip_01").update({
      tripStatus: "completed",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Start trip: scheduled -> active
  await assertSucceeds(
    driverDb.collection("trips").doc("trip_01").update({
      tripStatus: "active",
      actualDeparture: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Active trip GPS location update succeeds
  await assertSucceeds(
    driverDb.collection("location_updates").doc("loc_1").set({
      tripId: "trip_01",
      busId: "bus_01",
      driverId: DRIVER_UID,
      latitude: 34.3701,
      longitude: 73.4712,
      accuracy: 8.5,
      speedKmh: 32.0,
      timestamp: new Date(Date.now() - 1000),
    })
  );

  // Update available seats within capacity
  await assertSucceeds(
    driverDb.collection("buses").doc("bus_01").update({
      availableSeats: 12,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject negative or over-capacity seats
  await assertFails(
    driverDb.collection("buses").doc("bus_01").update({
      availableSeats: 45,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // End trip: active -> completed
  await assertSucceeds(
    driverDb.collection("trips").doc("trip_01").update({
      tripStatus: "completed",
      actualArrival: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state completed cannot be reopened by driver
  await assertFails(
    driverDb.collection("trips").doc("trip_01").update({
      tripStatus: "active",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Waiting list & chat logs enforce per-student ownership and duplicate prevention", async () => {
  const now = new Date(Date.now() - 5000);
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_STUDENT_UID).firestore();

  const entryId = `${STUDENT_UID}_route_01_stop_01`;
  await assertSucceeds(
    studentDb.collection("waiting_list_entries").doc(entryId).set({
      studentId: STUDENT_UID,
      studentName: "Ali Raza",
      studentRollNumber: "2022-SE-014",
      routeId: "route_01",
      routeName: "Chehla Express",
      stopId: "stop_01",
      stopName: "CMH Chowk",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Other student cannot read or modify Ali's waiting list entry
  await assertFails(otherDb.collection("waiting_list_entries").doc(entryId).get());
  await assertFails(
    otherDb.collection("waiting_list_entries").where("studentId", "==", STUDENT_UID).get()
  );

  // Filtered own waiting list query succeeds
  await assertSucceeds(
    studentDb.collection("waiting_list_entries").where("studentId", "==", STUDENT_UID).get()
  );

  // Chat log ownership
  await assertSucceeds(
    studentDb.collection("chat_logs").doc("chat_1").set({
      userId: STUDENT_UID,
      question: "Where is my bus?",
      answer: "Bus UAJK-B01 is near CMH Chowk.",
      routeContextId: "route_01",
      createdAt: now,
    })
  );
  await assertFails(otherDb.collection("chat_logs").doc("chat_1").get());
});
