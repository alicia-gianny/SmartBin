package com.example.smartbin.services;

import com.example.smartbin.models.User;
import com.example.smartbin.repositories.UserRepository;

public class UserService {

    private final UserRepository userRepository;
    public static final String PROFILE_NOT_FOUND = "PROFILE_NOT_FOUND";
    public static final String ACCOUNT_INACTIVE = "ACCOUNT_INACTIVE";
    public static final String INVALID_ROLE = "INVALID_ROLE";
    public static final String DATA_ERROR = "DATA_ERROR";

    public UserService() {
        userRepository = new UserRepository();
    }
    public interface ValidationCallback {
        void onSuccess(User user);
        void onFailure(String errorCode, Exception error);
    }
    public void validateUser(String uid, ValidationCallback callback) {
        userRepository.getUserById(uid, new UserRepository.UserCallback() {
            @Override
            public void onSuccess(User user) {
                if (user == null) {
                    callback.onFailure(PROFILE_NOT_FOUND, null);
                    return;
                }
                if (!user.isActive()) {
                    callback.onFailure(ACCOUNT_INACTIVE, null);
                    return;
                }
                if (!"driver".equals(user.getRole()) && !"admin".equals(user.getRole())) {
                    callback.onFailure(INVALID_ROLE, null);
                    return;
                }
                callback.onSuccess(user);
            }

            @Override
            public void onFailure(Exception error) {
                callback.onFailure(DATA_ERROR, error);
            }
        });
    }
}
