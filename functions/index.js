const {onCall, HttpsError} =
    require("firebase-functions/v2/https");

const {defineSecret} =
    require("firebase-functions/params");

const {initializeApp} =
    require("firebase-admin/app");

const {getFirestore, FieldValue} =
    require("firebase-admin/firestore");


initializeApp();

const db = getFirestore();

const routesApiKey = defineSecret("ROUTES_API_KEY");

const FUNCTION_REGION = "europe-west1";

const MINIMUM_FILL_LEVEL = 30;
const URGENT_FILL_LEVEL = 65;
const MAX_ROUTE_STOPS = 25;

const WASTE_TYPES = {
  PAPER_CARTON: "Paper and cardboard",
  LIGHT_PACKAGING: "Light packaging",
  GLASS: "Glass",
  BIOWASTE: "Organic waste",
  RESIDUAL: "Residual waste",
};

/**
 * Validates the coordinate values.
 * @param {number} latitude - Latitude value.
 * @param {number} longitude - Longitude value.
 * @return {boolean} True if the coordinates are valid.
 */
function isValidCoordinates(latitude, longitude) {
  return Number.isFinite(latitude) &&
        Number.isFinite(longitude) &&
        latitude >= -90 &&
        latitude <= 90 &&
        longitude >= -180 &&
        longitude <= 180;
}

/**
 * Validates the duration values.
 * @param {number} duration
 * @return {float} return the duration value in seconds
 */
function parseDuration(duration) {
  const seconds = Number.parseFloat(
      String(duration).replace(/s$/, ""),
  );

  if (!Number.isFinite(seconds)) {
    throw new HttpsError(
        "internal",
        "Invalid route duration returned by Routes API.",
    );
  }

  return Math.round(seconds);
}


