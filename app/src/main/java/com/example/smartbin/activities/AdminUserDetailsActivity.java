package com.example.smartbin.activities;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.smartbin.R;
import com.example.smartbin.adapters.HistoryAdapter;
import com.example.smartbin.models.HistoryRoute;
import com.example.smartbin.models.User;
import com.example.smartbin.repositories.HistoryRepository;
import com.example.smartbin.repositories.UserRepository;
import com.example.smartbin.services.AdminService;

import java.util.Collections;
import java.util.List;

public class AdminUserDetailsActivity extends AppCompatActivity {

    private AdminService adminService;
    private HistoryAdapter historyAdapter;
    private TextView driverNameText;
    private TextView driverStatusText;
    private TextView driverUsernameText;
    private TextView driverEmailText;
    private TextView driverPhoneText;
    private TextView historyCountText;
    private TextView historyEmptyText;
    private Button backButton;
    private Button changeStatusButton;
    private ProgressBar progressBar;
    private LinearLayout contentLayout;
    private LinearLayout historyLayout;
    private String driverId;
    private User currentDriver;
    private boolean isAdminVerified = false;
    private boolean isLoading = false;
    private boolean isUpdatingStatus = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_user_details);

        initializeViews();
        initializeComponents();
        setupButtons();

        driverId = getIntent().getStringExtra("DRIVER_ID");
        if (driverId == null || driverId.trim().isEmpty()) {
            showToast(R.string.admin_driver_not_found);
            finish();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!isFinishing()) {
            verifyAdminAndLoadDriver();
        }
    }

    private void initializeViews() {
        backButton = findViewById(R.id.ButtonBackAdminUser);
        changeStatusButton = findViewById(R.id.ButtonAdminChangeStatus);
        driverNameText = findViewById(R.id.TextViewAdminDriverName);
        driverStatusText = findViewById(R.id.TextViewAdminDriverStatus);
        driverUsernameText = findViewById(R.id.TextViewAdminDriverUsername);
        driverEmailText = findViewById(R.id.TextViewAdminDriverEmail);
        driverPhoneText = findViewById(R.id.TextViewAdminDriverPhone);historyCountText = findViewById(R.id.TextViewAdminHistoryCount);
        historyEmptyText = findViewById(R.id.TextViewAdminHistoryEmpty);
        progressBar = findViewById(R.id.ProgressBarAdminUser);
        contentLayout = findViewById(R.id.LinearLayoutAdminUserContent);
        historyLayout = findViewById(R.id.LinearLayoutAdminHistory);
    }
    private void initializeComponents() {
        adminService = new AdminService();
        historyAdapter = new HistoryAdapter(
                this,
                historyLayout
        );
    }
    private void setupButtons() {
        backButton.setOnClickListener(v -> {
            if (!isUpdatingStatus) {
                finish();
            }
        });
        changeStatusButton.setOnClickListener(v -> {showStatusConfirmation();});
    }

    private void verifyAdminAndLoadDriver() {
        if (isLoading || isUpdatingStatus) {
            return;
        }

        isAdminVerified = false;
        currentDriver = null;
        contentLayout.setVisibility(View.GONE);

        clearHistory();
        setLoading(true);

        adminService.verifyAdmin(new AdminService.AdminCallback() {
                @Override
                public void onSuccess(User admin) {

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    if (admin == null) {

                        showToast(
                                R.string.admin_access_denied
                        );

                        redirectToLogin();
                        return;
                    }

                    isAdminVerified = true;

                    loadDriver();
                }

                @Override
                public void onFailure(Exception error) {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    handleDriverLoadError(error);
                }
            }
        );
    }

    private void loadDriver() {
        adminService.loadDriver(driverId, new UserRepository.UserCallback() {
                @Override
                public void onSuccess(User driver) {

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    if (driver == null) {

                        setLoading(false);

                        showToast(
                                R.string.admin_driver_not_found
                        );

                        finish();
                        return;
                    }

                    currentDriver = driver;

                    displayDriver(driver);

                    contentLayout.setVisibility(
                            View.VISIBLE
                    );

                    loadDriverHistory();
                }

                @Override
                public void onFailure(Exception error) {

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    handleDriverLoadError(error);
                }
            }
        );
    }

    private void displayDriver(User driver) {
        driverNameText.setText(getValue(driver.getFullName()));
        driverUsernameText.setText(getValue(driver.getUsername()));
        driverEmailText.setText(getValue(driver.getEmail()));
        driverPhoneText.setText(getValue(driver.getPhone()));
        displayDriverStatus(driver.isActive());
    }

    private void displayDriverStatus(boolean active) {
        driverStatusText.setText(active ? R.string.admin_status_active : R.string.admin_status_inactive);
        driverStatusText.setTextColor(Color.parseColor(active ? "#475841" : "#A94442"));
        changeStatusButton.setText(active
                        ? R.string.admin_deactivate_account
                        : R.string.admin_activate_account
        );

        changeStatusButton.setBackgroundTintList(ColorStateList.valueOf(
                Color.parseColor(
                        active ? "#A94442" : "#475841"
                ))
        );
    }

    private void loadDriverHistory() {

        adminService.loadDriverHistory(driverId, new HistoryRepository.OnHistoryLoadedListener() {
                @Override
                public void onSuccess(List<HistoryRoute> historyRoutes) {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    displayHistory(historyRoutes);
                    setLoading(false);
                }

                @Override
                public void onFailure(Exception error) {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    clearHistory();
                    historyEmptyText.setText(R.string.admin_history_load_error);
                    historyEmptyText.setVisibility(View.VISIBLE);
                    setLoading(false);
                    Log.e("AdminUserDetails", "Failed to load driver history", error);
                }
            }
        );
    }
    private void displayHistory(List<HistoryRoute> historyRoutes) {
        historyCountText.setText(getString(R.string.admin_history_count, historyRoutes.size()));
        historyEmptyText.setText(R.string.admin_no_history);
        historyEmptyText.setVisibility(historyRoutes.isEmpty() ? View.VISIBLE : View.GONE);
        historyAdapter.displayHistory(historyRoutes);
    }

    private void clearHistory() {
        historyAdapter.displayHistory(Collections.emptyList());
        historyCountText.setText(R.string.admin_value_unavailable);
        historyEmptyText.setVisibility(View.GONE);
    }

    private void showStatusConfirmation() {

        if (!isAdminVerified || currentDriver == null || isLoading || isUpdatingStatus) {
            return;
        }

        boolean newStatus = !currentDriver.isActive();

        int title = newStatus
                ? R.string.admin_activate_title
                : R.string.admin_deactivate_title;

        int message = newStatus
                ? R.string.admin_activate_confirmation
                : R.string.admin_deactivate_confirmation;

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.admin_confirm, (dialog, which) -> updateDriverStatus(newStatus)).show();
    }

    private void updateDriverStatus(boolean newStatus) {
        if (!isAdminVerified || currentDriver == null || isLoading || isUpdatingStatus) {
            return;
        }

        setUpdatingStatus(true);

        adminService.updateDriverStatus(driverId, newStatus, error -> {

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                if (error == null) {
                    showToast(newStatus ? R.string.admin_account_activated : R.string.admin_account_deactivated);
                    setUpdatingStatus(false);
                    verifyAdminAndLoadDriver();
                } else {
                    setUpdatingStatus(false);
                    showToast(R.string.admin_update_error);
                    Log.e("AdminUserDetails", "Failed to update driver status", error);
                }
            }
        );
    }
    private void handleDriverLoadError(Exception error) {
        currentDriver = null;
        isAdminVerified = false;
        contentLayout.setVisibility(View.GONE);
        setLoading(false);
        showToast(R.string.admin_driver_load_error);
        Log.e("AdminUserDetails", "Failed to load driver details", error);
        finish();
    }
    private void setLoading(boolean loading) {
        isLoading = loading;
        updateButtonStates();
    }

    private void setUpdatingStatus(boolean updating) {
        isUpdatingStatus = updating;
        updateButtonStates();
    }

    private void updateButtonStates() {
        boolean busy = isLoading || isUpdatingStatus;
        progressBar.setVisibility(busy ? View.VISIBLE : View.GONE);
        changeStatusButton.setEnabled(isAdminVerified && currentDriver != null && !busy);
        backButton.setEnabled(!isUpdatingStatus);
    }

    private String getValue(String value) {
        return value == null || value.trim().isEmpty()
                ? getString(R.string.admin_value_unavailable)
                : value;
    }

    private void redirectToLogin() {
        adminService.signOut();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void showToast(int messageResource) {
        Toast.makeText(this, messageResource, Toast.LENGTH_LONG).show();
    }
}