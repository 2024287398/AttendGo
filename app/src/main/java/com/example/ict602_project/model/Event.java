package com.example.ict602_project.model;

public class Event {

    private String eventId;
    private String title;
    private String description;
    private String venueName;
    private double lat;          // venue latitude (from map)
    private double lng;          // venue longitude (from map)
    private int radius;          // check-in radius in metres (50 / 100 / 200)
    private String date;         // e.g. "15/01/2027" (for display)
    private String startTime;    // e.g. "14:00" (for display)
    private String endTime;      // e.g. "17:00" (for display)
    private long startMillis;    // start as a number (for reminder, sorting, check-in time)
    private long endMillis;      // end as a number
    private String createdBy;    // uid of the organiser

    // Empty constructor (required by Firebase)
    public Event() {
    }

    public Event(String eventId, String title, String description, String venueName,
                 double lat, double lng, int radius, String date, String startTime,
                 String endTime, long startMillis, long endMillis, String createdBy) {
        this.eventId = eventId;
        this.title = title;
        this.description = description;
        this.venueName = venueName;
        this.lat = lat;
        this.lng = lng;
        this.radius = radius;
        this.date = date;
        this.startTime = startTime;
        this.endTime = endTime;
        this.startMillis = startMillis;
        this.endMillis = endMillis;
        this.createdBy = createdBy;
    }

    // Getters
    public String getEventId() { return eventId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getVenueName() { return venueName; }
    public double getLat() { return lat; }
    public double getLng() { return lng; }
    public int getRadius() { return radius; }
    public String getDate() { return date; }
    public String getStartTime() { return startTime; }
    public String getEndTime() { return endTime; }
    public long getStartMillis() { return startMillis; }
    public long getEndMillis() { return endMillis; }
    public String getCreatedBy() { return createdBy; }

    // Setters
    public void setEventId(String eventId) { this.eventId = eventId; }
    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
    public void setVenueName(String venueName) { this.venueName = venueName; }
    public void setLat(double lat) { this.lat = lat; }
    public void setLng(double lng) { this.lng = lng; }
    public void setRadius(int radius) { this.radius = radius; }
    public void setDate(String date) { this.date = date; }
    public void setStartTime(String startTime) { this.startTime = startTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }
    public void setStartMillis(long startMillis) { this.startMillis = startMillis; }
    public void setEndMillis(long endMillis) { this.endMillis = endMillis; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
}