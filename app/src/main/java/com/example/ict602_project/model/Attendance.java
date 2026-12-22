package com.example.ict602_project.model;

public class Attendance {

    private String eventId;
    private String uid;
    private String studentName;
    private String studentId;
    private String eventTitle;   // saved here so history can show it easily
    private String venueName;
    private long checkInTime;    // time of check-in as a number
    private int distance;        // metres from the venue when checking in
    private String selfie;       // optional photo as Base64 text (empty if none)
    private String selfieThumb;  // tiny version for the History list

    // Empty constructor (required by Firebase)
    public Attendance() {
    }

    public Attendance(String eventId, String uid, String studentName, String studentId,
                      String eventTitle, String venueName, long checkInTime,
                      int distance, String selfie) {
        this.eventId = eventId;
        this.uid = uid;
        this.studentName = studentName;
        this.studentId = studentId;
        this.eventTitle = eventTitle;
        this.venueName = venueName;
        this.checkInTime = checkInTime;
        this.distance = distance;
        this.selfie = selfie;
    }

    // Getters
    public String getEventId() { return eventId; }
    public String getUid() { return uid; }
    public String getStudentName() { return studentName; }
    public String getStudentId() { return studentId; }
    public String getEventTitle() { return eventTitle; }
    public String getVenueName() { return venueName; }
    public long getCheckInTime() { return checkInTime; }
    public int getDistance() { return distance; }
    public String getSelfie() { return selfie; }
    public String getSelfieThumb() { return selfieThumb; }

    // Setters
    public void setEventId(String eventId) { this.eventId = eventId; }
    public void setUid(String uid) { this.uid = uid; }
    public void setStudentName(String studentName) { this.studentName = studentName; }
    public void setStudentId(String studentId) { this.studentId = studentId; }
    public void setEventTitle(String eventTitle) { this.eventTitle = eventTitle; }
    public void setVenueName(String venueName) { this.venueName = venueName; }
    public void setCheckInTime(long checkInTime) { this.checkInTime = checkInTime; }
    public void setDistance(int distance) { this.distance = distance; }
    public void setSelfie(String selfie) { this.selfie = selfie; }
    public void setSelfieThumb(String selfieThumb) { this.selfieThumb = selfieThumb; }
}