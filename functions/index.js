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

          depotName: depot.depotName || "Collection depot",

          depotLatitude: depotLatitude,

          depotLongitude: depotLongitude,

          optimizationProvider: "GOOGLE_ROUTES_API",
        };


        // SAVE ROUTE AND ORDERED STOPS ATOMICALLY

        const batch = db.batch();

        batch.set(routeReference, routeData);
        console.log(
            "Original container order:",
            candidates.map((container) => container.id),
        );

        console.log(
            "Optimized waypoint indexes:",
            optimizedIndexes,
        );

        orderedContainers.forEach((container, index) => {
          const stopReference = routeReference
              .collection("stops")
              .doc();

          batch.set(stopReference, {

            sequence: index + 1,

            containerId: container.id,

            containerCode: container.containerCode,

            address: container.address,

            latitude: container.latitude,

            longitude: container.longitude,

            fillLevelAtPlanning: container.fillLevel,

            priority:
                        container.fillLevel >= URGENT_FILL_LEVEL ?
                            "URGENT" :
                            "NORMAL",

            status: "PENDING",
          });
        });

        console.log("Initial container order:",
            candidates.map((container) => ({
              id: container.id,
              fillLevel: container.fillLevel,
            })),
        );

        console.log("Optimized waypoint indexes:",
            optimizedIndexes,
        );

        console.log("Final optimized container order:",
            orderedContainers.map((container) => ({
              id: container.id,
              fillLevel: container.fillLevel,
            })),
        );
        await batch.commit();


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
