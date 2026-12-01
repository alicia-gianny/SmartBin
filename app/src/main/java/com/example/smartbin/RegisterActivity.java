package com.example.smartbin;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;


public class RegisterActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private EditText firstNameInput;
    private EditText lastNameInput;
    private EditText userNameInput;
    private EditText emailInput;
    private EditText confirmEmailInput;
    private EditText passwordInput;
    private EditText confirmPasswordInput;
    private EditText dateBirthInput;

    private RadioGroup genderInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        firstNameInput = findViewById(R.id.EditTextFirstName);
        lastNameInput = findViewById(R.id.EditTextLastName);
        userNameInput = findViewById(R.id.EditTextUserName);
        emailInput = findViewById(R.id.EditTextEmailAddress);
        confirmEmailInput = findViewById(R.id.EditTextConfirmEmail);
        passwordInput = findViewById(R.id.EditTextPassword);
        confirmPasswordInput = findViewById(R.id.EditTextConfirmPassword);
        dateBirthInput = findViewById(R.id.EditTextDateBirth);
        genderInput = findViewById(R.id.RadioGroupGender);
        Button createAccountButton = findViewById(R.id.ButtonCreateAccount);

        // listeners functions
        dateBirthInput.setOnClickListener(v -> showDatePicker());
        createAccountButton.setOnClickListener(v -> createAccount());
    }

    private void createAccount() {

        if (!validateFields()) { // verify if all fields are correct
            return;
        }

        String firstName = firstNameInput.getText().toString().trim();
        String lastName = lastNameInput.getText().toString().trim();
        String username = userNameInput.getText().toString().trim();
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();
        String dateOfBirth = dateBirthInput.getText().toString().trim();

        int selectedGenderId = genderInput.getCheckedRadioButtonId();
        RadioButton selectedGender = findViewById(selectedGenderId);
        String gender = selectedGender.getText().toString();

        auth.createUserWithEmailAndPassword(email, password).addOnCompleteListener(this, task -> {

            if (task.isSuccessful()) {
                assert auth.getCurrentUser() != null;
                String userId = auth.getCurrentUser().getUid();

                Map<String, Object> profile = new HashMap<>();

                profile.put("firstName", firstName);
                profile.put("lastName", lastName);
                profile.put("username", username);
                profile.put("email", email);
                profile.put("dateOfBirth", dateOfBirth);
                profile.put("gender", gender);

                db.collection("users")
                    .document(userId)
                    .set(profile)
                    .addOnSuccessListener(unused -> {
                        Intent intent = new Intent(this, HomeActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                        finish();
                    })
                    .addOnFailureListener(this::handleFirestoreError);

            } else {

                Toast.makeText(this,
                        "Registration failed: " + task.getException().getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void backToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    private void showDatePicker() {
        Calendar calendar = Calendar.getInstance();

        int year = calendar.get(Calendar.YEAR);
        int month = calendar.get(Calendar.MONTH);
        int day = calendar.get(Calendar.DAY_OF_MONTH);

        DatePickerDialog datePickerDialog = new DatePickerDialog(
                this,
                (view, selectedYear, selectedMonth, selectedDay) -> {
                    String date = String.format(
                            Locale.getDefault(),
                            "%02d/%02d/%04d",
                            selectedDay,
                            selectedMonth + 1,
                            selectedYear
                    );
                    dateBirthInput.setText(date);
                },
                year,
                month,
                day
        );

        datePickerDialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        datePickerDialog.show();
    }

    private boolean validateFields() {

        String firstName = firstNameInput.getText().toString().trim();
        String lastName = lastNameInput.getText().toString().trim();
        String username = userNameInput.getText().toString().trim();

        String email = emailInput.getText().toString().trim();
        String confirmEmail = confirmEmailInput.getText().toString().trim();

        String password = passwordInput.getText().toString();
        String confirmPassword = confirmPasswordInput.getText().toString();

        String dateOfBirth = dateBirthInput.getText().toString().trim();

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

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError(getString(R.string.empty_field));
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

        if (dateOfBirth.isEmpty()) {
            dateBirthInput.setError(getText(R.string.empty_field));
            dateBirthInput.requestFocus();
            return false;
        }

        if (genderInput.getCheckedRadioButtonId() == -1) {
            Toast.makeText(this, getText(R.string.gender_empty), Toast.LENGTH_SHORT).show();
            return false;
        }

        return true;
    }
    private void handleFirestoreError(Exception error) {
        String message;

        if (error instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException firestoreError = (FirebaseFirestoreException) error;

            switch (firestoreError.getCode()) {
                case PERMISSION_DENIED:
                    message = "You do not have permission to save your profile.";
                    break;
                case UNAVAILABLE:
                    message = "Service unavailable. Check your internet connection.";
                    break;
                case UNAUTHENTICATED:
                    message = "Please sign in again.";
                    break;
                default:
                    message = "An error occurred while saving your profile.";
                    break;
            }
        } else {
            message = "Unexpected error while saving your profile.";
        }

        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }


}