exports.generateOptimizedRoute = onCall(
    {
      region: FUNCTION_REGION,
      timeoutSeconds: 120,
      secrets: [routesApiKey],
    },

    async (request) => {
      try {
        // AUTHENTICATION

        const userId = request.auth ? request.auth.uid : null;
        if (!userId) {
          throw new HttpsError(
              "unauthenticated",
              "You must sign in to generate a route.",
          );
        }


        // VALIDATE WASTE TYPE

        const wasteType = request.data ?
                request.data.wasteType :
                null;
        if (!Object.prototype.hasOwnProperty.call(
            WASTE_TYPES,
            wasteType,
        )) {
          throw new HttpsError(
              "invalid-argument",
              "Invalid waste type.",
          );
        }


        // VERIFY DRIVER PROFILE

        const profileDocument = await db
            .collection("users")
            .doc(userId)
            .get();

        if (!profileDocument.exists) {
          throw new HttpsError(
              "permission-denied",
              "Driver profile not found.",
          );
        }

        const profile = profileDocument.data();

        if (
          profile.active !== true ||
                profile.role !== "driver"
        ) {
          throw new HttpsError(
              "permission-denied",
              "Only active drivers can generate routes.",
          );
        }


        // PREVENT MULTIPLE ACTIVE ROUTES

        const existingRoutes = await db
            .collection("routes")
            .where("driverId", "==", userId)
            .get();

        const activeRoute = existingRoutes.docs.find(
            (document) => {
              const status = document.get("status");

              return status === "PLANNED" ||
                        status === "IN_PROGRESS";
            },
        );

        if (activeRoute) {
          throw new HttpsError(
              "failed-precondition",
              "You already have an active route. Complete or cancel it first.",
          );
        }


        // LOAD COLLECTION DEPOT

        const depotDocument = await db
            .collection("settings")
            .doc("collectionBase")
            .get();

        if (!depotDocument.exists) {
          throw new HttpsError(
              "failed-precondition",
              "Collection depot has not been configured.",
          );
        }

        const depot = depotDocument.data();

        const depotLatitude = depot.latitude;
        const depotLongitude = depot.longitude;

        if (!isValidCoordinates(
            depotLatitude,
            depotLongitude,
        )) {
          throw new HttpsError(
              "failed-precondition",
              "Invalid collection depot coordinates.",
          );
        }


        // SELECT ELIGIBLE CONTAINERS

        const containerSnapshot = await db
            .collection("containers")
            .where("wasteType", "==", wasteType)
            .get();

        const candidates = [];

        containerSnapshot.forEach((document) => {
          const container = document.data();

          const fillLevel = container.fillLevel;
          const latitude = container.latitude;
          const longitude = container.longitude;

          if (
            container.active !== true ||
                    container.isSimulation !== true ||
                    container.reservedRouteId != null ||
                    !Number.isInteger(fillLevel) ||
                    fillLevel < MINIMUM_FILL_LEVEL ||
                    fillLevel > 100 ||
                    !isValidCoordinates(latitude, longitude)
          ) {
            return;
          }

          candidates.push({
            id: document.id,
            containerCode:
                        container.containerCode || document.id,
            address: container.address || "",
            wasteType: container.wasteType,
            fillLevel: fillLevel,
            latitude: latitude,
            longitude: longitude,
          });
        });


        if (candidates.length === 0) {
          throw new HttpsError(
              "failed-precondition",
              "No eligible containers were found for this waste type.",
          );
        }


        // ROUTES API WAYPOINT LIMIT

        if (candidates.length > MAX_ROUTE_STOPS) {
          throw new HttpsError(
              "resource-exhausted",
              "More than 25 eligible containers were found" +
              " Reduce the number of stops before generating the route.",
          );
        }


        // INITIAL ORDER: HIGHEST FILL LEVEL FIRST

        candidates.sort(
            (a, b) => b.fillLevel - a.fillLevel,
        );


        // BUILD ROUTES API REQUEST

        const depotWaypoint = {
          location: {
            latLng: {
              latitude: depotLatitude,
              longitude: depotLongitude,
            },
          },
        };

        const intermediates = candidates.map((container) => ({
          location: {
            latLng: {
              latitude: container.latitude,
              longitude: container.longitude,
            },
          },
        }));

        const requestBody = {

          origin: depotWaypoint,

          destination: depotWaypoint,

          intermediates: intermediates,

          travelMode: "DRIVE",

          routingPreference: "TRAFFIC_UNAWARE",

          optimizeWaypointOrder: candidates.length > 1,

          polylineQuality: "OVERVIEW",

          polylineEncoding: "ENCODED_POLYLINE",

          units: "METRIC",

          languageCode: "en",
        };


        // CALL GOOGLE ROUTES API

        const response = await fetch(
            "https://routes.googleapis.com/directions/v2:computeRoutes",
            {
              method: "POST",

              headers: {
                "Content-Type": "application/json",
                "X-Goog-Api-Key": routesApiKey.value(),
                "X-Goog-FieldMask":
                            "routes.distanceMeters,routes.duration," +
                            "routes.polyline.encodedPolyline," +
                            "routes.optimizedIntermediateWaypointIndex",
              },

              body: JSON.stringify(requestBody),
            },
        );


        const responseData = await response.json();

        if (!response.ok) {
          console.error(
              "Routes API error:",
              responseData,
          );

          throw new HttpsError(
              "internal",
              "Google Routes API could not calculate the route. " +
              "Check the API configuration and coordinates.",
          );
        }

        const route = responseData.routes &&
                          responseData.routes.length > 0 ?
                responseData.routes[0] :
                null;

        if (!route) {
          throw new HttpsError(
              "internal",
              "No route was returned by Google Routes API.",
          );
        }


        // APPLY OPTIMIZED WAYPOINT ORDER

        const optimizedIndexes =
                candidates.length === 1 ?
                    [0] :
                    route.optimizedIntermediateWaypointIndex;

        if (
          !Array.isArray(optimizedIndexes) ||
                optimizedIndexes.length !== candidates.length ||
                new Set(optimizedIndexes).size !== candidates.length ||
                optimizedIndexes.some(
                    (index) => !Number.isInteger(index) ||
                        index < 0 ||
                        index >= candidates.length,
                )
        ) {
          throw new HttpsError(
              "internal",
              "Invalid optimized stop order returned by Routes API.",
          );
        }

        const orderedContainers = optimizedIndexes.map(
            (index) => candidates[index],
        );


        // READ ROUTE INFORMATION

        const totalDistance = route.distanceMeters;

        const estimatedDuration =
                parseDuration(route.duration);

        const encodedPolyline = route.polyline ?
                route.polyline.encodedPolyline :
                null;

        if (
          !Number.isFinite(totalDistance) ||
                typeof encodedPolyline !== "string" ||
                encodedPolyline.length === 0
        ) {
          throw new HttpsError(
              "internal",
              "Incomplete route information returned by Routes API.",
          );
        }


        // CREATE ROUTE DOCUMENT

        const routeReference =
                db.collection("routes").doc();

        const routeDate =
                new Date().toISOString().slice(0, 10);

        const routeName =
                `Collection route - ${WASTE_TYPES[wasteType]} - ${routeDate}`;

        const routeData = {

          routeName: routeName,

          driverId: userId,

          wasteType: wasteType,

          status: "PLANNED",

          date: FieldValue.serverTimestamp(),

          totalDistance: totalDistance,

          estimatedDuration: estimatedDuration,

          stopCount: orderedContainers.length,

          encodedPolyline: encodedPolyline,

          depotName: depot.name || depot.depotName || "Collection depot",

          depotLatitude: depotLatitude,

          depotLongitude: depotLongitude,

          optimizationProvider: "GOOGLE_ROUTES_API",
        };


        // CREATE ROUTE AND RESERVE RESOURCES ATOMICALLY
        await db.runTransaction(async (transaction) => {
          const userRef = db.collection("users").doc(userId);
          const userDoc = await transaction.get(userRef);
          if (!userDoc.exists || userDoc.get("active") !== true ||
              userDoc.get("role") !== "driver") {
            throw new HttpsError("permission-denied", "Inactive driver.");
          }
          if (userDoc.get("activeRouteId") != null) {
            throw new HttpsError("failed-precondition",
                "You already have an active route.");
          }
          const refs = orderedContainers.map((container) =>
            db.collection("containers").doc(container.id));
          const documents = await transaction.getAll(...refs);
          documents.forEach((document, index) => {
            const current = document.data();
            const planned = orderedContainers[index];
            if (!current || current.active !== true ||
                current.isSimulation !== true ||
                current.reservedRouteId != null ||
                current.wasteType !== wasteType ||
                current.fillLevel !== planned.fillLevel ||
                current.latitude !== planned.latitude ||
                current.longitude !== planned.longitude) {
              throw new HttpsError("aborted",
                  "Containers changed or were reserved."+
                  "Find containers again.");
            }
          });
          transaction.create(routeReference, routeData);
          transaction.update(userRef, {activeRouteId: routeReference.id});
          orderedContainers.forEach((container, index) => {
            const stopRef = routeReference.collection("stops").doc();
            transaction.create(stopRef, {
              sequence: index + 1,
              containerId: container.id,
              containerCode: container.containerCode,
              address: container.address,
              latitude: container.latitude,
              longitude: container.longitude,
              fillLevelAtPlanning: container.fillLevel,
              priority: container.fillLevel >= URGENT_FILL_LEVEL ?
                  "URGENT" : "NORMAL",
              status: "PENDING",
            });
            transaction.update(refs[index], {
              reservedRouteId: routeReference.id,
            });
          });
        });

        // RETURN RESULT TO ANDROID

        return {

          routeId: routeReference.id,

          routeName: routeName,

          wasteType: wasteType,

          totalDistance: totalDistance,

          estimatedDuration: estimatedDuration,

          stopCount: orderedContainers.length,

          optimizedContainerIds:
                    orderedContainers.map((container) => container.id),
        };
      } catch (error) {
        if (error instanceof HttpsError) {
          throw error;
        }

        console.error(
            "Route generation failed:",
            error,
        );

        throw new HttpsError(
            "internal",
            "An unexpected error occurred while generating the route.",
        );
      }
    },
);

