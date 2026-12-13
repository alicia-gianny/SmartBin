
package com.example.smartbin.repositories;

import com.example.smartbin.models.User;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

public class UserRepository {

    private final FirebaseFirestore db;

    public UserRepository() {
        db = FirebaseFirestore.getInstance();
    }

    public interface UserCallback {
        void onSuccess(User user);
        void onFailure(Exception error);
    }

    public interface OperationCallback {
        void onComplete(Exception error);
    }

    public interface UsersCallback {
        void onSuccess(List<User> users);
        void onFailure(Exception error);
    }

    public void getUserById(String uid, UserCallback callback) {
        db.collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(document -> {

                    if (!document.exists()) {
                        callback.onSuccess(null);
                        return;
                    }

                    User user = mapUser(document);
                    callback.onSuccess(user);
                })
                .addOnFailureListener(callback::onFailure);
    }

    public void createUserProfile(User user, OperationCallback callback) {
        Map<String, Object> profile = new HashMap<>();

        profile.put("firstName", user.getFirstName());
        profile.put("lastName", user.getLastName());
        profile.put("username", user.getUsername());
        profile.put("phone", user.getPhone());
        profile.put("email", user.getEmail());
        profile.put("role", user.getRole());
        profile.put("active", user.isActive());

        db.collection("users")
                .document(user.getUid())
                .set(profile)
                .addOnSuccessListener(unused -> callback.onComplete(null))
                .addOnFailureListener(callback::onComplete);
    }
    public void getAllDrivers(UsersCallback callback) {
        db.collection("users")
                .whereEqualTo("role", "driver")
                .get()
                .addOnSuccessListener(documents -> {
                    List<User> drivers = new ArrayList<>();
                    for (DocumentSnapshot document : documents) {
                        drivers.add(mapUser(document));
                    }
                    drivers.sort((first, second) -> first.getFullName().compareToIgnoreCase(second.getFullName()));
                    callback.onSuccess(drivers);
                })
                .addOnFailureListener(callback::onFailure);
    }

    private User mapUser(DocumentSnapshot document) {
        return new User(document.getId(), document.getString("firstName"),
                document.getString("lastName"), document.getString("username"), document.getString("email"),
                document.getString("phone"), document.getString("role"), // the role user is driver as default on Firebase
                Boolean.TRUE.equals(document.getBoolean("active")) // active as default
        );
    }

    public void updateUserProfile(String uid, String firstName, String lastName, String username, String phone, OperationCallback callback) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("firstName", firstName);
        updates.put("lastName", lastName);
        updates.put("username", username);
        updates.put("phone", phone);

        db.collection("users")
                .document(uid)
                .update(updates)
                .addOnSuccessListener(unused -> callback.onComplete(null))
                .addOnFailureListener(callback::onComplete);
    }
    public void updateUserStatus(String uid, boolean active, OperationCallback callback) {
        db.collection("users")
                .document(uid)
                .update("active", active)
                .addOnSuccessListener(unused -> callback.onComplete(null))
                .addOnFailureListener(callback::onComplete);
    }
}
