package com.example.smartbin.activities;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.smartbin.R;
import com.example.smartbin.adapters.SimulationAdapter;
import com.example.smartbin.models.SimulationContainer;
import com.example.smartbin.repositories.SimulationRepository;
import com.example.smartbin.services.SimulationService;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.functions.FirebaseFunctionsException;

import java.util.List;

public class SimulationActivity extends AppCompatActivity {

    private Button generateReadingsButton;
    private Button increaseFillButton;
    private Button resetSimulationButton;
    private Button backButton;
    private LinearLayout containersLayout;
    private TextView containerCountText;
    private TextView simulationStatusText;
    private ProgressBar simulationProgressBar;
    private SimulationRepository simulationRepository;
    private SimulationService simulationService;
    private SimulationAdapter simulationAdapter;
    private boolean isBusy = false;
    private boolean hasSimulationContainers = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_simulation);

        initializeViews();
        initializeComponents();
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
    private void initializeComponents() {
        simulationRepository = new SimulationRepository();
        simulationService = new SimulationService();
        simulationAdapter = new SimulationAdapter(this, containersLayout);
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
        simulationRepository.loadSimulationContainers(new SimulationRepository.OnContainersLoadedListener() {
                @Override
                public void onSuccess(List<SimulationContainer> containers) {
                    hasSimulationContainers = !containers.isEmpty();
                    containerCountText.setText(getString(R.string.simulation_count_format, containers.size()));
                    simulationAdapter.displayContainers(containers);

                    setBusy(false);

                    if (hasSimulationContainers) {
                        simulationStatusText.setText(R.string.simulation_ready);
                    } else {
                        simulationStatusText.setText(R.string.simulation_no_containers);
                    }
                }
                    @Override
                    public void onFailure(Exception error) {
                        hasSimulationContainers = false;
                        setBusy(false);
                        simulationStatusText.setText(R.string.simulation_action_error);
                        Toast.makeText(SimulationActivity.this,
                                error.getMessage() != null
                                        ? error.getMessage()
                                        : getString(R.string.simulation_action_error), Toast.LENGTH_LONG).show();
                    }
                }
        );
    }

    private void runSimulationAction(String action) {
        if (isBusy || !hasSimulationContainers) {
            return;
        }

        setBusy(true);
        simulationService.executeAction(action, new SimulationService.OnSimulationActionListener() {
                @Override
                public void onSuccess(int updatedCount) {
                    simulationStatusText.setText(getString(R.string.simulation_action_success, updatedCount));
                    Toast.makeText(SimulationActivity.this,
                            getString(R.string.simulation_action_success, updatedCount), Toast.LENGTH_SHORT).show();
                    loadSimulationContainers();
                }

                @Override
                public void onFailure(Exception error) {
                    setBusy(false);
                    String message = error.getMessage();

                    if (error instanceof FirebaseFunctionsException) {
                        FirebaseFunctionsException functionError = (FirebaseFunctionsException) error;
                        message = functionError.getMessage();
                    }

                    simulationStatusText.setText(R.string.simulation_action_error);

                    Toast.makeText(SimulationActivity.this, message != null
                                    ? message
                                    : getString(R.string.simulation_action_error), Toast.LENGTH_LONG).show();
                }
            }
        );
    }
    private void setBusy(boolean busy) {
        isBusy = busy;
        simulationProgressBar.setVisibility(busy ? View.VISIBLE : View.GONE);
        boolean enabled = !busy && hasSimulationContainers;
        generateReadingsButton.setEnabled(enabled);
        increaseFillButton.setEnabled(enabled);
        resetSimulationButton.setEnabled(enabled);
    }
}