// function to simulate the sensor readings

exports.simulateSensorReadings = onCall(
    {
      region: FUNCTION_REGION,
    },
    async (request) => {
      // AUTHENTICATION

      const userId = request.auth ? request.auth.uid : null;

      if (!userId) {
        throw new HttpsError(
            "unauthenticated",
            "You must sign in to use the simulator.",
        );
      }

      // VERIFY USER PROFILE

      const profileDocument = await db
          .collection("users")
          .doc(userId)
          .get();

      if (!profileDocument.exists) {
        throw new HttpsError(
            "permission-denied",
            "User profile not found.",
        );
      }

      const profile = profileDocument.data();

      if (
        profile.active !== true ||
        (profile.role !== "driver" && profile.role !== "admin")
      ) {
        throw new HttpsError(
            "permission-denied",
            "Only active drivers or administrators can use the simulator.",
        );
      }

      // VALIDATE SIMULATION ACTION

      const action = request.data ? request.data.action : null;

      const allowedActions = [
        "RANDOM_READINGS",
        "INCREASE_FILL",
        "RESET",
      ];

      if (!allowedActions.includes(action)) {
        throw new HttpsError(
            "invalid-argument",
            "Invalid simulation action.",
        );
      }

      // LOAD TEST CONTAINERS ONLY

      const updatedContainers = await db.runTransaction(async (transaction) => {
        const snapshot = await transaction.get(db
            .collection("containers")
            .where("isSimulation", "==", true)
            .where("active", "==", true));

        if (snapshot.empty) {
          throw new HttpsError(
              "failed-precondition",
              "No simulation containers were found.",
          );
        }

        if (snapshot.size > 450) {
          throw new HttpsError(
              "resource-exhausted",
              "Too many simulation containers.",
          );
        }

        const updatedContainers = [];

        // GENERATE SENSOR READINGS

        snapshot.forEach((document)=>{
          const container = document.data();
          if (container.active !== true || container.reservedRouteId != null) {
            return;
          }

          const currentLevel = container.fillLevel;

          if (!Number.isInteger(currentLevel)||
          currentLevel < 0 ||currentLevel > 100) {
            throw new HttpsError(
                "failed-precondition",
                "Invalid fill level in container " + document.id,
            );
          }

          let newLevel;

          if (action==="RANDOM_READINGS") {
            newLevel = Math.floor(Math.random() * 101);
          } else if (action === "INCREASE_FILL") {
            const increase = 5 + Math.floor(Math.random() * 11);
            newLevel = Math.min(100, currentLevel + increase);
          } else {
            const initialLevel = container.initialFillLevel;
            if (
              !Number.isInteger(initialLevel) ||
              initialLevel < 0 ||
              initialLevel > 100
            ) {
              throw new HttpsError(
                  "failed-precondition",
                  "Invalid initial fill level in container " + document.id,
              );
            }

            newLevel = initialLevel;
          }

          // UPDATE FIRESTORE DOCUMENT
          transaction.update(document.ref, {
            fillLevel: newLevel,
            lastSensorUpdate: FieldValue.serverTimestamp(),
          });

          updatedContainers.push({
            id: document.id,
            containerCode: container.containerCode || document.id,
            fillLevel: newLevel,
          });
        });

        if (updatedContainers.length === 0) {
          throw new HttpsError(
              "failed-precondition",
              "No available simulation containers were found.",
          );
        }

        return updatedContainers;
      });


      // RETURN SIMULATION RESULT

      return {
        action: action,
        updatedCount: updatedContainers.length,
        containers: updatedContainers,
      };
    },
);


