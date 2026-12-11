package com.example.smartbin.activities;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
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

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class HistoryActivity extends AppCompatActivity {
    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private LinearLayout profileButton;
    private LinearLayout historyRoutesLayout;
    private TextView historyCountText;
    private TextView historyEmptyText;
    private ProgressBar historyProgressBar;
    private String currentUserId;

    private boolean isLoadingHistory = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        initializeViews();
        setupNavigation();
    }

    @Override
    protected void onStart() {
        super.onStart();
        verifyUserAndLoadHistory();
    }

    private void initializeViews() {
        profileButton = findViewById(R.id.ButtonProfile);
        historyRoutesLayout = findViewById(R.id.LinearLayoutHistoryRoutes);
        historyCountText = findViewById(R.id.TextViewHistoryCount);
        historyEmptyText = findViewById(R.id.TextViewHistoryEmpty);
        historyProgressBar = findViewById(R.id.ProgressBarHistory);
    }
    private void setupNavigation() {
        DriverNavigation.setup(this, R.id.NavHistory);
        profileButton.setOnClickListener(v -> {
            Intent intent = new Intent(HistoryActivity.this, ProfileActivity.class);
            startActivity(intent);
        });
    }

    private void verifyUserAndLoadHistory() {
        if (isLoadingHistory) {
            return;
        }

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            redirectToLogin();
            return;
        }

        currentUserId = user.getUid();
        isLoadingHistory = true;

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
                        Intent intent = new Intent(this, AdminHomeActivity.class);
                        startActivity(intent);
                        finish();
                        return;
                    }

                    if (!"driver".equals(role)) {
                        redirectToLogin();
                        return;
                    }

                    loadDriverHistory(currentUserId);
                })
                .addOnFailureListener(this, error -> {
                    isLoadingHistory = false;
                    Toast.makeText(this, R.string.history_load_error, Toast.LENGTH_LONG).show();
                });
    }

    private void loadDriverHistory(String userId) {
        historyProgressBar.setVisibility(ProgressBar.VISIBLE);
        historyEmptyText.setVisibility(TextView.GONE);
        historyRoutesLayout.removeAllViews();

        // Retrieve only the authenticated driver's routes.
        db.collection("routes")
                .whereEqualTo("driverId", userId)
                .get()
                .addOnSuccessListener(this, snapshot -> {

                    List<DocumentSnapshot> historyRoutes = new ArrayList<>();

                    // Keep completed and cancelled routes only.
                    for (DocumentSnapshot document :
                            snapshot.getDocuments()) {
                        String status = document.getString("status");

                        if ("COMPLETED".equals(status) || "CANCELLED".equals(status)) {
                            historyRoutes.add(document);
                        }
                    }
                    // Most recent completed/cancelled routes first.
                    Collections.sort(historyRoutes,
                            (first, second) ->
                                    Long.compare(getHistoryDate(second), getHistoryDate(first))
                    );

                    historyProgressBar.setVisibility(ProgressBar.GONE);
                    isLoadingHistory = false;
                    historyCountText.setText(getString(R.string.history_count_format, historyRoutes.size()));

                    if (historyRoutes.isEmpty()) {
                        historyEmptyText.setVisibility(TextView.VISIBLE);
                        return;
                    }

                    historyEmptyText.setVisibility(TextView.GONE);

                    for (DocumentSnapshot document : historyRoutes) {
                        addHistoryCard(document);
                    }
                })
                .addOnFailureListener(this, error -> {
                    historyProgressBar.setVisibility(ProgressBar.GONE);
                    isLoadingHistory = false;
                    historyEmptyText.setVisibility(TextView.VISIBLE);
                    historyEmptyText.setText(R.string.history_load_error);
                    Toast.makeText(this, R.string.history_load_error, Toast.LENGTH_LONG).show();
                });
    }

    private void addHistoryCard(DocumentSnapshot document) {
        String routeId = document.getId();
        String routeName = document.getString("routeName");

        if (routeName == null || routeName.trim().isEmpty()) {
            routeName = getString(R.string.home_route_fallback, routeId);
        }

        String status = document.getString("status");

        String wasteType = getWasteTypeName(document.getString("wasteType"));

        Number distance = getNumber(document, "totalDistance");
        Number stopCount = getNumber(document, "stopCount");
        LinearLayout card = new LinearLayout(this);

        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackgroundResource(R.drawable.background_register_card);
        card.setElevation(dp(2));

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.bottomMargin = dp(12);
        card.setLayoutParams(cardParams);

        // Route name and status
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView nameText = createTextView(routeName, 15, true, Color.parseColor("#2C3728"));

        header.addView(nameText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        boolean completed = "COMPLETED".equals(status);

        TextView statusText = createTextView(
                getString(completed ? R.string.route_status_completed : R.string.route_status_cancelled),
                11,
                true,
                Color.parseColor(completed ? "#475841" : "#A94442")
        );

        header.addView(statusText);
        card.addView(header);

        // Waste type
        TextView typeText = createTextView(wasteType, 13, false, Color.parseColor("#667064"));

        LinearLayout.LayoutParams typeParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        typeParams.topMargin = dp(7);

        card.addView(typeText, typeParams);

        // Distance and number of stops
        String distanceText = distance != null ? String.format(
                Locale.getDefault(),
                "%.1f km",
                distance.doubleValue() / 1000.0
        )
                : "—";

        String stopsText = stopCount != null
                ? String.valueOf(stopCount.intValue())
                : "—";

        TextView metricsText = createTextView(
                getString(R.string.history_metrics_format, distanceText, stopsText),
                13,
                true,
                Color.parseColor("#2C3728")
        );

        LinearLayout.LayoutParams metricsParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        metricsParams.topMargin = dp(12);

        card.addView(metricsText, metricsParams);

        // Creation date
        Timestamp creationDate = document.getTimestamp("date");
        TextView createdText = createTextView(
                getString(R.string.history_created_format, formatTimestamp(creationDate)),
                12,
                false,
                Color.parseColor("#667064")
        );

        LinearLayout.LayoutParams createdParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        createdParams.topMargin = dp(8);
        card.addView(createdText, createdParams);

        // Completion or cancellation date

        Timestamp eventDate;

        if (completed) {
            eventDate = document.getTimestamp("completedAt");
        } else {
            eventDate = document.getTimestamp("cancelledAt");
        }

        int eventLabel = completed
                ? R.string.history_completed_format
                : R.string.history_cancelled_format;

        TextView eventText = createTextView(
                getString(eventLabel, formatTimestamp(eventDate)),
                12,
                true,
                Color.parseColor(
                        completed ? "#475841" : "#A94442"
                )
        );

        LinearLayout.LayoutParams eventParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        eventParams.topMargin = dp(5);
        card.addView(eventText, eventParams);
        historyRoutesLayout.addView(card);
    }

    private long getHistoryDate(DocumentSnapshot document) {
        String status = document.getString("status");
        Timestamp timestamp = "COMPLETED".equals(status)
                ? document.getTimestamp("completedAt")
                : document.getTimestamp("cancelledAt");

        // Fall back to the creation date for older records.
        if (timestamp == null) {
            timestamp = document.getTimestamp("date");
        }

        return timestamp != null
                ? timestamp.toDate().getTime()
                : 0L;
    }

    private String formatTimestamp(Timestamp timestamp) {
        if (timestamp == null) {
            return getString(R.string.history_date_unavailable);
        }
        SimpleDateFormat formatter = new SimpleDateFormat(
                "dd/MM/yyyy HH:mm",
                Locale.getDefault()
        );
        return formatter.format(timestamp.toDate());
    }
    private Number getNumber(
            DocumentSnapshot document,
            String field
    ) {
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
        return (int) (
                value * getResources()
                        .getDisplayMetrics()
                        .density
        );
    }

    private void redirectToLogin() {
        auth.signOut();
        isLoadingHistory = false;
        Toast.makeText(this, R.string.home_session_expired, Toast.LENGTH_LONG).show();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}