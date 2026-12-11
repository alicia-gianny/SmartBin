package com.example.smartbin.activities;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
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

public class ContainersActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private LinearLayout profileButton;
    private LinearLayout containerListLayout;
    private Spinner wasteTypeSpinner;
    private Button refreshButton;
    private TextView containerCountText;
    private TextView emptyContainersText;
    private ProgressBar containersProgressBar;
    private String currentUserId;
    private boolean isLoadingContainers = false;
    private boolean isDataLoaded = false;
    private final List<DocumentSnapshot> containers = new ArrayList<>();
    private static final String[] WASTE_TYPES = {null, "PAPER_CARTON", "LIGHT_PACKAGING", "GLASS", "BIOWASTE", "RESIDUAL"};
    private static final int URGENT_FILL_LEVEL = 65;
    private static final int NORMAL_FILL_LEVEL = 30;
    private boolean isUserVerified = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_containers);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        initializeViews();
        setupNavigation();
        setupFilter();
        setupButtons();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!isUserVerified) {
            verifyUser();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isUserVerified && currentUserId != null) {
            loadContainers();
        }
    }

    private void initializeViews() {
        profileButton = findViewById(R.id.ButtonProfile);
        containerListLayout = findViewById(R.id.LinearLayoutContainerList);
        wasteTypeSpinner = findViewById(R.id.SpinnerContainerWasteType);
        refreshButton = findViewById(R.id.ButtonRefreshContainers);
        containerCountText = findViewById(R.id.TextViewContainersCount);
        emptyContainersText = findViewById(R.id.TextViewContainersEmpty);
        containersProgressBar = findViewById(R.id.ProgressBarContainers);
    }
    private void setupNavigation() {
        DriverNavigation.setup(this, R.id.NavContainers);
        profileButton.setOnClickListener(v -> {
            Intent intent = new Intent(ContainersActivity.this, ProfileActivity.class);
            startActivity(intent);
        });
    }

    private void setupFilter() {
        wasteTypeSpinner.setOnItemSelectedListener(
            new android.widget.AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                    if (isDataLoaded) {
                        displayContainers();
                    }
                }
                @Override
                public void onNothingSelected(android.widget.AdapterView<?> parent) {
                }
            }
        );
    }

    private void setupButtons() {
        refreshButton.setOnClickListener(v -> {
            if (isLoadingContainers) {
                return;
            }
            loadContainers();
        });
    }

    private void verifyUser() {

        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            redirectToLogin();
            return;
        }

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

                        Intent intent = new Intent(
                                this,
                                AdminHomeActivity.class
                        );

                        startActivity(intent);
                        finish();
                        return;
                    }

                    if (!"driver".equals(role)) {
                        redirectToLogin();
                        return;
                    }

                    isUserVerified = true;
                    loadContainers();
                })
                .addOnFailureListener(this, error -> {

                    Toast.makeText(
                            this,
                            R.string.containers_load_error,
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void loadContainers() {
        if (isLoadingContainers || currentUserId == null) {
            return;
        }
        isLoadingContainers = true;
        containersProgressBar.setVisibility(View.VISIBLE);
        refreshButton.setEnabled(false);
        emptyContainersText.setVisibility(View.GONE);
        containerListLayout.removeAllViews();

        db.collection("containers")
                .whereEqualTo("active", true)
                .get()
                .addOnSuccessListener(this, snapshot -> {

                    containers.clear();
                    containers.addAll(snapshot.getDocuments());

                    // Sort containers by container code.
                    Collections.sort(
                            containers,
                            (first, second) ->
                                    getContainerCode(first)
                                            .compareToIgnoreCase(
                                                    getContainerCode(second)
                                            )
                    );

                    isDataLoaded = true;
                    isLoadingContainers = false;
                    containersProgressBar.setVisibility(View.GONE);
                    refreshButton.setEnabled(true);
                    displayContainers();
                })
                .addOnFailureListener(this, error -> {
                    isLoadingContainers = false;
                    containersProgressBar.setVisibility(View.GONE);
                    refreshButton.setEnabled(true);
                    emptyContainersText.setVisibility(View.VISIBLE);
                    emptyContainersText.setText(R.string.containers_load_error);

                    Toast.makeText(this, R.string.containers_load_error, Toast.LENGTH_LONG).show();
                    android.util.Log.e("ContainersActivity", "Failed to load containers", error);
                });
    }

    private void displayContainers() {

        containerListLayout.removeAllViews();
        emptyContainersText.setVisibility(View.GONE);

        int selectedPosition = wasteTypeSpinner.getSelectedItemPosition();
        String selectedWasteType = selectedPosition >= 0 && selectedPosition < WASTE_TYPES.length
                        ? WASTE_TYPES[selectedPosition]
                        : null;

        List<DocumentSnapshot> filteredContainers = new ArrayList<>();

        for (DocumentSnapshot document : containers) {
            String wasteType = document.getString("wasteType");
            if (selectedWasteType == null || selectedWasteType.equals(wasteType)) {
                filteredContainers.add(document);
            }
        }

        containerCountText.setText(getString(R.string.containers_count_format, filteredContainers.size()));

        if (filteredContainers.isEmpty()) {
            emptyContainersText.setVisibility(View.VISIBLE);
            emptyContainersText.setText(
                    containers.isEmpty()
                            ? R.string.containers_empty
                            : R.string.containers_no_filter_results
            );

            return;
        }

        for (DocumentSnapshot document : filteredContainers) {
            addContainerCard(document);
        }
    }

    private void addContainerCard(DocumentSnapshot document) {
        String containerCode = getContainerCode(document);
        String wasteType = getWasteTypeName(document.getString("wasteType"));
        String address = document.getString("address");
        Number fillValue = getNumber(document, "fillLevel");

        int fillLevel = fillValue != null
                ? fillValue.intValue()
                : 0;

        fillLevel = Math.max(0, Math.min(100, fillLevel));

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

        // HEADER: CONTAINER CODE AND PRIORITY
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView codeText = createTextView(
                containerCode,
                15,
                true,
                Color.parseColor("#2C3728")
        );

        header.addView(codeText,
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1)
        );

        TextView priorityText = createTextView(getPriorityName(fillLevel), 11, true, getPriorityColor(fillLevel));
        header.addView(priorityText);
        card.addView(header);

        // WASTE TYPE
        TextView typeText = createTextView(wasteType, 13, false, Color.parseColor("#667064"));
        LinearLayout.LayoutParams typeParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );

        typeParams.topMargin = dp(6);
        card.addView(typeText, typeParams);

        // ADDRESS
        String addressValue = address != null && !address.isEmpty()
                ? address
                : getString(R.string.containers_location_unavailable);

        TextView addressText = createTextView(
                getString(R.string.containers_address_format, addressValue),
                12,
                false,
                Color.parseColor("#667064")
        );

        LinearLayout.LayoutParams addressParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        addressParams.topMargin = dp(8);
        card.addView(addressText, addressParams);

        // FILL LEVEL
        TextView fillText = createTextView(
                getString(R.string.containers_fill_format, fillLevel),
                16,
                true,
                Color.parseColor("#2C3728")
        );

        LinearLayout.LayoutParams fillParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        fillParams.topMargin = dp(12);
        card.addView(fillText, fillParams);
        ProgressBar fillProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        fillProgress.setMax(100);
        fillProgress.setProgress(fillLevel);
        fillProgress.setProgressTintList(ColorStateList.valueOf(getPriorityColor(fillLevel)));
        fillProgress.setProgressBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#E6EBEE")));

        LinearLayout.LayoutParams progressParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(9)
                );

        progressParams.topMargin = dp(7);
        card.addView(fillProgress, progressParams);

        // COORDINATES
        Number latitude = getNumber(document, "latitude");
        Number longitude = getNumber(document, "longitude");

        String coordinates;

        if (latitude != null && longitude != null) {
            coordinates = getString(
                    R.string.containers_coordinates_format,
                    latitude.doubleValue(),
                    longitude.doubleValue()
            );

        } else {
            coordinates = getString(R.string.containers_location_unavailable);
        }

        TextView coordinatesText = createTextView(coordinates, 11, false, Color.parseColor("#667064"));
        LinearLayout.LayoutParams coordinatesParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        coordinatesParams.topMargin = dp(9);

        card.addView(coordinatesText, coordinatesParams);

        // LAST SENSOR UPDATE

        TextView updateText = createTextView(getLastSensorUpdate(document), 11, false, Color.parseColor("#667064"));
        LinearLayout.LayoutParams updateParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        updateParams.topMargin = dp(6);
        card.addView(updateText, updateParams);
        containerListLayout.addView(card);
    }

    private String getContainerCode(DocumentSnapshot document) {
        String code = document.getString("containerCode");
        return code != null ? code : document.getId();
    }

    private Number getNumber(DocumentSnapshot document, String field) {
        Object value = document.get(field);
        if (value instanceof Number) {
            return (Number) value;
        }
        return null;
    }

    private String getPriorityName(int fillLevel) {
        if (fillLevel >= URGENT_FILL_LEVEL) {
            return getString(R.string.containers_priority_urgent);
        }
        if (fillLevel >= NORMAL_FILL_LEVEL) {
            return getString(R.string.containers_priority_normal);
        }
        return getString(R.string.containers_priority_low);
    }

    private int getPriorityColor(int fillLevel) {
        if (fillLevel >= URGENT_FILL_LEVEL) {
            return Color.parseColor("#C58D31");
        }
        if (fillLevel >= NORMAL_FILL_LEVEL) {
            return Color.parseColor("#475841");
        }
        return Color.parseColor("#8A9690");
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

    private String getLastSensorUpdate(DocumentSnapshot document) {

        Timestamp timestamp = document.getTimestamp("lastSensorUpdate");
        if (timestamp == null) {
            return getString(R.string.containers_last_update_unknown);
        }

        SimpleDateFormat formatter = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss",Locale.getDefault());

        return getString(
                R.string.containers_last_update_format,
                formatter.format(timestamp.toDate())
        );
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
        Toast.makeText(this, R.string.home_session_expired, Toast.LENGTH_LONG).show();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
