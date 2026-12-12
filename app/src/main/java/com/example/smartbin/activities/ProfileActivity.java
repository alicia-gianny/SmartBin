package com.example.smartbin.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.smartbin.R;
import com.example.smartbin.dialogs.ProfileDialog;
import com.example.smartbin.models.User;
import com.example.smartbin.services.ProfileService;
import com.google.firebase.auth.FirebaseUser;

public class ProfileActivity extends AppCompatActivity {
    private ProfileService profileService;
    private ProfileDialog profileDialog;
    private EditText firstNameInput;
    private EditText lastNameInput;
    private EditText usernameInput;
    private EditText phoneInput;
    private TextView profileNameText;
    private TextView profileRoleText;
    private TextView emailText;
    private TextView accountStatusText;
    private Button backButton;
    private Button editProfileButton;
    private Button saveProfileButton;
    private Button cancelProfileButton;
    private Button changePasswordButton;
    private Button logoutButton;
    private User currentProfile;
    private boolean isLoadingProfile = false;
    private boolean isSavingProfile = false;
    private boolean isEditingProfile = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        initializeViews();
        initializeComponents();
        setupButtons();
        loadProfile();
    }
    private void initializeViews() {
        backButton = findViewById(R.id.ButtonBackProfile);
        profileNameText = findViewById(R.id.TextViewProfileName);
        profileRoleText = findViewById(R.id.TextViewProfileRole);
        emailText = findViewById(R.id.TextViewProfileEmail);
        accountStatusText = findViewById(R.id.TextViewProfileStatus);
        firstNameInput = findViewById(R.id.EditTextProfileFirstName);
        lastNameInput = findViewById(R.id.EditTextProfileLastName);
        usernameInput = findViewById(R.id.EditTextProfileUsername);
        phoneInput = findViewById(R.id.EditTextProfilePhone);
        editProfileButton = findViewById(R.id.ButtonEditProfile);
        saveProfileButton = findViewById(R.id.ButtonSaveProfile);
        cancelProfileButton = findViewById(R.id.ButtonCancelProfile);
        changePasswordButton = findViewById(R.id.ButtonChangePassword);
        logoutButton = findViewById(R.id.ButtonLogout);
        setEditingMode(false);
    }
    private void initializeComponents() {
        profileService = new ProfileService();
        profileDialog = new ProfileDialog(this, profileService);
    }
    private void setupButtons() {
        backButton.setOnClickListener(v -> finish());
        editProfileButton.setOnClickListener(v -> {setEditingMode(true);});
        saveProfileButton.setOnClickListener(v -> saveProfile());
        cancelProfileButton.setOnClickListener(v -> {
            setEditingMode(false);
            loadProfile();
        });
        changePasswordButton.setOnClickListener(v -> {openChangePasswordDialog();});
        logoutButton.setOnClickListener(v -> {profileDialog.showLogoutConfirmation(this::logout);});
    }

    private void loadProfile() {

        if (isLoadingProfile || isSavingProfile) {
            return;
        }

        if (profileService.getCurrentUser() == null) {
            logout();
            return;
        }

        currentProfile = null;

        setLoadingProfile(true);

        profileService.loadProfile(
                new ProfileService.ProfileCallback() {

                    @Override
                    public void onSuccess(User user) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        if (!profileService.isValidProfile(user)) {
                            logout();
                            return;
                        }

                        currentProfile = user;
                        setLoadingProfile(false);
                        displayProfile(user);
                    }

                    @Override
                    public void onFailure(Exception error) {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        currentProfile = null;
                        setLoadingProfile(false);
                        showToast(R.string.profile_load_error);
                        Log.e("ProfileActivity", "Failed to load profile", error);
                    }
                }
        );
    }

    private void displayProfile(User user) {

        firstNameInput.setText(user.getFirstName());
        lastNameInput.setText(user.getLastName());
        usernameInput.setText(user.getUsername());
        phoneInput.setText(user.getPhone());
        profileNameText.setText(user.getFullName());

        String email = user.getEmail();

        if (email == null || email.isEmpty()) {

            FirebaseUser firebaseUser = profileService.getCurrentUser();

            if (firebaseUser != null) {
                email = firebaseUser.getEmail();
            }
        }

        emailText.setText(email != null ? email : "—");

        profileRoleText.setText(
                user.isAdmin()
                        ? R.string.profile_role_admin
                        : R.string.profile_role_driver
        );

        accountStatusText.setText(R.string.profile_status_active);
        setEditingMode(false);
    }
    private void setEditingMode(boolean editing) {
        isEditingProfile = editing;

        setFieldEditable(firstNameInput, editing);
        setFieldEditable(lastNameInput, editing);
        setFieldEditable(usernameInput, editing);
        setFieldEditable(phoneInput, editing);

        editProfileButton.setVisibility(editing ? View.GONE : View.VISIBLE);
        saveProfileButton.setVisibility(editing ? View.VISIBLE : View.GONE);
        cancelProfileButton.setVisibility(editing ? View.VISIBLE : View.GONE);
        updateButtonStates();
    }

    private void setFieldEditable(EditText field, boolean editable) {
        field.setFocusable(editable);
        field.setFocusableInTouchMode(editable);
        field.setClickable(editable);
        field.setCursorVisible(editable);
        field.setLongClickable(editable);
    }

    private void saveProfile() {

        if (isSavingProfile || isLoadingProfile || currentProfile == null || !isEditingProfile) {
            return;
        }

        String firstName = firstNameInput.getText().toString().trim();
        String lastName = lastNameInput.getText().toString().trim();
        String username = usernameInput.getText().toString().trim();
        String phone = phoneInput.getText().toString().trim();

        if (!profileService.validateProfileData(firstName, lastName, username, phone)) {
            showToast(R.string.profile_required_fields);
            return;
        }
        if (profileService.getCurrentUser() == null) {
            logout();
            return;
        }
        setSavingProfile(true);

        profileService.updateProfile(firstName, lastName, username, phone, error -> {

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                setSavingProfile(false);

                if (error == null) {
                    setEditingMode(false);
                    profileNameText.setText(firstName + " " + lastName);
                    showToast(R.string.profile_update_success);
                    loadProfile();
                } else {
                    showToast(R.string.profile_update_error);
                    Log.e("ProfileActivity", "Profile update failed", error);
                }
            }
        );
    }

    private void openChangePasswordDialog() {
        FirebaseUser user = profileService.getCurrentUser();
        if (user == null || user.getEmail() == null) {
            logout();
            return;
        }
        profileDialog.showChangePasswordDialog();
    }

    private void setLoadingProfile(boolean loading) {
        isLoadingProfile = loading;
        updateButtonStates();
    }
    private void setSavingProfile(boolean saving) {
        isSavingProfile = saving;
        setFieldEditable(firstNameInput, isEditingProfile && !saving);
        setFieldEditable(lastNameInput, isEditingProfile && !saving);
        setFieldEditable(usernameInput, isEditingProfile && !saving);
        setFieldEditable(phoneInput, isEditingProfile && !saving);
        updateButtonStates();
    }

    private void updateButtonStates() {
        boolean busy = isLoadingProfile || isSavingProfile;
        boolean profileAvailable = currentProfile != null;

        editProfileButton.setEnabled(profileAvailable && !busy && !isEditingProfile);
        changePasswordButton.setEnabled(profileAvailable && !busy && !isEditingProfile);
        logoutButton.setEnabled(!busy && !isEditingProfile);
        saveProfileButton.setEnabled(profileAvailable && !busy && isEditingProfile);
        cancelProfileButton.setEnabled(!busy && isEditingProfile);
        backButton.setEnabled(!isSavingProfile);
    }
    private void logout() {
        profileService.signOut();
        Intent intent = new Intent(ProfileActivity.this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
    private void showToast(int messageResource) {
        Toast.makeText(this, messageResource, Toast.LENGTH_LONG).show();
    }
}