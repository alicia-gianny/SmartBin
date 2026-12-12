package com.example.smartbin.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.smartbin.R;
import com.example.smartbin.adapters.HistoryAdapter;
import com.example.smartbin.models.HistoryRoute;
import com.example.smartbin.navigation.DriverNavigation;
import com.example.smartbin.repositories.HistoryRepository;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.List;

public class HistoryActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private HistoryRepository historyRepository;
    private HistoryAdapter historyAdapter;
    private LinearLayout profileButton;
    private LinearLayout historyRoutesLayout;
    private TextView historyCountText;
    private TextView historyEmptyText;
    private ProgressBar historyProgressBar;
    private String currentUserId;
    private boolean isLoadingHistory = false;
    private CharSequence defaultEmptyMessage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);
        initializeViews();
        initializeComponents();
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
        defaultEmptyMessage = historyEmptyText.getText();
    }

    private void initializeComponents() {
        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        historyRepository = new HistoryRepository();
        historyAdapter = new HistoryAdapter(this, historyRoutesLayout);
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

        setLoading(true);

        historyEmptyText.setVisibility(View.GONE);
        historyRoutesLayout.removeAllViews();

        db.collection("users")
                .document(currentUserId)
                .get()
                .addOnSuccessListener(document -> {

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
                        setLoading(false);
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
                .addOnFailureListener(error -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    handleLoadingError(error);
                });
    }

    private void loadDriverHistory(String userId) {

        historyRepository.loadDriverHistory(userId,
                new HistoryRepository.OnHistoryLoadedListener() {
                    @Override
                    public void onSuccess(List<HistoryRoute> historyRoutes) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        setLoading(false);
                        displayHistory(historyRoutes);
                    }

                    @Override
                    public void onFailure(Exception error) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        handleLoadingError(error);
                    }
                }
        );
    }

    private void displayHistory(List<HistoryRoute> historyRoutes) {
        historyCountText.setText(getString(R.string.history_count_format, historyRoutes.size()));
        historyAdapter.displayHistory(historyRoutes);

        if (historyRoutes.isEmpty()) {
            historyEmptyText.setText(defaultEmptyMessage);
            historyEmptyText.setVisibility(View.VISIBLE);
        } else {
            historyEmptyText.setVisibility(View.GONE);
        }
    }
    private void setLoading(boolean loading) {
        isLoadingHistory = loading;
        historyProgressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void handleLoadingError(Exception error) {
        setLoading(false);
        historyRoutesLayout.removeAllViews();
        historyCountText.setText(getString(R.string.history_count_format, 0));
        historyEmptyText.setText(R.string.history_load_error);
        historyEmptyText.setVisibility(View.VISIBLE);

        Toast.makeText(this, R.string.history_load_error, Toast.LENGTH_LONG).show();
        Log.e("HistoryActivity", "Failed to load history", error);
    }
    private void redirectToLogin() {
        auth.signOut();
        setLoading(false);
        Toast.makeText(this, R.string.home_session_expired, Toast.LENGTH_LONG).show();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}