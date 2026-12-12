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
import com.example.smartbin.models.User;
import com.example.smartbin.services.AuthService;
import com.example.smartbin.services.UserService;
import com.google.firebase.analytics.FirebaseAnalytics;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;

public class LoginActivity extends AppCompatActivity {

    private AuthService authService;
    private UserService userService;
    private FirebaseAnalytics analytics;
    private EditText emailInput;
    private EditText passwordInput;
    private Button buttonLogIn;
    private ProgressBar progressBar;
    private boolean isRedirecting = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        authService = new AuthService();
        userService = new UserService();
        analytics = FirebaseAnalytics.getInstance(this);

        emailInput = findViewById(R.id.EditTextEmailAddress);
        passwordInput = findViewById(R.id.EditTextPassword);
        buttonLogIn = findViewById(R.id.ButtonSignIn);
        progressBar = findViewById(R.id.ProgressBarLogin);

        TextView createAccount = findViewById(R.id.TextViewCreateAccount);
        TextView forgetPassword = findViewById(R.id.TextViewForgetPassword);

        analytics.logEvent("auth_screen_open", null);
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

        FirebaseUser currentUser = authService.getCurrentUser();

        if (currentUser != null) {
            setLoading(true);
            checkUserRoleAndRedirect(currentUser);
        }
    }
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

        FirebaseUser currentUser = authService.getCurrentUser();

        if (currentUser != null) {
            checkUserRoleAndRedirect(currentUser);
            return;
        }

        authService.signIn(email, password, new AuthService.AuthCallback() {
            @Override
            public void onSuccess(FirebaseUser user) {
                analytics.logEvent("auth_login_success", null);
                if (user != null) {
                    checkUserRoleAndRedirect(user);
                } else {
                    setLoading(false);
                    Toast.makeText(LoginActivity.this, R.string.unable_retrieve_user, Toast.LENGTH_SHORT).show();
                }
            }
            @Override
            public void onFailure(Exception error) {
                setLoading(false);
                int message = error instanceof FirebaseAuthException
                        ? R.string.authentication_error
                        : R.string.connection_error;
                Toast.makeText(LoginActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void recoverPassword() {
        String email = emailInput.getText().toString().trim();
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError(getString(R.string.invalid_email));
            emailInput.requestFocus();
            return;
        }
        authService.recoverPassword(email, error -> {
            Toast.makeText(LoginActivity.this, error == null ? R.string.recovery_pass_sent : R.string.recovery_pass_error, Toast.LENGTH_SHORT).show();
        });
    }

    private void checkUserRoleAndRedirect(FirebaseUser firebaseUser) {
        if (isRedirecting) {
            return;
        }

        userService.validateUser(firebaseUser.getUid(), new UserService.ValidationCallback() {
                    @Override
                    public void onSuccess(User user) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        isRedirecting = true;

                        if ("driver".equals(user.getRole())) {
                            openActivity(HomeActivity.class);

                        } else if ("admin".equals(user.getRole())) {
                            openActivity(AdminHomeActivity.class);
                        }
                    }
                    @Override
                    public void onFailure(String errorCode, Exception error) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        setLoading(false);

                        if (UserService.PROFILE_NOT_FOUND.equals(errorCode)) {
                            authService.signOut();
                            Toast.makeText(LoginActivity.this, R.string.profile_notFound, Toast.LENGTH_LONG).show();
                        } else if (UserService.ACCOUNT_INACTIVE.equals(errorCode)) {
                            authService.signOut();
                            Toast.makeText(LoginActivity.this, R.string.account_inactive, Toast.LENGTH_LONG).show();
                        } else if (UserService.INVALID_ROLE.equals(errorCode)) {
                            authService.signOut();
                            Toast.makeText(LoginActivity.this, R.string.invalid_role, Toast.LENGTH_LONG).show();
                        } else {
                            Toast.makeText(LoginActivity.this, R.string.unable_retrieve_user, Toast.LENGTH_LONG).show();
                        }
                    }
                }
        );
    }
    private void openActivity(Class<?> destination) {

        setLoading(false);
        Intent intent = new Intent(this, destination);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
    private void setLoading(boolean isLoading) {
        progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        buttonLogIn.setEnabled(!isLoading);
    }
}