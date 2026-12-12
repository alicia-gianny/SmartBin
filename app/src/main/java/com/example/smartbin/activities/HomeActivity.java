package com.example.smartbin.activities;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.smartbin.R;
import com.example.smartbin.models.HomeDashboard;
import com.example.smartbin.navigation.DriverNavigation;
import com.example.smartbin.services.AuthService;
import com.example.smartbin.services.HomeService;

import java.util.Calendar;

public class HomeActivity extends AppCompatActivity {

    private AuthService authService;
    private HomeService homeService;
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        authService = new AuthService();
        homeService = new HomeService();

        DriverNavigation.setup(this, R.id.NavHome);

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
            Intent intent = new Intent(HomeActivity.this, SimulationActivity.class);startActivity(intent);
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

        if (authService.getCurrentUser() == null) {
            redirectToLogin(getString(R.string.home_session_expired));
            return;
        }

        isLoadingHomeData = true;

        String userId = authService.getCurrentUser().getUid();

        homeService.loadDashboard(userId, new HomeService.HomeCallback() {

                    @Override
                    public void onSuccess(HomeDashboard dashboard) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        isLoadingHomeData = false;
                        displayDashboard(dashboard);
                    }

                    @Override
                    public void onFailure(String errorCode, Exception error) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        isLoadingHomeData = false;
                        handleHomeError(errorCode);
                    }
                }
        );
    }

    private void displayDashboard(HomeDashboard dashboard) {

        displayWelcomeMessage(dashboard.getFirstName());
        HomeDashboard.RouteInfo route = dashboard.getCurrentRoute();

        if (route == null) {
            showNoRoute();
            return;
        }

        displayRoute(route);

        Integer pendingCount = dashboard.getPendingStops();
        Integer urgentCount = dashboard.getUrgentContainers();

        pendingStops.setText(
                pendingCount != null
                        ? String.valueOf(pendingCount)
                        : "—"
        );

        urgentContainers.setText(
                urgentCount != null
                        ? String.valueOf(urgentCount)
                        : "—"
        );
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

    private void displayRoute(HomeDashboard.RouteInfo route) {
        emptyRouteLayout.setVisibility(LinearLayout.GONE);
        routeDetailsLayout.setVisibility(LinearLayout.VISIBLE);
        String name = route.getRouteName();
        if (name == null || name.trim().isEmpty()) {
            name = getString(R.string.home_route_fallback, route.getRouteId());
        }

        routeName.setText(name);
        routeWasteType.setText(getString(R.string.home_collection_type_format, getWasteTypeName(route.getWasteType())));

        Number distance = route.getTotalDistance();
        Number duration = route.getEstimatedDuration();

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

    private void showNoRoute() {
        emptyRouteLayout.setVisibility(LinearLayout.VISIBLE);
        routeDetailsLayout.setVisibility(LinearLayout.GONE);
        pendingStops.setText("0");
        urgentContainers.setText("—");
        consultRouteButton.setText(R.string.home_plan_route);
    }

    private void handleHomeError(String errorCode) {

        if (HomeService.ADMIN_ROLE.equals(errorCode)) {
            redirectToAdmin();
            return;
        }

        if (HomeService.PROFILE_NOT_FOUND.equals(errorCode)) {
            redirectToLogin(getString(R.string.home_profile_missing));
            return;
        }

        if (HomeService.ACCOUNT_INACTIVE.equals(errorCode)) {
            redirectToLogin(getString(R.string.home_account_inactive));
            return;
        }

        if (HomeService.INVALID_ROLE.equals(errorCode)) {
            redirectToLogin(getString(R.string.home_invalid_role));
            return;
        }

        Toast.makeText(
                this,
                R.string.home_profile_error,
                Toast.LENGTH_LONG
        ).show();
    }

    private void navigateTo(Class<?> destination) {
        Intent intent = new Intent(this, destination);
        startActivity(intent);
    }

    private void redirectToLogin(String message) {
        authService.signOut();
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