exports.processRouteExecution = onCall(
    {
      region: FUNCTION_REGION,
    },
    async (request) => {
      try {
        // AUTHENTICATION

        const userId = request.auth ? request.auth.uid : null;

        if (!userId) {
          throw new HttpsError(
              "unauthenticated",
              "You must sign in to execute a route.",
          );
        }

        // VALIDATE REQUEST

        const data = request.data || {};
        const routeId = data.routeId;
        const action = data.action;

        const allowedActions = [
          "START",
          "COLLECTED",
          "INCIDENT",
          "COMPLETE",
          "CANCEL",
        ];

        if (
          typeof routeId !== "string" ||
          routeId.trim().length === 0 ||
          !allowedActions.includes(action)
        ) {
          throw new HttpsError(
              "invalid-argument",
              "Invalid route ID or execution action.",
          );
        }

        // VERIFY DRIVER PROFILE

        const profileDocument = await db
            .collection("users")
            .doc(userId)
            .get();

        if (!profileDocument.exists) {
          throw new HttpsError(
              "permission-denied",
              "User profile not found.",
          );
        }

        const profile = profileDocument.data();

        if (
          profile.active !== true ||
          profile.role !== "driver"
        ) {
          throw new HttpsError(
              "permission-denied",
              "Only active drivers can execute routes.",
          );
        }

        // ROUTE REFERENCES

        const routeReference = db
            .collection("routes")
            .doc(routeId);

        const stopsReference = routeReference
            .collection("stops");

        // PROCESS ROUTE ATOMICALLY

        const result = await db.runTransaction(
            async (transaction) => {
              // VERIFY ROUTE
              const routeDocument =
                  await transaction.get(routeReference);
              if (!routeDocument.exists) {
                throw new HttpsError(
                    "not-found",
                    "Route not found.",
                );
              }

              const route = routeDocument.data();

              if (route.driverId !== userId) {
                throw new HttpsError(
                    "permission-denied",
                    "You cannot modify another driver's route.",
                );
              }

              const userRef = db.collection("users").doc(userId);
              const userDoc = await transaction.get(userRef);
              if (!userDoc.exists || userDoc.get("active") !== true ||
                  userDoc.get("role") !== "driver") {
                throw new HttpsError("permission-denied", "Inactive driver.");
              }
              if (userDoc.get("activeRouteId") !== routeId) {
                throw new HttpsError("failed-precondition",
                    "This route does not own the driver reservation.");
              }

              const releaseReservations = async (documents) => {
                const refs = [...new Set(documents.map((document) =>
                  document.get("containerId")))].map((id) =>
                  db.collection("containers").doc(id));
                const containers = refs.length ?
                    await transaction.getAll(...refs) : [];
                containers.forEach((document) => {
                  if (document.exists &&
                      document.get("reservedRouteId") === routeId) {
                    transaction.update(document.ref, {reservedRouteId: null});
                  }
                });
                transaction.update(userRef, {activeRouteId: null});
              };

              // START ROUTE

              if (action === "START") {
                if (route.status !== "PLANNED") {
                  throw new HttpsError(
                      "failed-precondition",
                      "Only planned routes can be started.",
                  );
                }
                transaction.update(routeReference, {
                  status: "IN_PROGRESS",
                  startedAt: FieldValue.serverTimestamp(),
                });

                return {
                  action: action,
                  status: "IN_PROGRESS",
                };
              }

              // CANCEL ROUTE

              if (action === "CANCEL") {
                if (
                  route.status !== "PLANNED" &&
                  route.status !== "IN_PROGRESS"
                ) {
                  throw new HttpsError(
                      "failed-precondition",
                      "This route cannot be cancelled.",
                  );
                }
                const stops = await transaction.get(stopsReference);
                await releaseReservations(stops.docs);
                transaction.update(routeReference, {
                  status: "CANCELLED",
                  cancelledAt: FieldValue.serverTimestamp(),
                });

                return {
                  action: action,
                  status: "CANCELLED",
                };
              }

              // OTHER ACTIONS REQUIRE AN ACTIVE ROUTE
              if (route.status !== "IN_PROGRESS") {
                throw new HttpsError(
                    "failed-precondition",
                    "The route must be in progress.",
                );
              }

              // LOAD ALL ROUTE STOPS

              const stopsSnapshot =
                  await transaction.get(stopsReference);
              const stopDocuments = stopsSnapshot.docs;
              if (stopDocuments.length === 0) {
                throw new HttpsError(
                    "failed-precondition",
                    "The route has no stops.",
                );
              }

              // COMPLETE ROUTE
              if (action === "COMPLETE") {
                const unresolvedStops = stopDocuments.filter(
                    (document) => {
                      const status = document.get("status");
                      return status !== "COLLECTED" &&
                          status !== "INCIDENT";
                    },
                );

                if (unresolvedStops.length > 0) {
                  throw new HttpsError(
                      "failed-precondition",
                      "All route stops must be resolved first.",
                  );
                }

                await releaseReservations(stopDocuments);
                transaction.update(routeReference, {
                  status: "COMPLETED",
                  completedAt: FieldValue.serverTimestamp(),
                });

                return {
                  action: action,
                  status: "COMPLETED",
                  stopCount: stopDocuments.length,
                };
              }

              // FIND NEXT PENDING STOP

              const pendingStops = stopDocuments
                  .filter(
                      (document) =>
                        document.get("status") === "PENDING",
                  )
                  .sort(
                      (first, second) =>
                        first.get("sequence") -
                        second.get("sequence"),
                  );

              if (pendingStops.length === 0) {
                throw new HttpsError(
                    "failed-precondition",
                    "There are no pending stops.",
                );
              }

              const nextStop = pendingStops[0];
              const stopData = nextStop.data();

              const containerId = stopData.containerId;

              if (
                typeof containerId !== "string" ||
                containerId.length === 0
              ) {
                throw new HttpsError(
                    "failed-precondition",
                    "The stop has no valid container ID.",
                );
              }

              // VERIFY SIMULATION CONTAINER

              const containerReference = db
                  .collection("containers")
                  .doc(containerId);

              const containerDocument =
                  await transaction.get(containerReference);

              if (!containerDocument.exists) {
                throw new HttpsError(
                    "not-found",
                    "Container not found.",
                );
              }

              const container = containerDocument.data();

              if (container.isSimulation !== true) {
                throw new HttpsError(
                    "permission-denied",
                    "This execution simulator only processes test containers.",
                );
              }

              if (container.active !== true) {
                throw new HttpsError(
                    "failed-precondition",
                    "The container is not active.",
                );
              }

              if (container.reservedRouteId !== routeId) {
                throw new HttpsError("failed-precondition",
                    "The container is not reserved for this route.");
              }

              // REGISTER COLLECTION

              if (action === "COLLECTED") {
                transaction.update(nextStop.ref, {
                  status: "COLLECTED",
                  collectedAt: FieldValue.serverTimestamp(),
                  processedBy: userId,
                });

                transaction.update(containerReference, {
                  fillLevel: 0,
                  lastCollectionAt: FieldValue.serverTimestamp(),
                });
              }

              // REGISTER INCIDENT
              if (action === "INCIDENT") {
                transaction.update(nextStop.ref, {
                  status: "INCIDENT",
                  incidentAt: FieldValue.serverTimestamp(),
                  incidentNote: "Simulated incident.",
                  processedBy: userId,
                });
              }
              return {
                action: action,
                status: action,
                stopId: nextStop.id,
                containerId: containerId,
                containerCode:
                    stopData.containerCode || containerId,
                sequence: stopData.sequence,
                remainingPendingStops: pendingStops.length - 1,
                fillLevel: action === "COLLECTED" ? 0 : container.fillLevel,
              };
            },
        );

        return result;
      } catch (error) {
        if (error instanceof HttpsError) {
          throw error;
        }
        console.error(
            "Route execution failed:",
            error,
        );

        throw new HttpsError(
            "internal",
            "An unexpected error occurred during route execution.",
        );
      }
    },
);
