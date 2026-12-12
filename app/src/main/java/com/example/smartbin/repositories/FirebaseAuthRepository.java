package com.example.smartbin.repositories;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;

public class FirebaseAuthRepository {

    private final FirebaseAuth auth;
    public FirebaseAuthRepository() {
        auth = FirebaseAuth.getInstance();
    }

    public interface AuthCallback {
        void onSuccess(FirebaseUser user);
        void onFailure(Exception error);
    }

    public interface OperationCallback {
        void onComplete(Exception error);
    }
    public FirebaseUser getCurrentUser() {
        return auth.getCurrentUser();
    }
    public void signIn(
            String email,
            String password,
            AuthCallback callback
    ) {
        auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        callback.onSuccess(auth.getCurrentUser());
                    } else {
                        callback.onFailure(task.getException());
                    }
                });
    }

    // create an account with email and password - used on RegisterActivity
    public void createAccount(String email, String password, AuthCallback callback) {
        auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        callback.onSuccess(auth.getCurrentUser());
                    } else {
                        callback.onFailure(task.getException());
                    }
                });
    }

    public void sendPasswordResetEmail(String email, OperationCallback callback) {
        auth.sendPasswordResetEmail(email)
                .addOnCompleteListener(task -> {
                    callback.onComplete(
                            task.isSuccessful() ? null : task.getException()
                    );
                });
    }

    // delete an account if we  can't save a profile - used on RegisterActivity
    public void deleteCurrentUser(OperationCallback callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.onComplete(null);
            return;
        }

        user.delete().addOnCompleteListener(task -> {
            callback.onComplete(task.isSuccessful() ? null : task.getException());
        });
    }

    public void reauthenticate(FirebaseUser user, String currentPassword, OperationCallback callback) {
        if (user == null || user.getEmail() == null) {
            callback.onComplete(new IllegalStateException("No authenticated user"));
            return;
        }

        AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), currentPassword);
        user.reauthenticate(credential)
                .addOnSuccessListener(unused -> callback.onComplete(null))
                .addOnFailureListener(callback::onComplete);
    }

    public void updatePassword(FirebaseUser user, String newPassword, OperationCallback callback) {
        if (user == null) {
            callback.onComplete(new IllegalStateException("No authenticated user"));
            return;
        }

        user.updatePassword(newPassword)
                .addOnSuccessListener(unused -> callback.onComplete(null))
                .addOnFailureListener(callback::onComplete);
    }
    public void signOut() {
        auth.signOut();
    }
}