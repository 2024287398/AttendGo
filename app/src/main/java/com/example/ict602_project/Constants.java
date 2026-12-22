package com.example.ict602_project;

public final class Constants {

    // Realtime Database node names
    public static final String DB_USERS = "users";
    public static final String DB_EVENTS = "events";
    public static final String DB_ATTENDANCE = "attendance";   // attendance/{eventId}/{uid}
    public static final String DB_HISTORY = "history";         // history/{uid}/{eventId}

    // User roles
    public static final String ROLE_STUDENT = "student";
    public static final String ROLE_ORGANISER = "organiser";

    // Keys for passing data between activities (Intent extras)
    public static final String EXTRA_EVENT_ID = "event_id";
    public static final String EXTRA_DISTANCE = "distance";
    public static final String EXTRA_REASON = "reason";

    // Check-in rules
    public static final int CHECKIN_OPEN_BEFORE_MIN = 15;   // check-in opens 15 min before start

    private Constants() { }
}