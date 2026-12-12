package com.example.smartbin.activities;

import com.example.smartbin.models.Route;
import com.example.smartbin.models.RouteStop;
import com.example.smartbin.services.RouteExecutionService;
import com.example.smartbin.adapters.RouteAdapter;
import com.example.smartbin.models.RouteDashboard;
import com.example.smartbin.services.RouteService;
import com.example.smartbin.services.RouteOptimizationService;
import com.example.smartbin.models.RouteMapPoint;
import com.example.smartbin.services.RouteMapService;

import com.example.smartbin.R;
import com.example.smartbin.navigation.DriverNavigation;
import com.google.firebase.functions.FirebaseFunctionsException;

import java.util.Map;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import android.widget.FrameLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import android.app.AlertDialog;

public class RouteActivity extends AppCompatActivity implements OnMapReadyCallback {

    private RouteService routeService;
    private RouteOptimizationService routeOptimizationService;
    private RouteExecutionService routeExecutionService;
    private RouteMapService routeMapService;
    private RouteAdapter routeAdapter;
    private boolean isOptimizingRoute = false;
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
    private Button completeRouteButton;
    private Button cancelRouteButton;
    private Button simulateCollectionButton;
    private Button simulateIncidentButton;
    private boolean isProcessingRouteAction = false;
    private boolean hasPendingStops = false;
    private boolean allStopsResolved = false;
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

