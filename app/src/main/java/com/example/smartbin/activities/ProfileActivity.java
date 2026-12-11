package com.example.smartbin.activities;

import android.content.Intent;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import android.os.Bundle;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.smartbin.R;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class ProfileActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;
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
    private String currentUserId;
    private boolean isSavingProfile = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        initializeViews();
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

    private void setupButtons() {
        backButton.setOnClickListener(v -> finish());
        editProfileButton.setOnClickListener(v -> {setEditingMode(true);});
        saveProfileButton.setOnClickListener(v -> saveProfile());
        cancelProfileButton.setOnClickListener(v -> {setEditingMode(false);loadProfile();});
        changePasswordButton.setOnClickListener(v -> showChangePasswordDialog());
        logoutButton.setOnClickListener(v -> confirmLogout());
    }

    private void loadProfile() {
        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            redirectToLogin();
            return;
        }

        currentUserId = user.getUid();
        editProfileButton.setEnabled(false);
        changePasswordButton.setEnabled(false);
        logoutButton.setEnabled(false);

        db.collection("users")
                .document(currentUserId)
                .get()
                .addOnSuccessListener(this, document -> {

                    if (!document.exists()) {
                        redirectToLogin();
                        return;
                    }

                    Boolean active = document.getBoolean("active");

                    if (!Boolean.TRUE.equals(active)) {
                        redirectToLogin();
                        return;
                    }

                    displayProfile(document, user);

                    editProfileButton.setEnabled(true);
                    changePasswordButton.setEnabled(true);
                    logoutButton.setEnabled(true);
                })
                .addOnFailureListener(this, error -> {

                    editProfileButton.setEnabled(true);
                    changePasswordButton.setEnabled(true);
                    logoutButton.setEnabled(true);

                    showToast(R.string.profile_load_error);

                    android.util.Log.e(
                            "ProfileActivity",
                            "Failed to load profile",
                            error
                    );
                });
    }

    private void displayProfile(DocumentSnapshot document, FirebaseUser user) {
        String firstName = getSafeString(document, "firstName");
        String lastName = getSafeString(document, "lastName");
        String username = getSafeString(document, "username");
        String phone = getSafeString(document, "phone");
        String email = document.getString("email");

        if (email == null || email.isEmpty()) {
            email = user.getEmail();
        }

        String role = document.getString("role");

        firstNameInput.setText(firstName);
        lastNameInput.setText(lastName);
        usernameInput.setText(username);
        phoneInput.setText(phone);
        emailText.setText(email != null ? email : "—");

        profileNameText.setText((firstName + " " + lastName).trim().isEmpty()
                        ? username
                        : (firstName + " " + lastName).trim()
        );

        if ("admin".equals(role)) {
            profileRoleText.setText(R.string.profile_role_admin);
        } else {
            profileRoleText.setText(R.string.profile_role_driver);
        }

        accountStatusText.setText(R.string.profile_status_active);
        setEditingMode(false);
    }
    private String getSafeString(DocumentSnapshot document, String field) {
        String value = document.getString(field);
        return value != null ? value : "";
    }
    private void setEditingMode(boolean editing) {
        setFieldEditable(firstNameInput, editing);
        setFieldEditable(lastNameInput, editing);
        setFieldEditable(usernameInput, editing);
        setFieldEditable(phoneInput, editing);
        editProfileButton.setVisibility(editing ? View.GONE : View.VISIBLE);
        saveProfileButton.setVisibility(editing ? View.VISIBLE : View.GONE);
        cancelProfileButton.setVisibility(editing ? View.VISIBLE : View.GONE);
        changePasswordButton.setEnabled(!editing);
        logoutButton.setEnabled(!editing);
    }
    private void setFieldEditable(EditText field, boolean editable) {
        field.setFocusable(editable);
        field.setFocusableInTouchMode(editable);
        field.setClickable(editable);
        field.setCursorVisible(editable);
        field.setLongClickable(editable);
    }
    private void saveProfile() {
        if (isSavingProfile) {
            return;
        }

        String firstName = firstNameInput.getText().toString().trim();
        String lastName = lastNameInput.getText().toString().trim();
        String username = usernameInput.getText().toString().trim();
        String phone = phoneInput.getText().toString().trim();

        if (firstName.isEmpty() || lastName.isEmpty() || username.isEmpty() || phone.isEmpty()) {
            showToast(R.string.profile_required_fields);
            return;
        }

        if (currentUserId == null) {
            redirectToLogin();
            return;
        }

        isSavingProfile = true;
        saveProfileButton.setEnabled(false);
        cancelProfileButton.setEnabled(false);

        // Only fields allowed by Firestore security rules.
        Map<String, Object> updates = new HashMap<>();
        updates.put("firstName", firstName);
        updates.put("lastName", lastName);
        updates.put("username", username);
        updates.put("phone", phone);

        db.collection("users")
                .document(currentUserId)
                .update(updates)
                .addOnSuccessListener(this, unused -> {

                    isSavingProfile = false;
                    saveProfileButton.setEnabled(true);
                    cancelProfileButton.setEnabled(true);

                    setEditingMode(false);
                    profileNameText.setText(firstName + " " + lastName);
                    showToast(R.string.profile_update_success);
                    loadProfile();
                })
                .addOnFailureListener(this, error -> {
                    isSavingProfile = false;
                    saveProfileButton.setEnabled(true);
                    cancelProfileButton.setEnabled(true);
                    showToast(R.string.profile_update_error);
                    android.util.Log.e("ProfileActivity", "Profile update failed", error);
                });
    }

    private void showChangePasswordDialog() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || user.getEmail() == null) {
            redirectToLogin();
            return;
        }
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), dp(8), dp(24), dp(8));

        EditText currentPasswordInput = createPasswordInput(R.string.profile_current_password);
        EditText newPasswordInput = createPasswordInput(R.string.profile_new_password);
        EditText confirmPasswordInput = createPasswordInput(R.string.profile_confirm_password);

        form.addView(currentPasswordInput);
        addDialogField(form, newPasswordInput);
        addDialogField(form, confirmPasswordInput);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.profile_password_title)
                .setView(form)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.profile_password_save, null)
                .create();
        dialog.setOnShowListener(unused -> {
            Button positiveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE);

            positiveButton.setOnClickListener(v -> {
                String currentPassword = currentPasswordInput.getText().toString();
                String newPassword = newPasswordInput.getText().toString();
                String confirmPassword = confirmPasswordInput.getText().toString();
                if (currentPassword.isEmpty()) {
                    currentPasswordInput.setError(getString(R.string.profile_current_password_required));
                    return;
                }

                if (newPassword.length() < 6) {
                    newPasswordInput.setError(getString(R.string.profile_password_short));
                    return;
                }

                if (newPassword.equals(currentPassword)) {
                    newPasswordInput.setError(getString(R.string.profile_password_same));
                    return;
                }

                if (!newPassword.equals(confirmPassword)) {
                    confirmPasswordInput.setError(getString(R.string.profile_password_mismatch));
                    return;
                }

                updatePassword(user, currentPassword, newPassword, dialog, positiveButton);
            });
        });
        dialog.show();
    }

    private EditText createPasswordInput(int hintResource) {
        EditText input = new EditText(this);
        input.setLayoutParams(
                new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52))
        );

        input.setBackgroundResource(R.drawable.background_edittext);
        input.setPadding(dp(12), 0, dp(12), 0);
        input.setHint(hintResource);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setSingleLine(true);
        return input;
    }
    private void addDialogField(LinearLayout parent, EditText field) {
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) field.getLayoutParams();
        params.topMargin = dp(10);
        field.setLayoutParams(params);
        parent.addView(field);
    }

    private void updatePassword(FirebaseUser user, String currentPassword, String newPassword, AlertDialog dialog, Button positiveButton) {
        positiveButton.setEnabled(false);
        AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), currentPassword);

        // Re-authenticate before changing the password.
        user.reauthenticate(credential).addOnSuccessListener(this, unused -> {
                    user.updatePassword(newPassword)
                            .addOnSuccessListener(this, unusedUpdate -> {
                                showToast(R.string.profile_password_success);
                                dialog.dismiss();
                            })
                            .addOnFailureListener(this, error -> {

                                positiveButton.setEnabled(true);
                                Toast.makeText(this, error.getMessage() != null
                                                ? error.getMessage()
                                                : getString(
                                                R.string.profile_password_error
                                        ), Toast.LENGTH_LONG).show();
                            });
                })
                .addOnFailureListener(this, error -> {

                    positiveButton.setEnabled(true);

                    Toast.makeText(this, error.getMessage() != null
                                    ? error.getMessage()
                                    : getString(
                                    R.string.profile_password_error), Toast.LENGTH_LONG).show();
                });
    }
    private void confirmLogout() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.profile_logout_title)
                .setMessage(R.string.profile_logout_confirmation)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.profile_logout, (dialog, which) -> logout()).show();
    }
    private void logout() {
        auth.signOut();
        Intent intent = new Intent(ProfileActivity.this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
    private void redirectToLogin() {
        auth.signOut();
        Intent intent = new Intent(
                ProfileActivity.this,
                LoginActivity.class
        );

        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
    private void showToast(int messageResource) {
        Toast.makeText(this, messageResource, Toast.LENGTH_LONG).show();
    }
    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }
}
