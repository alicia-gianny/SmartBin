package com.example.smartbin.services;

import com.example.smartbin.models.User;
import com.example.smartbin.repositories.FirebaseAuthRepository;
import com.example.smartbin.repositories.UserRepository;
import com.google.firebase.auth.FirebaseUser;

public class RegistrationService {

    private final FirebaseAuthRepository authRepository;
    private final UserRepository userRepository;

    public RegistrationService() {
        authRepository = new FirebaseAuthRepository();
        userRepository = new UserRepository();
    }

    public interface RegistrationCallback {
        void onSuccess(User user);
        void onFailure(Exception error);
    }

    public void registerUser(
            String firstName,
            String lastName,
            String username,
            String phone,
            String email,
            String password,
            RegistrationCallback callback
    ) {

        authRepository.createAccount(email, password,
                new FirebaseAuthRepository.AuthCallback() {

                    @Override
                    public void onSuccess(FirebaseUser firebaseUser) {

                        if (firebaseUser == null) {
                            callback.onFailure(new IllegalStateException("Unable to retrieve Firebase user."));
                            return;
                        }

                        User user = new User(firebaseUser.getUid(), firstName, lastName, username, email, phone, "driver", true);

                        userRepository.createUserProfile(
                                user, error -> {

                                    if (error == null) {
                                        callback.onSuccess(user);
                                    } else {
                                        rollbackAccount(error, callback);
                                    }
                                }
                        );
                    }
                    @Override
                    public void onFailure(Exception error) {
                        callback.onFailure(error);
                    }
                }
        );
    }

    private void rollbackAccount(Exception originalError, RegistrationCallback callback) {

        authRepository.deleteCurrentUser(error -> {
            if (error != null) {
                authRepository.signOut();
            }
            callback.onFailure(originalError);
        });
    }
}
