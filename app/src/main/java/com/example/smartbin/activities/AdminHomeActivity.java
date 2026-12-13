package com.example.smartbin.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.smartbin.R;
import com.example.smartbin.adapters.AdminUserAdapter;
import com.example.smartbin.models.User;
import com.example.smartbin.repositories.UserRepository;
import com.example.smartbin.services.AdminService;

import java.util.Collections;
import java.util.List;

public class AdminHomeActivity extends AppCompatActivity {

    private AdminService adminService;
    private AdminUserAdapter adminUserAdapter;
    private TextView welcomeText;
    private TextView totalDriversText;
    private TextView activeDriversText;
    private TextView inactiveDriversText;
    private TextView emptyText;
    private Button profileButton;
    private Button refreshButton;
    private ProgressBar progressBar;
    private LinearLayout driversLayout;
    private boolean isLoading = false;
    private boolean isAdminVerified = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_home);

        initializeViews();
        initializeComponents();
        setupButtons();

        updateButtonStates();
    }

    @Override
    protected void onStart() {
        super.onStart();
        verifyAdminAndLoadDrivers();
    }

    private void initializeViews() {
        welcomeText = findViewById(R.id.TextViewAdminWelcome);
        totalDriversText = findViewById(R.id.TextViewAdminTotalDrivers);
        activeDriversText = findViewById(R.id.TextViewAdminActiveDrivers);
        inactiveDriversText = findViewById(R.id.TextViewAdminInactiveDrivers);
        emptyText = findViewById(R.id.TextViewAdminEmpty);
        profileButton = findViewById(R.id.ButtonAdminProfile);
        refreshButton = findViewById(R.id.ButtonAdminRefresh);
        progressBar = findViewById(R.id.ProgressBarAdmin);
        driversLayout = findViewById(R.id.LinearLayoutAdminDrivers);
    }

    private void initializeComponents() {
        adminService = new AdminService();
        adminUserAdapter = new AdminUserAdapter(this, driversLayout, this::openDriverDetails);
    }

    private void setupButtons() {
        profileButton.setOnClickListener(v -> {
            if (isAdminVerified && !isLoading) {
                startActivity(new Intent(this, ProfileActivity.class));
            }
        });
        refreshButton.setOnClickListener(v -> {verifyAdminAndLoadDrivers();});
    }

    private void verifyAdminAndLoadDrivers() {
        if (isLoading) {
            return;
        }

        isAdminVerified = false;
        setLoading(true);
        clearDrivers();

        adminService.verifyAdmin(new AdminService.AdminCallback() {
                @Override
                public void onSuccess(User admin) {

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    if (admin == null) {
                        showToast(R.string.admin_access_denied);
                        redirectToLogin();
                        return;
                    }
                    isAdminVerified = true;
                    welcomeText.setText(getString(R.string.admin_welcome, admin.getFullName()));
                    loadDrivers();
                }

                @Override
                public void onFailure(Exception error) {

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    handleLoadError(error);
                }
            }
        );
    }
    private void loadDrivers() {
        adminService.loadDrivers(new UserRepository.UsersCallback() {

                @Override
                public void onSuccess(List<User> drivers) {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    displayDrivers(drivers);
                    setLoading(false);
                }

                @Override
                public void onFailure(Exception error) {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    handleLoadError(error);
                }
            }
        );
    }

    private void displayDrivers(List<User> drivers) {
        int total = drivers.size();
        int active = 0;
        for (User driver : drivers) {
            if (driver.isActive()) {
                active++;
            }
        }

        int inactive = total - active;

        totalDriversText.setText(String.valueOf(total));
        activeDriversText.setText(String.valueOf(active));
        inactiveDriversText.setText(String.valueOf(inactive));
        emptyText.setText(R.string.admin_no_drivers);
        emptyText.setVisibility(drivers.isEmpty() ? View.VISIBLE : View.GONE);
        adminUserAdapter.displayDrivers(drivers);
    }

    private void clearDrivers() {
        adminUserAdapter.displayDrivers(Collections.emptyList());
        totalDriversText.setText(R.string.admin_value_unavailable);
        activeDriversText.setText(R.string.admin_value_unavailable);
        inactiveDriversText.setText(R.string.admin_value_unavailable);
        emptyText.setVisibility(View.GONE);
    }

    private void openDriverDetails(User driver) {
        if (!isAdminVerified || isLoading) {
            return;
        }
        Intent intent = new Intent(this, AdminUserDetailsActivity.class);
        intent.putExtra("DRIVER_ID", driver.getUid());
        startActivity(intent);
    }

    private void handleLoadError(Exception error) {
        clearDrivers();
        emptyText.setText(R.string.admin_load_error);
        emptyText.setVisibility(View.VISIBLE);
        setLoading(false);
        showToast(R.string.admin_load_error);
        Log.e("AdminHomeActivity", "Failed to load administration data", error);
    }

    private void setLoading(boolean loading) {
        isLoading = loading;
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        updateButtonStates();
    }

    private void updateButtonStates() {
        profileButton.setEnabled(isAdminVerified && !isLoading);
        refreshButton.setEnabled(!isLoading);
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