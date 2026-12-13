package com.example.smartbin.services;

import com.example.smartbin.models.User;
import com.example.smartbin.repositories.UserRepository;
import com.example.smartbin.repositories.HistoryRepository;
import com.google.firebase.auth.FirebaseUser;

public class AdminService {
    private final AuthService authService;
    private final UserRepository userRepository;
    private final HistoryRepository historyRepository;

    public AdminService() {
        authService = new AuthService();
        userRepository = new UserRepository();
        historyRepository = new HistoryRepository();
    }

    public interface AdminCallback {
        void onSuccess(User admin);
        void onFailure(Exception error);
    }

    public void verifyAdmin(AdminCallback callback) {
        FirebaseUser currentUser = authService.getCurrentUser();
        if (currentUser == null) {
            callback.onSuccess(null);
            return;
        }

        userRepository.getUserById(currentUser.getUid(), new UserRepository.UserCallback() {
                @Override
                public void onSuccess(User user) {
                    if (user != null && user.isActive() && user.isAdmin()) {
                        callback.onSuccess(user);
                    } else {
                        callback.onSuccess(null);
                    }
                }
                @Override
                public void onFailure(Exception error) {
                    callback.onFailure(error);
                }
            }
        );
    }

    public void loadDrivers(UserRepository.UsersCallback callback) {
        userRepository.getAllDrivers(callback);
    }

    public void loadDriver(String driverId, UserRepository.UserCallback callback) {
        userRepository.getUserById(driverId, new UserRepository.UserCallback() {
                @Override
                public void onSuccess(User user) {

                    if (user != null && user.isDriver()) {
                        callback.onSuccess(user);
                    } else {
                        callback.onSuccess(null);
                    }
                }
                @Override
                public void onFailure(Exception error) {
                    callback.onFailure(error);
                }
            }
        );
    }

    public void updateDriverStatus(String driverId, boolean active, UserRepository.OperationCallback callback) {
        FirebaseUser currentUser = authService.getCurrentUser();
        if (currentUser == null
                || driverId == null
                || driverId.trim().isEmpty()
                || currentUser.getUid().equals(driverId)) {
            callback.onComplete(new IllegalArgumentException("Invalid driver"));
            return;
        }
        userRepository.updateUserStatus(driverId, active, callback);
    }

    public void loadDriverHistory(String driverId, HistoryRepository.OnHistoryLoadedListener listener) {
        historyRepository.loadDriverHistory(driverId, listener);
    }

    public void signOut() {
        authService.signOut();
    }
}