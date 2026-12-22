package com.example.ict602_project.model;

public class User {

    private String uid;
    private String name;
    private String studentId;
    private String email;
    private String role;   // "student" or "organiser"

    // Empty constructor (required by Firebase)
    public User() {
    }

    public User(String uid, String name, String studentId, String email, String role) {
        this.uid = uid;
        this.name = name;
        this.studentId = studentId;
        this.email = email;
        this.role = role;
    }

    // Getters
    public String getUid() { return uid; }
    public String getName() { return name; }
    public String getStudentId() { return studentId; }
    public String getEmail() { return email; }
    public String getRole() { return role; }

    // Setters (Firebase uses these when reading data)
    public void setUid(String uid) { this.uid = uid; }
    public void setName(String name) { this.name = name; }
    public void setStudentId(String studentId) { this.studentId = studentId; }
    public void setEmail(String email) { this.email = email; }
    public void setRole(String role) { this.role = role; }
}