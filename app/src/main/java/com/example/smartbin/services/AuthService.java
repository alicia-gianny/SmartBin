package com.example.smartbin.services;

import com.example.smartbin.repositories.FirebaseAuthRepository;
import com.google.firebase.auth.FirebaseUser;

public class AuthService {
    private final FirebaseAuthRepository authRepository;
    public AuthService() {
        authRepository = new FirebaseAuthRepository();
    }

    public interface AuthCallback {
        void onSuccess(FirebaseUser user);
        void onFailure(Exception error);
    }
    public interface OperationCallback {
        void onComplete(Exception error);
    }
    public FirebaseUser getCurrentUser() {
        return authRepository.getCurrentUser();
    }
    public void signIn(String email, String password, AuthCallback callback) {
        authRepository.signIn(email, password, new FirebaseAuthRepository.AuthCallback() {
            @Override
            public void onSuccess(FirebaseUser user) {
                callback.onSuccess(user);
            }
            @Override
            public void onFailure(Exception error) {
                callback.onFailure(error);
            }
        });
    }
    public void recoverPassword(String email, OperationCallback callback) {
        authRepository.sendPasswordResetEmail(email, callback::onComplete);
    }

    public void changePassword(String currentPassword, String newPassword, OperationCallback callback) {

        FirebaseUser user = authRepository.getCurrentUser();

        if (user == null || user.getEmail() == null) {
            callback.onComplete(new IllegalStateException("No authenticated user"));
            return;
        }

        authRepository.reauthenticate(user, currentPassword, error -> {
                if (error != null) {
                    callback.onComplete(error);
                    return;
                }

                authRepository.updatePassword(
                        user,
                        newPassword,
                        callback::onComplete
                );
            }
        );
    }
    public void signOut() {
        authRepository.signOut();
    }
}
