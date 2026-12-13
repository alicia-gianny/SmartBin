const admin = require("../functions/node_modules/firebase-admin");

const PROJECT_ID = "smartbin-44cda";
const APPLY_CHANGES = process.argv.includes("--apply");

admin.initializeApp({
  credential: admin.credential.applicationDefault(),
  projectId: PROJECT_ID,
});

const db = admin.firestore();

async function removeAssignments() {
  const snapshot = await db.collection("containers").get();

  const containers = snapshot.docs.filter((doc) => {
    const data = doc.data();

    return data.isSimulation === true
      && /^(PAP|PKG|GLS|BIO|RES)-LIN-00[1-5]$/.test(doc.id)
      && Object.prototype.hasOwnProperty.call(
        data, "assignedDriverId"
      );
  });

  console.table(
    containers.map((doc) => ({
      id: doc.id,
      assignedDriverId: doc.data().assignedDriverId,
    }))
  );

  console.log(`Containers found: ${containers.length}`);

  if (!APPLY_CHANGES) {
    console.log("Preview mode. No documents were updated.");
    return;
  }

  if (containers.length === 0) {
    console.log("No assignments to remove.");
    return;
  }

  const batch = db.batch();

  containers.forEach((doc) => {
    batch.update(doc.ref, {
      assignedDriverId: admin.firestore.FieldValue.delete(),
    });
  });

  await batch.commit();

  console.log(
    `Assignment field removed from ${containers.length} containers.`
  );
}

removeAssignments()
  .catch((error) => {
    console.error("Error removing assignments:", error);
    process.exitCode = 1;
  })
  .finally(async () => {
    await admin.app().delete();
  });