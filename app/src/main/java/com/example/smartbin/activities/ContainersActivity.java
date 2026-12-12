package com.example.smartbin.activities;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.smartbin.R;
import com.example.smartbin.adapters.ContainerAdapter;
import com.example.smartbin.models.Container;
import com.example.smartbin.navigation.DriverNavigation;
import com.example.smartbin.repositories.ContainerRepository;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

public class ContainersActivity extends AppCompatActivity {
    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private ContainerRepository containerRepository;
    private ContainerAdapter containerAdapter;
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
    private boolean isUserVerified = false;
    private boolean isVerifyingUser = false;
    private final List<Container> containers = new ArrayList<>();
    private static final String[] WASTE_TYPES = {null, "PAPER_CARTON", "LIGHT_PACKAGING", "GLASS", "BIOWASTE", "RESIDUAL"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_containers);

        initializeViews();
        initializeComponents();
        setupNavigation();
        setupFilter();
        setupButtons();
        refreshButton.setEnabled(false);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!isUserVerified && !isVerifyingUser) {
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

    private void initializeComponents() {
        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        containerRepository = new ContainerRepository();
        containerAdapter = new ContainerAdapter(this, containerListLayout);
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
                new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                        if (isDataLoaded && !isLoadingContainers) {
                            displayContainers();
                        }
                    }
                    @Override
                    public void onNothingSelected(
                            AdapterView<?> parent
                    ) {
                    }
                }
        );
    }
    private void setupButtons() {
        refreshButton.setOnClickListener(v -> {
            if (!isLoadingContainers && isUserVerified) {
                loadContainers();
            }
        });
    }
    private void verifyUser() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            redirectToLogin();
            return;
        }

        isVerifyingUser = true;
        currentUserId = user.getUid();

        db.collection("users")
                .document(currentUserId)
                .get()
                .addOnSuccessListener(document -> {

                    isVerifyingUser = false;

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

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
                    isUserVerified = true;
                    loadContainers();
                })
                .addOnFailureListener(error -> {

                    isVerifyingUser = false;
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    Toast.makeText(this, R.string.containers_load_error, Toast.LENGTH_LONG).show();
                    Log.e("ContainersActivity", "Failed to verify user", error);
                });
    }

    private void loadContainers() {
        if (isLoadingContainers || !isUserVerified || currentUserId == null) {
            return;
        }

        isDataLoaded = false;

        setLoading(true);

        emptyContainersText.setVisibility(View.GONE);
        containerListLayout.removeAllViews();

        containerRepository.loadActiveContainers(
                new ContainerRepository.OnContainersLoadedListener() {

                    @Override
                    public void onSuccess(List<Container> loadedContainers) {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        containers.clear();
                        containers.addAll(loadedContainers);
                        isDataLoaded = true;
                        setLoading(false);
                        displayContainers();
                    }

                    @Override
                    public void onFailure(Exception error) {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        containers.clear();
                        isDataLoaded = false;

                        setLoading(false);

                        containerCountText.setText(getString(R.string.containers_count_format, 0));
                        emptyContainersText.setVisibility(View.VISIBLE);
                        emptyContainersText.setText(R.string.containers_load_error);
                        Toast.makeText(ContainersActivity.this, R.string.containers_load_error, Toast.LENGTH_LONG).show();
                        Log.e("ContainersActivity", "Failed to load containers", error);
                    }
                }
        );
    }

    private void displayContainers() {

        emptyContainersText.setVisibility(View.GONE);
        int selectedPosition = wasteTypeSpinner.getSelectedItemPosition();

        String selectedWasteType =
                selectedPosition >= 0
                        && selectedPosition < WASTE_TYPES.length
                        ? WASTE_TYPES[selectedPosition]
                        : null;

        List<Container> filteredContainers = new ArrayList<>();

        for (Container container : containers) {
            if (selectedWasteType == null || selectedWasteType.equals(container.getWasteType())) {
                filteredContainers.add(container);
            }
        }

        containerCountText.setText(getString(R.string.containers_count_format, filteredContainers.size()));
        containerAdapter.displayContainers(filteredContainers);

        if (filteredContainers.isEmpty()) {

            emptyContainersText.setVisibility(View.VISIBLE);
            emptyContainersText.setText(
                    containers.isEmpty() ? R.string.containers_empty : R.string.containers_no_filter_results
            );
        }
    }
    private void setLoading(boolean loading) {
        isLoadingContainers = loading;
        containersProgressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        refreshButton.setEnabled(!loading && isUserVerified);
        wasteTypeSpinner.setEnabled(!loading);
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