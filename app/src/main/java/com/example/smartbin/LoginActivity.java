package com.example.smartbin;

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
import com.google.firebase.analytics.FirebaseAnalytics;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;

public class LoginActivity extends AppCompatActivity {

    // global variables
    private FirebaseAuth auth;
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
        if(auth.getCurrentUser() != null) openHomeActivity();
    }
    private void access() {
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();

        // field verification
        if (email.isEmpty()) {
            emailInput.setError(getString(R.string.empty_field));
            return;
        }
        if(!Patterns.EMAIL_ADDRESS.matcher(email).matches()){
            emailInput.setError(getString(R.string.invalid_email));
            return;
        }
        if (password.isEmpty()) {
            passwordInput.setError(getString(R.string.empty_field));
            return;
        }

        auth.signInWithEmailAndPassword(email, password).addOnCompleteListener(this, task -> {
            setLoading(false);

            if (task.isSuccessful()) {
                analytics.logEvent("auth_login_success", null);
                openHomeActivity();
            } else {
                Exception exception = task.getException();

                Toast.makeText(
                        this,
                        exception instanceof FirebaseAuthException
                                ? R.string.authentication_error
                                : R.string.connection_error,
                        Toast.LENGTH_SHORT
                ).show();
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
               ? R.string.recovery_pass_sent : R.string.recovery_pass_error,
               Toast.LENGTH_SHORT).show());

    }
    private void openHomeActivity(){
        Intent intent = new Intent(this, HomeActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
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