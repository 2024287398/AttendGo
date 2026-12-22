package com.example.ict602_project;

import android.app.Application;

import com.google.firebase.database.FirebaseDatabase;

public class AttendGoApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        // Keep a copy of the database on the phone:
        // screens show saved data instantly, and the app still opens without internet.
        // Must be called once, before any other Firebase Database code.
        FirebaseDatabase.getInstance().setPersistenceEnabled(true);
    }
}