        routeService = new RouteService();
        routeOptimizationService = new RouteOptimizationService();
        routeExecutionService = new RouteExecutionService();
        routeMapService = new RouteMapService(this);
        routeAdapter = new RouteAdapter(this);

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
        completeRouteButton = findViewById(R.id.ButtonCompleteRoute);
        cancelRouteButton = findViewById(R.id.ButtonCancelRoute);
        simulateCollectionButton = findViewById(R.id.ButtonSimulateCollection);
        simulateIncidentButton = findViewById(R.id.ButtonSimulateIncident);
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
        simulateCollectionButton.setOnClickListener(v -> simulateNextCollection());
        simulateIncidentButton.setOnClickListener(v -> simulateNextIncident());
        completeRouteButton.setOnClickListener(v -> completeCurrentRoute());
        cancelRouteButton.setOnClickListener(v -> cancelCurrentRoute());
    }
    private void loadCurrentRoute(String userId) {
        routeService.loadCurrentRoute(userId, new RouteService.RouteCallback() {
            @Override
            public void onSuccess(RouteDashboard dashboard) {
                if (dashboard == null || !dashboard.hasRoute()) {
                    showEmptyRouteState();
                    isLoadingScreen = false;
                    return;
                }
                Route currentRoute = dashboard.getCurrentRoute();
                displayCurrentRoute(currentRoute);
                displayRouteStops(dashboard.getStops());

                isLoadingScreen = false;
            }

            @Override
            public void onFailure(String errorCode, Exception error) {
                isLoadingScreen = false;
                showToast(R.string.route_load_error);
                android.util.Log.e(
                        "RouteActivity",
                        "Error loading current route: " + errorCode,
                        error
                );
            }
        });
    }
    private void displayCurrentRoute(Route route) {
        currentRouteId = route.getRouteId();
        currentRouteStatus = route.getStatus();
        currentEncodedPolyline = route.getEncodedPolyline();
        collectionDepotName = route.getDepotName();

        Double depotLatitude = route.getDepotLatitude();
        Double depotLongitude = route.getDepotLongitude();

        if (depotLatitude != null && depotLongitude != null && isValidCoordinate(depotLatitude, depotLongitude)) {
            collectionDepotPosition = new LatLng(depotLatitude, depotLongitude);
        } else {
            collectionDepotPosition = null;
        }

        routeSetupLayout.setVisibility(LinearLayout.GONE);
        searchResultsLayout.setVisibility(LinearLayout.GONE);
        emptyRouteLayout.setVisibility(LinearLayout.GONE);
        generatedRouteLayout.setVisibility(LinearLayout.VISIBLE);

        String name = route.getRouteName();

        if (name == null || name.trim().isEmpty()) {
            name = getString(R.string.home_route_fallback, currentRouteId);
        }

        routeNameText.setText(name);

        routeStatusText.setText("IN_PROGRESS".equals(currentRouteStatus)
                        ? R.string.route_status_in_progress
                        : R.string.route_status_planned
        );

        routeWasteTypeText.setText(getString(R.string.route_collection_type_format,
                getWasteTypeName(route.getWasteType())));

        Number distance = route.getTotalDistance();
        Number duration = route.getEstimatedDuration();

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

        updateRouteActionButtons();
    }

    private void displayRouteStops(List<RouteStop> stops) {

        routeStopsLayout.removeAllViews();
        routeMapPoints.clear();

        hasPendingStops = false;
        allStopsResolved = stops != null && !stops.isEmpty();

        if (stops == null || stops.isEmpty()) {
            updateRouteActionButtons();
            routeStopCountText.setText("0");
            routeStopsLayout.addView(noStopsText);
            drawRouteMap();
            return;
        }

        routeStopCountText.setText(String.valueOf(stops.size()));

        for (RouteStop stop : stops) {
            if ("PENDING".equals(stop.getStatus())) {
                hasPendingStops = true;
            }
            if (!"COLLECTED".equals(stop.getStatus()) && !"INCIDENT".equals(stop.getStatus())) {
                allStopsResolved = false;
            }

            addStopCard(stop);
            addMapPoint(stop);
        }

        updateRouteActionButtons();
        drawRouteMap();
    }
    private void addMapPoint(RouteStop stop) {

        Double latitude = stop.getEffectiveLatitude();
        Double longitude = stop.getEffectiveLongitude();

        if (latitude == null || longitude == null) {
            return;
        }
        if (!isValidCoordinate(latitude, longitude)) {
            return;
        }

        int order = stop.getSequence();

        String containerCode = stop.getEffectiveContainerCode();
        String title = getString(R.string.route_map_marker_title, order, containerCode);
        String address = stop.getEffectiveAddress();
        String snippet = address != null ? address : "";
        Number fillLevel = stop.getEffectiveFillLevel();

        if (fillLevel != null) {
            snippet += " · " + getString(R.string.route_fill_level_format, fillLevel.intValue());
        }

        routeMapPoints.add(new RouteMapPoint(order, new LatLng(latitude, longitude), title, snippet));
    }
    private void addStopCard(RouteStop stop) {
        routeStopsLayout.addView(routeAdapter.createStopCard(stop));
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

        routeOptimizationService.generateOptimizedRoute(wasteType, new RouteOptimizationService.OptimizationCallback() {

                @Override
                public void onSuccess() {
                    isOptimizingRoute = false;
                    findContainersButton.setEnabled(true);
                    showToast(R.string.route_optimization_success);
                    loadCurrentRoute(currentUserId);
                }

                @Override
                public void onFailure(Exception error) {
                    isOptimizingRoute = false;
                    optimizeRouteButton.setEnabled(true);
                    findContainersButton.setEnabled(true);

                    String message = error.getMessage();

                    if (error instanceof FirebaseFunctionsException) {
                        FirebaseFunctionsException functionError = (FirebaseFunctionsException) error;
                        message = functionError.getMessage();
                    }

                    Toast.makeText(RouteActivity.this,
                            message != null
                                    ? message
                                    : getString(R.string.route_action_error), Toast.LENGTH_LONG).show();

                    android.util.Log.e("RouteActivity", "Route optimization failed.", error);
                }
        });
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
        if (!isMapReady || googleMap == null) {
            return;
        }
        routeMapService.drawRoute(googleMap, mapContainer, currentEncodedPolyline,
                collectionDepotPosition, collectionDepotName, routeMapPoints);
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
        int fillLevel = getFillLevel(document);
        candidateContainersLayout.addView(routeAdapter.createCandidateCard(document, fillLevel, URGENT_FILL_LEVEL));
    }
    private void startCurrentRoute() {
        processRouteAction("START");
    }
    private void simulateNextCollection() {
        processRouteAction("COLLECTED");
    }
    private void simulateNextIncident() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.route_incident_title)
                .setMessage(R.string.route_incident_confirmation)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(
                        R.string.route_simulate_incident,
                        (dialog, which) -> processRouteAction("INCIDENT")).show();
    }
    private void cancelCurrentRoute() {

        new AlertDialog.Builder(this)
                .setTitle(R.string.route_cancel_title)
                .setMessage(R.string.route_cancel_confirmation)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(
                        R.string.route_cancel_action,
                        (dialog, which) ->
                                processRouteAction("CANCEL")
                )
                .show();
    }
    private void completeCurrentRoute() {

        if (!allStopsResolved) {
            showToast(R.string.route_pending_stops_warning);
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle(R.string.route_complete_title)
                .setMessage(R.string.route_complete_confirmation)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(
                        R.string.route_complete_action,
                        (dialog, which) ->
                                processRouteAction("COMPLETE")
                )
                .show();
    }

    private void processRouteAction(String action) {
        if (isProcessingRouteAction || currentRouteId == null || currentUserId == null) {
            return;
        }

        isProcessingRouteAction = true;
        updateRouteActionButtons();

        RouteExecutionService.ExecutionCallback callback =
                new RouteExecutionService.ExecutionCallback() {
                    @Override
                    public void onSuccess(Map<String, Object> response) {

                        isProcessingRouteAction = false;

                        String containerCode = response.get("containerCode") != null
                                ? response.get("containerCode").toString()
                                : "";

                        switch (action) {

                            case "START":
                                showToast(R.string.route_started_success);
                                break;
                            case "COLLECTED":
                                Toast.makeText(RouteActivity.this,
                                        getString(R.string.route_simulation_collected, containerCode),
                                        Toast.LENGTH_LONG).show();
                                break;
                            case "INCIDENT":
                                Toast.makeText(RouteActivity.this,
                                        getString(R.string.route_simulation_incident, containerCode),
                                        Toast.LENGTH_LONG).show();
                                break;
                            case "COMPLETE":
                                showToast(R.string.route_completed_success);
                                break;
                            case "CANCEL":
                                showToast(R.string.route_cancelled_success);
                                break;
                        }

                        loadCurrentRoute(currentUserId);
                    }

                    @Override
                    public void onFailure(Exception error) {

                        isProcessingRouteAction = false;
                        updateRouteActionButtons();

                        String message = error.getMessage();

                        Toast.makeText(RouteActivity.this,
                                message != null
                                        ? message
                                        : getString(R.string.route_action_error), Toast.LENGTH_LONG).show();
                        android.util.Log.e("RouteActivity", "Route execution failed: " + action, error);
                    }
                };

        switch (action) {
            case "START":
                routeExecutionService.startRoute(currentRouteId, callback);
                break;
            case "COLLECTED":
                routeExecutionService.collectNextStop(currentRouteId, callback);
                break;
            case "INCIDENT":
                routeExecutionService.recordIncident(currentRouteId, callback);
                break;
            case "COMPLETE":
                routeExecutionService.completeRoute(currentRouteId, callback);
                break;
            case "CANCEL":
                routeExecutionService.cancelRoute(currentRouteId, callback);
                break;
            default:
                isProcessingRouteAction = false;
                updateRouteActionButtons();
                break;
        }
    }

    private void showEmptyRouteState() {
        routeSetupLayout.setVisibility(LinearLayout.VISIBLE);
        searchResultsLayout.setVisibility(LinearLayout.GONE);
        emptyRouteLayout.setVisibility(LinearLayout.VISIBLE);
        generatedRouteLayout.setVisibility(LinearLayout.GONE);
        candidateContainers.clear();
        candidateContainersLayout.removeAllViews();
        routeMapPoints.clear();
        currentRouteId = null;
        currentRouteStatus = null;
        currentEncodedPolyline = null;
        collectionDepotPosition = null;
        collectionDepotName = null;
        hasPendingStops = false;
        allStopsResolved = false;
        isProcessingRouteAction = false;
        startRouteButton.setVisibility(View.GONE);
        simulateCollectionButton.setVisibility(View.GONE);
        simulateIncidentButton.setVisibility(View.GONE);
        completeRouteButton.setVisibility(View.GONE);
        cancelRouteButton.setVisibility(View.GONE);

        if (isMapReady && googleMap != null) {
            routeMapService.clearMap(googleMap);
        }

        optimizeRouteButton.setEnabled(false);
        startRouteButton.setEnabled(false);
        routeStopsLayout.removeAllViews();
        routeStopsLayout.addView(noStopsText);
        wasteTypeSpinner.setSelection(0);
    }
    private void updateRouteActionButtons() {
        boolean isPlanned = "PLANNED".equals(currentRouteStatus);
        boolean isInProgress = "IN_PROGRESS".equals(currentRouteStatus);
        startRouteButton.setVisibility(isPlanned ? View.VISIBLE : View.GONE);
        startRouteButton.setEnabled(isPlanned && !isProcessingRouteAction);
        simulateCollectionButton.setVisibility(isInProgress ? View.VISIBLE : View.GONE);
        simulateCollectionButton.setEnabled(isInProgress && hasPendingStops && !isProcessingRouteAction);
        simulateIncidentButton.setVisibility(isInProgress ? View.VISIBLE : View.GONE);
        simulateIncidentButton.setEnabled(isInProgress && hasPendingStops && !isProcessingRouteAction);
        completeRouteButton.setVisibility(isInProgress ? View.VISIBLE : View.GONE);
        completeRouteButton.setEnabled(isInProgress && allStopsResolved && !isProcessingRouteAction);
        cancelRouteButton.setVisibility((isPlanned || isInProgress) ? View.VISIBLE : View.GONE);
        cancelRouteButton.setEnabled((isPlanned || isInProgress) && !isProcessingRouteAction);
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
}