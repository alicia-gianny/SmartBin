package com.example.smartbin.activities;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.smartbin.R;
import com.example.smartbin.navigation.DriverNavigation;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.Calendar;

public class HomeActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private TextView welcomeName;
    private TextView pendingStops;
    private TextView urgentContainers;
    private TextView routeName;
    private TextView routeWasteType;
    private TextView routeDistance;
    private TextView routeDuration;
    private LinearLayout emptyRouteLayout;
    private LinearLayout routeDetailsLayout;
    private LinearLayout profileButton;
    private LinearLayout navHome;
    private LinearLayout navRoute;
    private LinearLayout navContainers;
    private LinearLayout navHistory;
    private Button consultRouteButton;
    private boolean isLoadingHomeData = false;
    private int pendingHomeRequests = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);
        DriverNavigation.setup(this, R.id.NavHome);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // functions for HomeActivity
        initializeViews();
        setupNavigation();
        showNoRoute();
    }

    private void initializeViews() {

        welcomeName = findViewById(R.id.TextViewWelcomeName);
        pendingStops = findViewById(R.id.TextViewPendingStops);
        urgentContainers = findViewById(R.id.TextViewUrgentContainers);

        routeName = findViewById(R.id.TextViewRouteName);
        routeWasteType = findViewById(R.id.TextViewRouteWasteType);
        routeDistance = findViewById(R.id.TextViewRouteDistance);
        routeDuration = findViewById(R.id.TextViewRouteDuration);

        emptyRouteLayout = findViewById(R.id.LinearLayoutEmptyRoute);
        routeDetailsLayout = findViewById(R.id.LinearLayoutRouteDetails);

        profileButton = findViewById(R.id.ButtonProfile);

        navHome = findViewById(R.id.NavHome);
        navRoute = findViewById(R.id.NavRoute);
        navContainers = findViewById(R.id.NavContainers);
        navHistory = findViewById(R.id.NavHistory);

        consultRouteButton = findViewById(R.id.ButtonConsultRoute);

        findViewById(R.id.ButtonOpenSimulation).setOnClickListener(v -> {
            Intent intent = new Intent(HomeActivity.this, SimulationActivity.class);
            startActivity(intent);
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        loadHomeData();
    }

    private void setupNavigation() {
        profileButton.setOnClickListener(v -> navigateTo(ProfileActivity.class));
        navHome.setOnClickListener(v -> loadHomeData());
        navRoute.setOnClickListener(v -> navigateTo(RouteActivity.class));
        navContainers.setOnClickListener(v -> navigateTo(ContainersActivity.class));
        navHistory.setOnClickListener(v -> navigateTo(HistoryActivity.class));
        consultRouteButton.setOnClickListener(v -> navigateTo(RouteActivity.class));
    }

    private void loadHomeData() {

        if (isLoadingHomeData) {
            return;
        }

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            redirectToLogin(getString(R.string.home_session_expired));
            return;
        }

        isLoadingHomeData = true;

        String userId = user.getUid();

        db.collection("users")
                .document(userId)
                .get()
                .addOnSuccessListener(this, document -> {

                    if (!document.exists()) {
                        redirectToLogin(getString(R.string.home_profile_missing));
                        return;
                    }

                    Boolean active = document.getBoolean("active");
                    String role = document.getString("role");

                    if (!Boolean.TRUE.equals(active)) {
                        redirectToLogin(getString(R.string.home_account_inactive));
                        return;
                    }

                    if ("admin".equals(role)) {
                        redirectToAdmin();
                        return;
                    }

                    if (!"driver".equals(role)) {
                        redirectToLogin(getString(R.string.home_invalid_role));
                        return;
                    }

                    String firstName = document.getString("firstName");
                    displayWelcomeMessage(firstName);
                    loadCurrentRoute(userId);
                })
                .addOnFailureListener(this, error -> {
                    isLoadingHomeData = false;
                    Toast.makeText(this, R.string.home_profile_error, Toast.LENGTH_LONG).show();
                });
    }

    private void displayWelcomeMessage(String firstName) {

        if (firstName == null || firstName.trim().isEmpty()) {
            welcomeName.setText(R.string.home_welcome_default);
            return;
        }
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        int greetingResource;

        if (hour < 12) {
            greetingResource = R.string.home_greeting_morning;
        } else if (hour < 18) {
            greetingResource = R.string.home_greeting_afternoon;
        } else {
            greetingResource = R.string.home_greeting_evening;
        }

        welcomeName.setText(getString(greetingResource, firstName));
    }

    private void loadCurrentRoute(String userId) {

        db.collection("routes")
                .whereEqualTo("driverId", userId)
                .get()
                .addOnSuccessListener(this, snapshot -> {

                    DocumentSnapshot currentRoute =
                            findCurrentRoute(snapshot);

                    if (currentRoute == null) {
                        showNoRoute();
                        isLoadingHomeData = false;
                        return;
                    }

                    displayRoute(currentRoute);
                    String routeId = currentRoute.getId();
                    String wasteType = currentRoute.getString("wasteType");

                    pendingHomeRequests = 1;

                    loadPendingStops(routeId);

                    if (wasteType != null && !wasteType.isEmpty()) {
                        pendingHomeRequests++;
                        loadUrgentContainers(wasteType);
                    } else {
                        urgentContainers.setText("—");
                    }

                })
                .addOnFailureListener(this, error -> {
                    isLoadingHomeData = false;
                    Toast.makeText(this, R.string.home_route_error, Toast.LENGTH_LONG).show();
                });
    }

    private DocumentSnapshot findCurrentRoute(QuerySnapshot snapshot) {

        DocumentSnapshot selectedRoute = null;

        int bestPriority = 0;
        long bestDate = Long.MIN_VALUE;

        for (DocumentSnapshot document : snapshot.getDocuments()) {

            String status = document.getString("status");

            int priority = getRoutePriority(status);

            if (priority == 0) {
                continue;
            }

            Timestamp timestamp = document.getTimestamp("date");

            long routeDate = timestamp != null
                    ? timestamp.toDate().getTime()
                    : 0L;

            if (priority > bestPriority ||
                    (priority == bestPriority && routeDate > bestDate)) {

                selectedRoute = document;
                bestPriority = priority;
                bestDate = routeDate;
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

    private void displayRoute(DocumentSnapshot document) {

        emptyRouteLayout.setVisibility(LinearLayout.GONE);
        routeDetailsLayout.setVisibility(LinearLayout.VISIBLE);

        String name = document.getString("routeName");

        if (name == null || name.trim().isEmpty()) {
            name = getString(R.string.home_route_fallback, document.getId());
        }

        routeName.setText(name);

        String wasteType = document.getString("wasteType");

        routeWasteType.setText(getString(R.string.home_collection_type_format, getWasteTypeName(wasteType)));

        Number distance = getNumber(document, "totalDistance");
        Number duration = getNumber(document, "estimatedDuration");

        if (distance != null) {
            double distanceKm = distance.doubleValue() / 1000.0;
            routeDistance.setText(getString(R.string.home_distance_value, distanceKm));
        } else {
            routeDistance.setText("—");
        }

        if (duration != null) {
            routeDuration.setText(formatDuration(duration.longValue()));
        } else {
            routeDuration.setText("—");
        }
        consultRouteButton.setText(R.string.home_view_route);
    }

    private Number getNumber(
            DocumentSnapshot document,
            String field) {

        Object value = document.get(field);

        if (value instanceof Number) {
            return (Number) value;
        }
        return null;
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

    private void loadPendingStops(String routeId) {

        db.collection("routes")
                .document(routeId)
                .collection("stops")
                .whereEqualTo("status", "PENDING")
                .get()
                .addOnSuccessListener(this, snapshot -> {
                    pendingStops.setText(String.valueOf(snapshot.size()));
                    finishHomeRequest();
                })
                .addOnFailureListener(this, error -> {
                    pendingStops.setText("—");
                    Toast.makeText(this, R.string.home_stops_error, Toast.LENGTH_SHORT).show();
                    finishHomeRequest();
                });
    }

    private void loadUrgentContainers(String wasteType) {

        db.collection("containers")
                .whereEqualTo("wasteType", wasteType)
                .get()
                .addOnSuccessListener(this, snapshot -> {

                    int urgentCount = 0;

                    for (DocumentSnapshot document : snapshot.getDocuments()) {

                        Boolean active = document.getBoolean("active");
                        Number fillLevel = getNumber(document, "fillLevel");

                        if (Boolean.TRUE.equals(active)
                                && fillLevel != null
                                && fillLevel.intValue() >= 65) {
                            urgentCount++;
                        }
                    }

                    urgentContainers.setText(
                            String.valueOf(urgentCount)
                    );

                    finishHomeRequest();
                })
                .addOnFailureListener(this, error -> {
                    urgentContainers.setText("—");
                    Toast.makeText(this, R.string.home_containers_error, Toast.LENGTH_SHORT).show();
                    finishHomeRequest();
                });
    }

    private void finishHomeRequest() {
        pendingHomeRequests--;
        if (pendingHomeRequests <= 0) {
            isLoadingHomeData = false;
        }
    }

    private void showNoRoute() {
        emptyRouteLayout.setVisibility(LinearLayout.VISIBLE);
        routeDetailsLayout.setVisibility(LinearLayout.GONE);
        pendingStops.setText("0");
        urgentContainers.setText("—");
        consultRouteButton.setText(R.string.home_plan_route);
    }

    private void navigateTo(Class<?> destination) {
        Intent intent = new Intent(this, destination);
        startActivity(intent);
    }

    private void redirectToLogin(String message) {
        auth.signOut();
        isLoadingHomeData = false;
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();

        Intent intent = new Intent(this, LoginActivity.class);

        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);

        startActivity(intent);
        finish();
    }

    private void redirectToAdmin() {
        isLoadingHomeData = false;
        Intent intent = new Intent(this, AdminHomeActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
