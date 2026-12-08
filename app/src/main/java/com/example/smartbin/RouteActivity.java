package com.example.smartbin;

import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.functions.FirebaseFunctionsException;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.PolylineOptions;
import android.widget.FrameLayout;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class RouteActivity extends AppCompatActivity implements OnMapReadyCallback {

    private FirebaseFunctions functions;
    private boolean isOptimizingRoute = false;
    private static final String FUNCTION_REGION = "europe-west1";
    private String currentEncodedPolyline;
    private LatLng collectionDepotPosition;
    private String collectionDepotName;

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private GoogleMap googleMap;
    private boolean isMapReady = false;

    private Spinner wasteTypeSpinner;
    private Button findContainersButton;
    private Button optimizeRouteButton;
    private Button startRouteButton;
    private LinearLayout profileButton;
    private LinearLayout routeSetupLayout;
    private LinearLayout searchResultsLayout;
    private LinearLayout candidateContainersLayout;
    private LinearLayout emptyRouteLayout;
    private LinearLayout generatedRouteLayout;
    private LinearLayout routeStopsLayout;
    private TextView eligibleContainersText;
    private TextView routeNameText;
    private TextView routeStatusText;
    private TextView routeWasteTypeText;
    private TextView routeStopCountText;
    private TextView routeDistanceText;
    private TextView routeDurationText;
    private TextView noStopsText;
    private String currentUserId;
    private String currentRouteId;
    private String currentRouteStatus;
    private boolean isLoadingScreen = false;
    private boolean isSearchingContainers = false;

    private final List<DocumentSnapshot> candidateContainers = new ArrayList<>();
    private final List<RouteMapPoint> routeMapPoints = new ArrayList<>();
    private FrameLayout mapContainer;
    private static final String[] WASTE_TYPES = {"", "PAPER_CARTON", "LIGHT_PACKAGING", "GLASS", "BIOWASTE", "RESIDUAL"};
    private static final int MINIMUM_FILL_LEVEL = 30;
    private static final int URGENT_FILL_LEVEL = 65;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_route);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        functions = FirebaseFunctions.getInstance(FUNCTION_REGION);

        initializeViews();
        setupNavigation();
        setupButtons();
        initializeMap();
        showEmptyRouteState();
    }


    @Override
    protected void onStart() {
        super.onStart();
        verifyUserAndLoadRoute();
    }
    private void initializeViews() {
        wasteTypeSpinner = findViewById(R.id.SpinnerWasteType);
        findContainersButton = findViewById(R.id.ButtonFindContainers);
        optimizeRouteButton = findViewById(R.id.ButtonOptimizeRoute);
        startRouteButton = findViewById(R.id.ButtonStartRoute);
        profileButton = findViewById(R.id.ButtonProfile);
        routeSetupLayout = findViewById(R.id.LinearLayoutRouteSetup);
        searchResultsLayout = findViewById(R.id.LinearLayoutSearchResults);
        candidateContainersLayout = findViewById(R.id.LinearLayoutCandidateContainers);
        emptyRouteLayout = findViewById(R.id.LinearLayoutEmptyRoute);
        generatedRouteLayout = findViewById(R.id.LinearLayoutGeneratedRoute);
        routeStopsLayout = findViewById(R.id.LinearLayoutRouteStops);
        eligibleContainersText = findViewById(R.id.TextViewEligibleContainers);
        routeNameText = findViewById(R.id.TextViewCurrentRouteName);
        routeStatusText = findViewById(R.id.TextViewCurrentRouteStatus);
        routeWasteTypeText = findViewById(R.id.TextViewCurrentWasteType);
        routeStopCountText = findViewById(R.id.TextViewRouteStopCount);
        routeDistanceText = findViewById(R.id.TextViewCurrentRouteDistance);
        routeDurationText = findViewById(R.id.TextViewCurrentRouteDuration);
        noStopsText = findViewById(R.id.TextViewNoStops);
        startRouteButton.setEnabled(false);
        optimizeRouteButton.setEnabled(false);
        mapContainer = findViewById(R.id.MapContainer);
    }
    private void initializeMap() {
        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.routeMap);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        } else {
            showToast(R.string.route_map_error);
        }
    }
    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        googleMap = map;
        isMapReady = true;
        googleMap.setMapType(GoogleMap.MAP_TYPE_NORMAL);
        googleMap.getUiSettings().setZoomControlsEnabled(true);
        googleMap.getUiSettings().setCompassEnabled(true);
        googleMap.getUiSettings().setMapToolbarEnabled(true);
        if (!routeMapPoints.isEmpty()) {
            drawRouteMap();
        }
    }
    private void verifyUserAndLoadRoute() {

        if (isLoadingScreen) {
            return;
        }

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            redirectToLogin();
            return;
        }

        isLoadingScreen = true;
        currentUserId = user.getUid();

        db.collection("users")
                .document(currentUserId)
                .get()
                .addOnSuccessListener(this, document -> {

                    if (!document.exists()) {
                        redirectToLogin();
                        return;
                    }

                    Boolean active = document.getBoolean("active");
                    String role = document.getString("role");

                    if (!Boolean.TRUE.equals(active)) {
                        redirectToLogin();
                        return;
                    }

                    if ("admin".equals(role)) {
                        redirectToAdmin();
                        return;
                    }

                    if (!"driver".equals(role)) {
                        redirectToLogin();
                        return;
                    }

                    loadCurrentRoute(currentUserId);
                })
                .addOnFailureListener(this, error -> {
                    isLoadingScreen = false;
                    showToast(R.string.route_profile_error);
                });
    }
    private void setupNavigation() {

        DriverNavigation.setup(this, R.id.NavRoute);
        profileButton.setOnClickListener(v -> {
            Intent intent = new Intent(RouteActivity.this, ProfileActivity.class);
            startActivity(intent);
        });
    }
    private void setupButtons() {

        findContainersButton.setOnClickListener(v -> findEligibleContainers());
        optimizeRouteButton.setOnClickListener(v -> generateOptimizedRoute());
        startRouteButton.setOnClickListener(v -> startCurrentRoute());
    }
    private void loadCurrentRoute(String userId) {

        db.collection("routes")
                .whereEqualTo("driverId", userId)
                .get()
                .addOnSuccessListener(this, snapshot -> {

                    DocumentSnapshot selectedRoute = findCurrentRoute(snapshot);

                    if (selectedRoute == null) {
                        currentRouteId = null;
                        currentRouteStatus = null;
                        showEmptyRouteState();
                        isLoadingScreen = false;
                        return;
                    }

                    displayCurrentRoute(selectedRoute);
                    loadRouteStops(selectedRoute.getId());
                })
                .addOnFailureListener(this, error -> {
                    isLoadingScreen = false;
                    showToast(R.string.route_load_error);
                });
    }
    private DocumentSnapshot findCurrentRoute(QuerySnapshot snapshot) {

        DocumentSnapshot selectedRoute = null;
        int bestPriority = 0;
        long newestDate = Long.MIN_VALUE;

        for (DocumentSnapshot document : snapshot.getDocuments()) {
            String status = document.getString("status");
            int priority = getRoutePriority(status);
            if (priority == 0) {
                continue;
            }

            Timestamp timestamp = document.getTimestamp("date");
            long routeDate = timestamp != null ? timestamp.toDate().getTime() : 0L;

            if (priority > bestPriority || (priority == bestPriority && routeDate > newestDate)) {
                selectedRoute = document;
                bestPriority = priority;
                newestDate = routeDate;
            }
        }
        return selectedRoute;
    }
    private int getRoutePriority(String status) {
        if ("IN_PROGRESS".equals(status)) {
            return 2;
        }
        if ("PLANNED".equals(status)) {
            return 1;
        }
        return 0;
    }
    private void displayCurrentRoute(DocumentSnapshot document) {

        currentRouteId = document.getId();
        currentRouteStatus = document.getString("status");
        currentEncodedPolyline = document.getString("encodedPolyline");
        Number depotLatitude = getNumber(document, "depotLatitude");
        Number depotLongitude = getNumber(document, "depotLongitude");
        collectionDepotName = document.getString("depotName");

        if (depotLatitude != null && depotLongitude != null
                && isValidCoordinate(
                depotLatitude.doubleValue(),
                depotLongitude.doubleValue())) {

            collectionDepotPosition = new LatLng(
                    depotLatitude.doubleValue(),
                    depotLongitude.doubleValue()
            );

        } else {
            collectionDepotPosition = null;
        }

        routeSetupLayout.setVisibility(LinearLayout.GONE);
        searchResultsLayout.setVisibility(LinearLayout.GONE);
        emptyRouteLayout.setVisibility(LinearLayout.GONE);
        generatedRouteLayout.setVisibility(LinearLayout.VISIBLE);

        String name = document.getString("routeName");

        if (name == null || name.trim().isEmpty()) {
            name = getString(R.string.home_route_fallback, currentRouteId);
        }

        routeNameText.setText(name);
        routeStatusText.setText(
                "IN_PROGRESS".equals(currentRouteStatus)
                        ? R.string.route_status_in_progress
                        : R.string.route_status_planned
        );

        String wasteType = document.getString("wasteType");

        routeWasteTypeText.setText(getString(R.string.route_collection_type_format, getWasteTypeName(wasteType)));
        Number distance = getNumber(document, "totalDistance");
        Number duration = getNumber(document, "estimatedDuration");

        if (distance != null) {
            double distanceKm = distance.doubleValue() / 1000.0;
            routeDistanceText.setText(String.format(Locale.getDefault(), "%.1f km", distanceKm));
        } else {
            routeDistanceText.setText("—");
        }

        if (duration != null) {
            routeDurationText.setText(formatDuration(duration.longValue()));
        } else {
            routeDurationText.setText("—");
        }

        if ("PLANNED".equals(currentRouteStatus)) {
            startRouteButton.setText(R.string.route_start_collection);
            startRouteButton.setEnabled(true);
        } else {
            startRouteButton.setText(R.string.route_collection_in_progress);
            startRouteButton.setEnabled(false);
        }

        currentEncodedPolyline = document.getString("encodedPolyline");

        android.util.Log.d(
                "RouteActivity",
                "Encoded polyline length: " +
                        (currentEncodedPolyline != null
                                ? currentEncodedPolyline.length()
                                : "NULL")
        );
    }
    private void loadRouteStops(String routeId) {

        db.collection("routes")
                .document(routeId)
                .collection("stops")
                .orderBy("sequence", Query.Direction.ASCENDING)
                .get()
                .addOnSuccessListener(this, snapshot -> {

                    routeStopsLayout.removeAllViews();
                    routeMapPoints.clear();

                    List<DocumentSnapshot> stops = snapshot.getDocuments();

                    routeStopCountText.setText(String.valueOf(stops.size()));

                    if (stops.isEmpty()) {
                        routeStopsLayout.addView(noStopsText);
                        drawRouteMap();
                        isLoadingScreen = false;
                        return;
                    }

                    loadStopDetails(stops, 0);
                })
                .addOnFailureListener(this, error -> {
                    isLoadingScreen = false;
                    showToast(R.string.route_stops_error);
                });
    }
    private void loadStopDetails(List<DocumentSnapshot> stops, int index) {

        if (index >= stops.size()) {
            drawRouteMap();
            isLoadingScreen = false;
            return;
        }

        DocumentSnapshot stop = stops.get(index);
        String containerId = stop.getString("containerId");

        if (containerId == null || containerId.isEmpty()) {
            addStopCard(stop, null);
            loadStopDetails(stops, index + 1);
            return;
        }

        db.collection("containers")
                .document(containerId)
                .get()
                .addOnSuccessListener(this, container -> {

                    if (container.exists()) {
                        addMapPoint(stop, container);
                        addStopCard(stop, container);
                    } else {
                        addStopCard(stop, null);
                    }

                    loadStopDetails(stops, index + 1);
                })
                .addOnFailureListener(this, error -> {

                    addStopCard(stop, null);
                    loadStopDetails(stops, index + 1);
                });
    }
    private void generateOptimizedRoute() {
        if (isOptimizingRoute) {
            return;
        }
        if (candidateContainers.isEmpty()) {
            showToast(R.string.route_no_eligible_containers);
            return;
        }

        int selectedPosition = wasteTypeSpinner.getSelectedItemPosition();

        if (selectedPosition <= 0 || selectedPosition >= WASTE_TYPES.length) {
            showToast(R.string.route_select_waste_type);
            return;
        }

        String wasteType = WASTE_TYPES[selectedPosition];
        isOptimizingRoute = true;
        optimizeRouteButton.setEnabled(false);
        findContainersButton.setEnabled(false);

        Map<String, Object> data = new HashMap<>();
        data.put("wasteType", wasteType);

        functions
                .getHttpsCallable("generateOptimizedRoute")
                .call(data)
                .addOnSuccessListener(this, result -> {

                    isOptimizingRoute = false;
                    findContainersButton.setEnabled(true);

                    showToast(R.string.route_optimization_success);

                    loadCurrentRoute(currentUserId);
                })
                .addOnFailureListener(this, error -> {

                    isOptimizingRoute = false;
                    optimizeRouteButton.setEnabled(true);
                    findContainersButton.setEnabled(true);

                    if (error instanceof FirebaseFunctionsException) {

                        FirebaseFunctionsException functionError =
                                (FirebaseFunctionsException) error;

                        Toast.makeText(
                                this,
                                functionError.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();

                    } else {

                        Toast.makeText(
                                this,
                                error.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }

    private void addMapPoint(DocumentSnapshot stop, DocumentSnapshot container) {
        Number latitude = getNumber(container, "latitude");
        Number longitude = getNumber(container, "longitude");
        if (latitude == null || longitude == null) {
            return;
        }

        double lat = latitude.doubleValue();
        double lon = longitude.doubleValue();

        if (!isValidCoordinate(lat, lon)) {
            return;
        }

        Number sequence = getNumber(stop, "sequence");
        Number fillLevel = getNumber(stop, "fillLevelAtPlanning");
        String containerCode = container.getString("containerCode");

        if (containerCode == null) {
            containerCode = container.getId();
        }

        String address = container.getString("address");

        int order = sequence != null ? sequence.intValue() : routeMapPoints.size() + 1;
        String title = getString(R.string.route_map_marker_title, order, containerCode);
        String snippet = address != null ? address : "";

        if (fillLevel != null) {
            snippet += " · " + getString(R.string.route_fill_level_format, fillLevel.intValue());
        }

        routeMapPoints.add(new RouteMapPoint(new LatLng(lat, lon), title, snippet));
    }


    private boolean isValidCoordinate(double latitude, double longitude) {
        return !Double.isNaN(latitude)
                && !Double.isNaN(longitude)
                && !Double.isInfinite(latitude)
                && !Double.isInfinite(longitude)
                && latitude >= -90
                && latitude <= 90
                && longitude >= -180
                && longitude <= 180;
    }

    private void drawRouteMap() {

        android.util.Log.d(
                "RouteActivity",
                "Decoded route points: " +
                        decodePolyline(currentEncodedPolyline).size()
        );


        if (!isMapReady || googleMap == null) {
            return;
        }

        googleMap.clear();

        List<LatLng> routePath = decodePolyline(currentEncodedPolyline);

        if (routePath.isEmpty() && routeMapPoints.isEmpty()) {
            return;
        }

        LatLngBounds.Builder boundsBuilder = new LatLngBounds.Builder();
        boolean hasBounds = false;

        PolylineOptions routeLine = new PolylineOptions()
                .width(dp(5))
                .color(Color.parseColor("#475841"))
                .geodesic(false);

        // DRAW THE REAL ROUTE FROM GOOGLE ROUTES API

        if (routePath.size() > 1) {

            for (LatLng point : routePath) {
                routeLine.add(point);
                boundsBuilder.include(point);
                hasBounds = true;
            }

            googleMap.addPolyline(routeLine);

        } else {

            // FALLBACK: DRAW STRAIGHT SEGMENTS IF POLYLINE IS UNAVAILABLE

            if (collectionDepotPosition != null) {
                routeLine.add(collectionDepotPosition);
                boundsBuilder.include(collectionDepotPosition);
                hasBounds = true;
            }

            for (RouteMapPoint point : routeMapPoints) {
                routeLine.add(point.position);
                boundsBuilder.include(point.position);
                hasBounds = true;
            }

            if (collectionDepotPosition != null) {
                routeLine.add(collectionDepotPosition);
            }

            if (routeMapPoints.size() > 1) {
                googleMap.addPolyline(routeLine);
            }
        }

        // ADD THE COLLECTION DEPOT MARKER

        if (collectionDepotPosition != null) {

            String depotTitle = collectionDepotName != null
                    ? collectionDepotName
                    : "Collection depot";

            googleMap.addMarker(new MarkerOptions()
                    .position(collectionDepotPosition)
                    .title(depotTitle)
                    .icon(com.google.android.gms.maps.model.BitmapDescriptorFactory
                            .defaultMarker(
                                    com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_AZURE
                            ))
            );

            boundsBuilder.include(collectionDepotPosition);
            hasBounds = true;
        }

        // ADD CONTAINER MARKERS

        for (RouteMapPoint point : routeMapPoints) {

            googleMap.addMarker(new MarkerOptions()
                    .position(point.position)
                    .title(point.title)
                    .snippet(point.snippet)
            );

            boundsBuilder.include(point.position);
            hasBounds = true;
        }

        // ADJUST CAMERA TO DISPLAY THE COMPLETE ROUTE

        if (hasBounds) {

            LatLngBounds bounds = boundsBuilder.build();

            mapContainer.post(() -> {

                if (googleMap != null
                        && mapContainer.getWidth() > 0
                        && mapContainer.getHeight() > 0) {

                    googleMap.animateCamera(
                            CameraUpdateFactory.newLatLngBounds(
                                    bounds,
                                    dp(50)
                            )
                    );
                }
            });
        }
    }

    private void addStopCard(DocumentSnapshot stop, DocumentSnapshot container) {

        String containerId = stop.getString("containerId");
        String containerCode = container != null
                ? container.getString("containerCode")
                : null;

        String address = container != null
                ? container.getString("address")
                : null;

        if (containerCode == null) {
            containerCode = containerId != null
                    ? containerId
                    : getString(R.string.route_unknown_container);
        }

        Number sequence = getNumber(stop, "sequence");
        Number fillLevel = getNumber(stop, "fillLevelAtPlanning");
        String status = stop.getString("status");
        String priority = stop.getString("priority");
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));

        card.setBackgroundResource(R.drawable.background_register_card);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);

        cardParams.bottomMargin = dp(10);
        card.setLayoutParams(cardParams);

        TextView title = createTextView(
                getString(R.string.route_stop_title, sequence != null ? sequence.intValue() : 0, containerCode),
                15,
                true,
                Color.parseColor("#2C3728")
        );

        card.addView(title);

        if (address != null && !address.isEmpty()) {

            TextView addressText = createTextView(
                    address,
                    13,
                    false,
                    Color.parseColor("#667064")
            );

            LinearLayout.LayoutParams addressParams =
                    new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);

            addressParams.topMargin = dp(5);
            addressText.setLayoutParams(addressParams);
            card.addView(addressText);
        }

        String fillText = fillLevel != null
                ? getString(R.string.route_fill_level_format, fillLevel.intValue())
                : getString(R.string.route_fill_level_unknown);

        String statusText = status != null
                ? status
                : getString(R.string.route_status_unknown);

        String priorityText = priority != null
                ? priority
                : getString(R.string.route_priority_normal);

        TextView details = createTextView(
                fillText + "  |  " + priorityText + "  |  " + statusText,
                12,
                false,
                Color.parseColor("#667064")
        );

        LinearLayout.LayoutParams detailsParams =
                new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);

        detailsParams.topMargin = dp(8);
        details.setLayoutParams(detailsParams);
        card.addView(details);
        routeStopsLayout.addView(card);
    }
    private void findEligibleContainers() {

        if (isSearchingContainers) {
            return;
        }

        int selectedPosition = wasteTypeSpinner.getSelectedItemPosition();

        if (selectedPosition <= 0 || selectedPosition >= WASTE_TYPES.length) {
            showToast(R.string.route_select_waste_type);
            return;
        }

        String wasteType = WASTE_TYPES[selectedPosition];
        isSearchingContainers = true;
        findContainersButton.setEnabled(false);
        candidateContainers.clear();
        candidateContainersLayout.removeAllViews();
        optimizeRouteButton.setEnabled(false);

        db.collection("containers")
                .whereEqualTo("wasteType", wasteType)
                .get()
                .addOnSuccessListener(this, snapshot -> {

                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        Boolean active = document.getBoolean("active");
                        Number fillLevel = getNumber(document, "fillLevel");

                        if (!Boolean.TRUE.equals(active) || fillLevel == null) {
                            continue;
                        }

                        int level = fillLevel.intValue();

                        if (level >= MINIMUM_FILL_LEVEL && level <= 100) {
                            candidateContainers.add(document);
                        }
                    }

                    Collections.sort(
                            candidateContainers,
                            (first, second) -> Integer.compare(getFillLevel(second), getFillLevel(first))
                    );

                    displayCandidateContainers();

                    isSearchingContainers = false;
                    findContainersButton.setEnabled(true);
                })
                .addOnFailureListener(this, error -> {
                    isSearchingContainers = false;
                    findContainersButton.setEnabled(true);
                    showToast(R.string.route_containers_error);
                });
    }


    private void displayCandidateContainers() {

        searchResultsLayout.setVisibility(LinearLayout.VISIBLE);
        emptyRouteLayout.setVisibility(LinearLayout.GONE);
        generatedRouteLayout.setVisibility(LinearLayout.GONE);
        candidateContainersLayout.removeAllViews();

        int total = candidateContainers.size();

        if (candidateContainers.isEmpty()) {
            eligibleContainersText.setText(R.string.route_no_eligible_containers);
            optimizeRouteButton.setEnabled(false);
            return;
        }

        int urgentCount = 0;

        for (DocumentSnapshot document : candidateContainers) {
            int fillLevel = getFillLevel(document);
            if (fillLevel >= URGENT_FILL_LEVEL) {
                urgentCount++;
            }
            addCandidateCard(document);
        }

        eligibleContainersText.setText(getString(R.string.route_search_summary, total, urgentCount));
        optimizeRouteButton.setEnabled(true);
    }

    private void addCandidateCard(DocumentSnapshot document) {

        String containerCode = document.getString("containerCode");

        if (containerCode == null) {
            containerCode = document.getId();
        }

        String address = document.getString("address");
        int fillLevel = getFillLevel(document);
        boolean urgent = fillLevel >= URGENT_FILL_LEVEL;
        LinearLayout card = new LinearLayout(this);

        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackgroundResource(R.drawable.background_register_card);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(10);
        card.setLayoutParams(cardParams);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView codeText = createTextView(containerCode, 15, true, Color.parseColor("#2C3728"));

        LinearLayout.LayoutParams codeParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);

        codeText.setLayoutParams(codeParams);
        TextView priorityText = createTextView(
                urgent
                        ? getString(R.string.route_priority_urgent)
                        : getString(R.string.route_priority_normal),
                11,
                true,
                Color.parseColor(urgent ? "#C58D31" : "#475841")
        );

        header.addView(codeText);
        header.addView(priorityText);
        card.addView(header);

        if (address != null && !address.isEmpty()) {

            TextView addressText = createTextView(
                    address,
                    13,
                    false,
                    Color.parseColor("#667064")
            );

            LinearLayout.LayoutParams addressParams =
                    new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);

            addressParams.topMargin = dp(6);
            addressText.setLayoutParams(addressParams);
            card.addView(addressText);
        }

        TextView fillText = createTextView(
                getString(R.string.route_fill_level_format, fillLevel),
                12,
                true,
                Color.parseColor("#475841")
        );

        LinearLayout.LayoutParams fillParams =
                new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);

        fillParams.topMargin = dp(8);
        fillText.setLayoutParams(fillParams);
        card.addView(fillText);
        candidateContainersLayout.addView(card);
    }
    private void startCurrentRoute() {

        if (currentRouteId == null || !"PLANNED".equals(currentRouteStatus)) {
            return;
        }

        startRouteButton.setEnabled(false);

        db.collection("routes")
                .document(currentRouteId)
                .update("status", "IN_PROGRESS")
                .addOnSuccessListener(this, unused -> {

                    currentRouteStatus = "IN_PROGRESS";
                    routeStatusText.setText(R.string.route_status_in_progress);
                    startRouteButton.setText(R.string.route_collection_in_progress);
                    showToast(R.string.route_started_success);
                })
                .addOnFailureListener(this, error -> {
                    startRouteButton.setEnabled(true);
                    showToast(R.string.route_start_error);
                });
    }
    private void showEmptyRouteState() {

        routeSetupLayout.setVisibility(LinearLayout.VISIBLE);
        searchResultsLayout.setVisibility(LinearLayout.GONE);
        emptyRouteLayout.setVisibility(LinearLayout.VISIBLE);
        generatedRouteLayout.setVisibility(LinearLayout.GONE);
        candidateContainers.clear();
        candidateContainersLayout.removeAllViews();
        routeMapPoints.clear();

        if (isMapReady && googleMap != null) {
            googleMap.clear();
        }

        optimizeRouteButton.setEnabled(false);
        startRouteButton.setEnabled(false);
        routeStopsLayout.removeAllViews();
        routeStopsLayout.addView(noStopsText);
        wasteTypeSpinner.setSelection(0);
    }
    // ROUTES API -> route geometry formatted as Encode Polyline.
    // this function decode this sequence to get the geographic coordinates
    private List<LatLng> decodePolyline(String encoded) {
        List<LatLng> decodedPoints = new ArrayList<>();

        if (encoded == null || encoded.isEmpty()) {
            return decodedPoints;
        }

        int index = 0;
        int length = encoded.length();

        int latitude = 0;
        int longitude = 0;

        while (index < length) {

            int result = 0;
            int shift = 0;
            int value;

            do {
                if (index >= length) {
                    return new ArrayList<>();
                }

                value = encoded.charAt(index++) - 63;

                if (value < 0 || value > 63 || shift > 30) {
                    return new ArrayList<>();
                }

                result |= (value & 0x1f) << shift;
                shift += 5;

            } while (value >= 0x20);

            int deltaLatitude = (result & 1) != 0
                    ? ~(result >> 1)
                    : (result >> 1);

            latitude += deltaLatitude;

            result = 0;
            shift = 0;

            do {
                if (index >= length) {
                    return new ArrayList<>();
                }

                value = encoded.charAt(index++) - 63;

                if (value < 0 || value > 63 || shift > 30) {
                    return new ArrayList<>();
                }

                result |= (value & 0x1f) << shift;
                shift += 5;

            } while (value >= 0x20);

            int deltaLongitude = (result & 1) != 0
                    ? ~(result >> 1)
                    : (result >> 1);

            longitude += deltaLongitude;

            double latitudeValue = latitude / 1E5;
            double longitudeValue = longitude / 1E5;

            if (!isValidCoordinate(latitudeValue, longitudeValue)) {
                return new ArrayList<>();
            }

            decodedPoints.add(
                    new LatLng(latitudeValue, longitudeValue)
            );
        }

        return decodedPoints;
    }

    private Number getNumber(DocumentSnapshot document, String field) {
        Object value = document.get(field);
        if (value instanceof Number) {
            return (Number) value;
        }
        return null;
    }
    private int getFillLevel(DocumentSnapshot document) {
        Number value = getNumber(document, "fillLevel");
        return value != null ? value.intValue() : 0;
    }
    private String getWasteTypeName(String wasteType) {

        if (wasteType == null) {
            return getString(R.string.waste_type_unknown);
        }

        switch (wasteType) {

            case "PAPER_CARTON":
                return getString(R.string.waste_type_paper);

            case "LIGHT_PACKAGING":
                return getString(R.string.waste_type_packaging);

            case "GLASS":
                return getString(R.string.waste_type_glass);

            case "BIOWASTE":
                return getString(R.string.waste_type_biowaste);

            case "RESIDUAL":
                return getString(R.string.waste_type_residual);

            default:
                return wasteType;
        }
    }


    private String formatDuration(long seconds) {

        long totalMinutes = seconds / 60;
        long hours = totalMinutes / 60;
        long minutes = totalMinutes % 60;

        if (hours > 0) {
            return getString(R.string.home_duration_hours_format, hours, minutes);
        }
        return getString(R.string.home_duration_minutes_format, minutes);
    }
    private TextView createTextView(String text, int size, boolean bold, int color) {

        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);

        if (bold) {
            view.setTypeface(null, Typeface.BOLD);
        }

        return view;
    }
    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }
    private void redirectToLogin() {

        auth.signOut();
        isLoadingScreen = false;

        Toast.makeText(this, R.string.home_session_expired, Toast.LENGTH_LONG).show();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
    private void redirectToAdmin() {

        isLoadingScreen = false;
        Intent intent = new Intent(this, AdminHomeActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
    private void showToast(int messageResource) {
        Toast.makeText(this, messageResource, Toast.LENGTH_LONG).show();
    }

    private static class RouteMapPoint {
        private final LatLng position;
        private final String title;
        private final String snippet;
        private RouteMapPoint(LatLng position, String title, String snippet) {
            this.position = position;
            this.title = title;
            this.snippet = snippet;
        }
    }
}
