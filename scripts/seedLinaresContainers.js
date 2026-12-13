const admin = require("../functions/node_modules/firebase-admin");

const PROJECT_ID = "smartbin-44cda";
const APPLY_CHANGES = process.argv.includes("--apply");

admin.initializeApp({
  credential: admin.credential.applicationDefault(),
  projectId: PROJECT_ID,
});

const db = admin.firestore();

const WASTE_TYPES = [
  { type: "PAPER_CARTON", prefix: "PAP" },
  { type: "LIGHT_PACKAGING", prefix: "PKG" },
  { type: "GLASS", prefix: "GLS" },
  { type: "BIOWASTE", prefix: "BIO" },
  { type: "RESIDUAL", prefix: "RES" },
];

const COLLECTION_POINTS = [
  {
    id: "001",
    address: "Av. de Andalucía, Linares, Jaén",
    latitude: 38.0924698,
    longitude: -3.6426088,
  },
  {
    id: "002",
    address: "Monumento al Minero, Linares, Jaén",
    latitude: 38.0928333,
    longitude: -3.6397778,
  },
  {
    id: "003",
    address: "Zona de Andrés Segovia, Linares, Jaén",
    latitude: 38.0974722,
    longitude: -3.6387778,
  },
  {
    id: "004",
    address: "Calle Jaén, Linares, Jaén",
    latitude: 38.0903056,
    longitude: -3.6391111,
  },
  {
    id: "005",
    address: "Zona de Canalejas, Linares, Jaén",
    latitude: 38.0955000,
    longitude: -3.6348056,
  },
];

const INITIAL_FILL_LEVELS = {
  PAPER_CARTON: [85, 72, 48, 35, 15],
  LIGHT_PACKAGING: [45, 90, 20, 68, 55],
  GLASS: [15, 42, 88, 75, 38],
  BIOWASTE: [92, 55, 70, 18, 45],
  RESIDUAL: [65, 82, 35, 50, 25],
};

function buildContainers() {
  const containers = [];

  WASTE_TYPES.forEach((waste) => {
    COLLECTION_POINTS.forEach((point, index) => {
      const containerCode =
        `${waste.prefix}-LIN-${point.id}`;

      const fillLevel =
        INITIAL_FILL_LEVELS[waste.type][index];

      containers.push({
        containerCode: containerCode,
        wasteType: waste.type,
        fillLevel: fillLevel,
        initialFillLevel: fillLevel,
        latitude: point.latitude,
        longitude: point.longitude,
        address: point.address,
        active: true,
        reservedRouteId: null,
        isSimulation: true,
        lastSensorUpdate:
          admin.firestore.FieldValue.serverTimestamp(),
      });
    });
  });

  return containers;
}

async function seedContainers() {
  const containers = buildContainers();

  console.log(`Firebase project: ${PROJECT_ID}`);
  console.log(`Containers to register: ${containers.length}`);

  console.table(
    containers.map((container) => ({
      code: container.containerCode,
      type: container.wasteType,
      fill: `${container.fillLevel}%`,
      address: container.address,
    }))
  );

  if (!APPLY_CHANGES) {
    console.log("Preview mode. No documents were written.");
    console.log("Use --apply to register the containers.");
    return;
  }

  const references = containers.map((container) =>
    db.collection("containers").doc(container.containerCode)
  );

  const snapshots = await db.getAll(...references);

  const batch = db.batch();

  let createdCount = 0;
  let skippedCount = 0;

  containers.forEach((container, index) => {
    if (snapshots[index].exists) {
      skippedCount++;
      return;
    }

    batch.create(references[index], container);
    createdCount++;
  });

  if (createdCount > 0) {
    await batch.commit();
  }

  console.log("Linares containers registered successfully.");
  console.log(`Created: ${createdCount}`);
  console.log(`Skipped: ${skippedCount}`);
}

seedContainers()
  .catch((error) => {
    console.error("Error registering containers:", error);
    process.exitCode = 1;
  })
  .finally(async () => {
    await admin.app().delete();
  });