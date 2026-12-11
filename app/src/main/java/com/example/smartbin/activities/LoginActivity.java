package com.example.smartbin.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import com.example.smartbin.R;
import com.google.firebase.analytics.FirebaseAnalytics;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class LoginActivity extends AppCompatActivity {

    // global variables
    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private FirebaseAnalytics analytics;
    private EditText emailInput;
    private EditText passwordInput;
    private Button buttonLogIn;
    private ProgressBar progressBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        analytics = FirebaseAnalytics.getInstance(this);
        emailInput = findViewById(R.id.EditTextEmailAddress);
        passwordInput = findViewById(R.id.EditTextPassword);
        analytics.logEvent("auth_screen_open", null);
        buttonLogIn = findViewById(R.id.ButtonSignIn);
        progressBar = findViewById(R.id.ProgressBarLogin);

        // local variables
        TextView createAccount = findViewById(R.id.TextViewCreateAccount);
        TextView forgetPassword = findViewById(R.id.TextViewForgetPassword);

        // listeners functions
        buttonLogIn.setOnClickListener(v -> access());
        createAccount.setOnClickListener(v -> {
            Intent intent = new Intent(LoginActivity.this, RegisterActivity.class);
            startActivity(intent);
        });
        forgetPassword.setOnClickListener(v -> recoverPassword());
    }

    @Override
    protected void onStart() {
        super.onStart();
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser != null) {
            setLoading(true);
            checkUserRoleAndRedirect(currentUser);
        }
    }
    // the access function verify the fields email and password to authenticate with firebase
    private void access() {

        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();

        if (email.isEmpty()) {
            emailInput.setError(getString(R.string.empty_field));
            emailInput.requestFocus();
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError(getString(R.string.invalid_email));
            emailInput.requestFocus();
            return;
        }
        if (password.isEmpty()) {
            passwordInput.setError(getString(R.string.empty_field));
            passwordInput.requestFocus();
            return;
        }

        setLoading(true);
        FirebaseUser currentUser = auth.getCurrentUser();

        if (currentUser != null) {
            checkUserRoleAndRedirect(currentUser);
            return;
        }

        auth.signInWithEmailAndPassword(email, password).addOnCompleteListener(this, task -> {

            if (task.isSuccessful()) {
                analytics.logEvent("auth_login_success", null);
                FirebaseUser user = auth.getCurrentUser();

                if (user != null) {
                    checkUserRoleAndRedirect(user);
                } else {
                    setLoading(false);
                    Toast.makeText(this, getText(R.string.unable_retrieve_user), Toast.LENGTH_SHORT).show();
                }
            } else {
                setLoading(false);
                Exception exception = task.getException();
                Toast.makeText(this,
                    exception instanceof FirebaseAuthException ? R.string.authentication_error : R.string.connection_error,
                    Toast.LENGTH_SHORT).show();
            }
        });
    }
    private void recoverPassword() {
        String email = emailInput.getText().toString().trim();
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()){
            emailInput.setError(getString(R.string.invalid_email));
            return;
        }

        auth.sendPasswordResetEmail(email).addOnCompleteListener(this, task ->
           Toast.makeText(this, task.isSuccessful()
                   ? R.string.recovery_pass_sent
                   : R.string.recovery_pass_error, Toast.LENGTH_SHORT).show());
    }
    private void checkUserRoleAndRedirect(FirebaseUser user) {

        db.collection("users")
                .document(user.getUid()).get().addOnSuccessListener(this, document -> {
                    if (!document.exists()) {
                        auth.signOut();
                        setLoading(false);
                        Toast.makeText(this, getString(R.string.profile_notFound), Toast.LENGTH_LONG).show();
                        return;
                    }

                    Boolean active = document.getBoolean("active");

                    if (!Boolean.TRUE.equals(active)) {
                        auth.signOut();
                        setLoading(false);
                        Toast.makeText(this, getString(R.string.account_inactive), Toast.LENGTH_LONG).show();
                        return;
                    }

                    String role = document.getString("role");

                    if ("driver".equals(role)) {
                        openActivity(HomeActivity.class);
                    } else if ("admin".equals(role)) {
                        openActivity(AdminHomeActivity.class);
                    } else {
                        auth.signOut();
                        setLoading(false);
                        Toast.makeText(this, getString(R.string.invalid_role), Toast.LENGTH_LONG).show();
                    }
                })
                .addOnFailureListener(this, error -> {
                    setLoading(false);
                    Toast.makeText(this, getString(R.string.unable_retrieve_user), Toast.LENGTH_LONG).show();
                });
    }
    private void openActivity(Class<?> destination) {
        setLoading(false);
        Intent intent = new Intent(this, destination);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    // function to block the button Sing In while verifying the access
    private void setLoading(boolean isLoading) {
        if (isLoading) {
            progressBar.setVisibility(View.VISIBLE);
            buttonLogIn.setEnabled(false);
        } else {
            progressBar.setVisibility(View.GONE);
            buttonLogIn.setEnabled(true);
        }
    }
}