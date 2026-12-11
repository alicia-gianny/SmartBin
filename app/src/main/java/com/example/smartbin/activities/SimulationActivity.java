
package com.example.smartbin.activities;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.smartbin.R;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.functions.FirebaseFunctionsException;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class SimulationActivity extends AppCompatActivity {
    private static final String FUNCTION_REGION = "europe-west1";
    private FirebaseFirestore db;
    private FirebaseFunctions functions;
    private Button generateReadingsButton;
    private Button increaseFillButton;
    private Button resetSimulationButton;
    private Button backButton;
    private LinearLayout containersLayout;
    private TextView containerCountText;
    private TextView simulationStatusText;
    private ProgressBar simulationProgressBar;
    private boolean isBusy = false;
    private boolean hasSimulationContainers = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_simulation);
        db = FirebaseFirestore.getInstance();
        functions = FirebaseFunctions.getInstance(FUNCTION_REGION);

        initializeViews();
        setupButtons();

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            finish();
            return;
        }

        loadSimulationContainers();
    }
    private void initializeViews() {
        generateReadingsButton = findViewById(R.id.ButtonGenerateReadings);
        increaseFillButton = findViewById(R.id.ButtonIncreaseFill);
        resetSimulationButton = findViewById(R.id.ButtonResetSimulation);
        backButton = findViewById(R.id.ButtonBackSimulation);
        containersLayout = findViewById(R.id.LinearLayoutSimulationContainers);
        containerCountText = findViewById(R.id.TextViewSimulationCount);
        simulationStatusText = findViewById(R.id.TextViewSimulationStatus);
        simulationProgressBar = findViewById(R.id.ProgressBarSimulation);
    }

    private void setupButtons() {
        backButton.setOnClickListener(v -> finish());
        generateReadingsButton.setOnClickListener(v -> runSimulationAction("RANDOM_READINGS"));
        increaseFillButton.setOnClickListener(v -> runSimulationAction("INCREASE_FILL"));
        resetSimulationButton.setOnClickListener(v -> runSimulationAction("RESET"));
    }

    private void loadSimulationContainers() {
        setBusy(true);

        simulationStatusText.setText(R.string.simulation_loading);

        db.collection("containers")
                .whereEqualTo("isSimulation", true)
                .get()
                .addOnSuccessListener(this, snapshot -> {

                    List<DocumentSnapshot> documents = new ArrayList<>(snapshot.getDocuments());
                    Collections.sort(documents, (first, second) ->
                            getContainerCode(first).compareToIgnoreCase(getContainerCode(second))
                    );

                    containersLayout.removeAllViews();
                    hasSimulationContainers = !documents.isEmpty();
                    containerCountText.setText(getString(R.string.simulation_count_format, documents.size()));

                    for (DocumentSnapshot document : documents) {
                        addContainerCard(document);
                    }

                    setBusy(false);

                    if (!documents.isEmpty()) {
                        simulationStatusText.setText(R.string.simulation_ready);
                    }

                    if (documents.isEmpty()) {
                        simulationStatusText.setText(R.string.simulation_no_containers);
                    }
                })
                .addOnFailureListener(this, error -> {
                    setBusy(false);
                    simulationStatusText.setText(R.string.simulation_action_error);
                    Toast.makeText(this, error.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void runSimulationAction(String action) {

        if (isBusy || !hasSimulationContainers) {
            return;
        }

        setBusy(true);

        Map<String, Object> data = new HashMap<>();
        data.put("action", action);

        functions
                .getHttpsCallable("simulateSensorReadings")
                .call(data)
                .addOnSuccessListener(this, result -> {

                    Map<?, ?> response = result.getData() instanceof Map
                                    ? (Map<?, ?>) result.getData()
                                    : null;

                    int updatedCount = 0;

                    if (response != null && response.get("updatedCount") instanceof Number) {
                        updatedCount = ((Number) response.get("updatedCount")).intValue();
                    }

                    simulationStatusText.setText(
                            getString(R.string.simulation_action_success, updatedCount)
                    );

                    Toast.makeText(this, getString(R.string.simulation_action_success, updatedCount),
                            Toast.LENGTH_SHORT).show();
                    loadSimulationContainers();
                })
                .addOnFailureListener(this, error -> {
                    setBusy(false);
                    String message = error.getMessage();
                    if (error instanceof FirebaseFunctionsException) {
                        FirebaseFunctionsException functionError = (FirebaseFunctionsException) error;
                        message = functionError.getMessage();
                    }

                    simulationStatusText.setText(R.string.simulation_action_error);
                    Toast.makeText(this, message != null ? message : getString(R.string.simulation_action_error),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void setBusy(boolean busy) {
        isBusy = busy;
        simulationProgressBar.setVisibility(busy ? View.VISIBLE : View.GONE);

        boolean enabled = !busy && hasSimulationContainers;

        generateReadingsButton.setEnabled(enabled);
        increaseFillButton.setEnabled(enabled);
        resetSimulationButton.setEnabled(enabled);
    }

    private void addContainerCard(DocumentSnapshot document) {

        String code = getContainerCode(document);

        String wasteType = getWasteTypeName(document.getString("wasteType"));
        Number fillValue = getNumber(document, "fillLevel");

        int fillLevel = fillValue != null
                ? fillValue.intValue()
                : 0;

        boolean active = Boolean.TRUE.equals(document.getBoolean("active"));
        LinearLayout card = new LinearLayout(this);

        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackgroundResource(R.drawable.background_register_card);
        card.setElevation(dp(2));

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);

        cardParams.bottomMargin = dp(12);
        card.setLayoutParams(cardParams);

        // Container header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView codeText = createTextView(code, 15, true, Color.parseColor("#2C3728"));

        header.addView(codeText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView priorityText = createTextView(getPriorityName(fillLevel), 11, true, getPriorityColor(fillLevel));

        header.addView(priorityText);
        card.addView(header);

        // Waste type
        TextView typeText = createTextView(wasteType, 13, false, Color.parseColor("#667064"));
        LinearLayout.LayoutParams typeParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        typeParams.topMargin = dp(5);
        card.addView(typeText, typeParams);

        // Fill level
        TextView fillText = createTextView(getString(R.string.simulation_fill_format, fillLevel), 15, true, Color.parseColor("#2C3728"));
        LinearLayout.LayoutParams fillParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);

        fillParams.topMargin = dp(12);
        card.addView(fillText, fillParams);

        ProgressBar fillProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);

        fillProgress.setMax(100);
        fillProgress.setProgress(fillLevel);
        fillProgress.setProgressTintList(ColorStateList.valueOf(getPriorityColor(fillLevel)));
        fillProgress.setProgressBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#E6EBEE")));
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(9));

        progressParams.topMargin = dp(7);
        card.addView(fillProgress, progressParams);

        // Container status and last sensor update

        String activeText = getString(
                active
                        ? R.string.simulation_active
                        : R.string.simulation_inactive
        );

        TextView updateText = createTextView(
                activeText + "  |  " + getLastUpdate(document),
                11,
                false,
                Color.parseColor("#667064")
        );

        LinearLayout.LayoutParams updateParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        updateParams.topMargin = dp(10);
        card.addView(updateText, updateParams);

        containersLayout.addView(card);
    }

    private String getContainerCode(DocumentSnapshot document) {

        String code = document.getString("containerCode");

        return code != null ? code : document.getId();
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

    private String getPriorityName(int fillLevel) {

        if (fillLevel >= 65) {
            return getString(R.string.simulation_priority_urgent);
        }

        if (fillLevel >= 30) {
            return getString(R.string.simulation_priority_normal);
        }

        return getString(R.string.simulation_priority_low);
    }

    private int getPriorityColor(int fillLevel) {

        if (fillLevel >= 65) {
            return Color.parseColor("#C58D31");
        }

        if (fillLevel >= 30) {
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

    private String getLastUpdate(DocumentSnapshot document) {

        Timestamp timestamp = document.getTimestamp("lastSensorUpdate");

        if (timestamp == null) {
            return getString(
                    R.string.simulation_last_update_unknown
            );
        }

        SimpleDateFormat formatter = new SimpleDateFormat(
                "dd/MM/yyyy HH:mm:ss",
                Locale.getDefault()
        );

        return getString(
                R.string.simulation_last_update,
                formatter.format(timestamp.toDate())
        );
    }

    private TextView createTextView(
            String text,
            int size,
            boolean bold,
            int color
    ) {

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
                value * getResources().getDisplayMetrics().density
        );
    }
}
