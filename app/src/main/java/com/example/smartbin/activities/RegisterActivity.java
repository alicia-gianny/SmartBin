package com.example.smartbin.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import com.example.smartbin.R;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import java.util.HashMap;
import java.util.Map;


public class RegisterActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private EditText firstNameInput;
    private EditText lastNameInput;
    private EditText userNameInput;
    private EditText phoneNumberInput;
    private EditText emailInput;
    private EditText confirmEmailInput;
    private EditText passwordInput;
    private EditText confirmPasswordInput;
    private Button createAccountButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        firstNameInput = findViewById(R.id.EditTextFirstName);
        lastNameInput = findViewById(R.id.EditTextLastName);
        userNameInput = findViewById(R.id.EditTextUserName);
        phoneNumberInput = findViewById(R.id.EditTextPhone);
        emailInput = findViewById(R.id.EditTextEmailAddress);
        confirmEmailInput = findViewById(R.id.EditTextConfirmEmail);
        passwordInput = findViewById(R.id.EditTextPassword);
        confirmPasswordInput = findViewById(R.id.EditTextConfirmPassword);
        createAccountButton = findViewById(R.id.ButtonCreateAccount);

        // listeners functions
        createAccountButton.setOnClickListener(v -> createAccount());
    }

    private void createAccount() {

        if (!validateFields()) {
            return;
        }

        setLoading(true);

        FirebaseUser currentUser = auth.getCurrentUser();

        if (currentUser != null) {
            saveUserProfile(currentUser.getUid());
            return;
        }

        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();

        auth.createUserWithEmailAndPassword(email, password).addOnCompleteListener(this, task -> {

            if (task.isSuccessful()) {

                FirebaseUser user = auth.getCurrentUser();

                if (user != null) {
                    saveUserProfile(user.getUid());
                } else {
                    setLoading(false);
                    Toast.makeText(this,
                            getString(R.string.error_retrieve_account),
                            Toast.LENGTH_LONG).show();
                }

            } else {
                setLoading(false);
                handleAuthError(task.getException());
            }
        });
    }

    private void saveUserProfile(String userId) {

        String firstName = firstNameInput.getText().toString().trim();
        String lastName = lastNameInput.getText().toString().trim();
        String username = userNameInput.getText().toString().trim();
        String phone = phoneNumberInput.getText().toString().trim();
        String email = emailInput.getText().toString().trim();

        Map<String, Object> profile = new HashMap<>();

        profile.put("firstName", firstName);
        profile.put("lastName", lastName);
        profile.put("username", username);
        profile.put("phone", phone);
        profile.put("email", email);
        profile.put("role", "driver"); // driver as default - only the system admin have the permission to change
        profile.put("active", true); // active as default - only the system admin have the permission to change

        db.collection("users")
                .document(userId)
                .set(profile)
                .addOnSuccessListener(this, unused -> {

                    setLoading(false);

                    Intent intent = new Intent(
                            RegisterActivity.this,
                            HomeActivity.class
                    );

                    intent.addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK
                                    | Intent.FLAG_ACTIVITY_CLEAR_TASK
                    );

                    startActivity(intent);
                    finish();

                })
                .addOnFailureListener(this, this::handleFirestoreError);
    }

    private boolean validateFields() {

        String firstName = firstNameInput.getText().toString().trim();
        String lastName = lastNameInput.getText().toString().trim();
        String username = userNameInput.getText().toString().trim();
        String phone = phoneNumberInput.getText().toString().trim();

        String email = emailInput.getText().toString().trim();
        String confirmEmail = confirmEmailInput.getText().toString().trim();

        String password = passwordInput.getText().toString();
        String confirmPassword = confirmPasswordInput.getText().toString();


        if (firstName.isEmpty()) {
            firstNameInput.setError(getString(R.string.empty_field));
            firstNameInput.requestFocus();
            return false;
        }

        if (lastName.isEmpty()) {
            lastNameInput.setError(getString(R.string.empty_field));
            lastNameInput.requestFocus();
            return false;
        }

        if (username.isEmpty()) {
            userNameInput.setError(getString(R.string.empty_field));
            userNameInput.requestFocus();
            return false;
        }

        if (email.isEmpty()) {
            emailInput.setError(getString(R.string.empty_field));
            emailInput.requestFocus();
            return false;
        }

        if (phone.isEmpty()){
            phoneNumberInput.setError(getString(R.string.empty_field));
            phoneNumberInput.requestFocus();
            return false;
        }

        String phoneDigits = phone.replaceAll("\\D", "");

        if (!Patterns.PHONE.matcher(phone).matches()
                || phoneDigits.length() < 9
                || phoneDigits.length() > 15) {
            phoneNumberInput.setError(getString(R.string.invalid_phone_number));
            phoneNumberInput.requestFocus();
            return false;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError(getString(R.string.invalid_email));
            emailInput.requestFocus();
            return false;
        }

        if (confirmEmail.isEmpty()) {
            confirmEmailInput.setError(getString(R.string.confirm_email));
            confirmEmailInput.requestFocus();
            return false;
        }

        if (!email.equalsIgnoreCase(confirmEmail)) {
            confirmEmailInput.setError(getString(R.string.error_email_match));
            confirmEmailInput.requestFocus();
            return false;
        }

        if (password.isEmpty()) {
            passwordInput.setError(getString(R.string.empty_field));
            passwordInput.requestFocus();
            return false;
        }

        if (password.length() < 8) {
            passwordInput.setError(getString(R.string.short_password));
            passwordInput.requestFocus();
            return false;
        }

        if (confirmPassword.isEmpty()) {
            confirmPasswordInput.setError(getString(R.string.confirm_password));
            confirmPasswordInput.requestFocus();
            return false;
        }

        if (!password.equals(confirmPassword)) {
            confirmPasswordInput.setError(getString(R.string.error_password_match));
            confirmPasswordInput.requestFocus();
            return false;
        }

        return true;
    }

    private void handleAuthError(Exception error) {

        String message;

        if (error instanceof FirebaseAuthUserCollisionException) {
            message = getString(R.string.email_already_registered);
        } else if (error instanceof FirebaseAuthWeakPasswordException) {
            message = getString(R.string.week_password);
        } else if (error instanceof FirebaseAuthInvalidCredentialsException) {
            message = getString(R.string.invalid_email);
        } else if (error instanceof FirebaseNetworkException) {
            message = getString(R.string.network_error);
        } else {
            message = getString(R.string.unable_create_account);
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
    private void handleFirestoreError(Exception error) {
        setLoading(false);
        String message;

        if (error instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException firestoreError = (FirebaseFirestoreException) error;

            switch (firestoreError.getCode()) {
                case PERMISSION_DENIED:
                    message = getString(R.string.not_permitted_create_account);
                    break;
                case UNAVAILABLE:
                    message = getString(R.string.service_unavailable);
                    break;
                case UNAUTHENTICATED:
                    message = getString(R.string.sign_in_again);
                    break;
                default:
                    message = getString(R.string.error_saving_profile);
                    break;
            }
        } else {
            message = getString(R.string.unexpected_error);
        }

        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
    private void setLoading(boolean loading) {
        createAccountButton.setEnabled(!loading);
        createAccountButton.setAlpha(loading ? 0.6f : 1.0f);
    }
}