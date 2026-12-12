package com.example.smartbin.models;
public class User {
    private String uid;
    private String firstName;
    private String lastName;
    private String username;
    private String email;
    private String phone;
    private String role;
    private boolean active;

    public User(String uid, String firstName, String lastName, String username, String email, String phone, String role, boolean active) {
        this.uid = uid;
        this.firstName = firstName;
        this.lastName = lastName;
        this.username = username;
        this.email = email;
        this.phone = phone;
        this.role = role;
        this.active = active;
    }
    public String getFullName() {
        String first = firstName != null ? firstName : "";
        String last = lastName != null ? lastName : "";
        String fullName = (first + " " + last).trim();
        return fullName.isEmpty() ? (username != null ? username : "") : fullName;
    }

    public boolean isAdmin() {
        return "admin".equals(role);
    }

    public boolean isDriver() {
        return "driver".equals(role);
    }

    public String getUid() {
        return uid;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getUsername() {
        return username;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }
}
