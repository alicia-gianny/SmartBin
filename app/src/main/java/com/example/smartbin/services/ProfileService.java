package com.example.smartbin.services;

import com.example.smartbin.models.User;
import com.example.smartbin.repositories.UserRepository;
import com.google.firebase.auth.FirebaseUser;

public class ProfileService {

    private final UserRepository userRepository;
    private final AuthService authService;

    public ProfileService() {
        userRepository = new UserRepository();
        authService = new AuthService();
    }

    public interface ProfileCallback {
        void onSuccess(User user);
        void onFailure(Exception error);
    }

    public interface OperationCallback {
        void onComplete(Exception error);
    }

    public enum PasswordValidationResult {VALID, CURRENT_PASSWORD_REQUIRED, PASSWORD_TOO_SHORT,
        PASSWORD_SAME, PASSWORD_MISMATCH}

    public FirebaseUser getCurrentUser() {
        return authService.getCurrentUser();
    }

    public void loadProfile(ProfileCallback callback) {
        FirebaseUser currentUser = getCurrentUser();
        if (currentUser == null) {
            callback.onSuccess(null);
            return;
        }

        userRepository.getUserById(currentUser.getUid(), new UserRepository.UserCallback() {
                    @Override
                    public void onSuccess(User user) {
                        callback.onSuccess(user);
                    }
                    @Override
                    public void onFailure(Exception error) {
                        callback.onFailure(error);
                    }
                }
        );
    }

    public boolean isValidProfile(User user) {
        return user != null
                && user.isActive()
                && (user.isDriver() || user.isAdmin());
    }

    public boolean validateProfileData(String firstName, String lastName, String username, String phone) {
        return !isBlank(firstName)
                && !isBlank(lastName)
                && !isBlank(username)
                && !isBlank(phone);
    }

    public void updateProfile(String firstName, String lastName, String username,
            String phone, OperationCallback callback) {

        FirebaseUser currentUser = getCurrentUser();

        if (currentUser == null) {
            callback.onComplete(new IllegalStateException("No authenticated user"));
            return;
        }

        if (!validateProfileData(firstName, lastName, username, phone)) {
            callback.onComplete(new IllegalArgumentException("Invalid profile data"));
            return;
        }

        userRepository.updateUserProfile(currentUser.getUid(), firstName.trim(), lastName.trim(), username.trim(),
                phone.trim(), callback::onComplete);
    }

    public PasswordValidationResult validatePassword(String currentPassword, String newPassword, String confirmPassword) {
        if (currentPassword == null || currentPassword.isEmpty()) {
            return PasswordValidationResult.CURRENT_PASSWORD_REQUIRED;
        }
        if (newPassword == null || newPassword.length() < 6) {
            return PasswordValidationResult.PASSWORD_TOO_SHORT;
        }
        if (newPassword.equals(currentPassword)) {
            return PasswordValidationResult.PASSWORD_SAME;
        }
        if (!newPassword.equals(confirmPassword)) {
            return PasswordValidationResult.PASSWORD_MISMATCH;
        }
        return PasswordValidationResult.VALID;
    }

    public void changePassword(String currentPassword, String newPassword, String confirmPassword, OperationCallback callback) {
        PasswordValidationResult validationResult = validatePassword(currentPassword, newPassword, confirmPassword);
        if (validationResult != PasswordValidationResult.VALID) {
            callback.onComplete(new IllegalArgumentException(validationResult.name()));
            return;
        }
        authService.changePassword(currentPassword, newPassword, callback::onComplete);
    }

    public void signOut() {
        authService.signOut();
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}