package com.example.ict602_project;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.location.Location;
import android.os.Build;
import android.os.SystemClock;

import com.example.ict602_project.model.Event;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;

public class LocationVerifier {

    private static final float MAX_ACCURACY_M = 100f;      // reject if GPS is worse than ±100 m
    private static final long MAX_AGE_MS = 2 * 60 * 1000;  // reject locations older than 2 minutes

    public interface Callback {
        /** Student is inside the check-in zone. */
        void onAllowed(int distanceM);

        /** Check-in refused. distanceM is -1 if the distance is unknown. */
        void onRejected(String reason, int distanceM);
    }

    /**
     * Gets the phone's CURRENT location (Fused Location Provider, as in Lab 8)
     * and checks it against the event's venue and radius.
     * Location permission must already be granted.
     */
    @SuppressLint("MissingPermission")
    public static void verify(Activity activity, Event event, Callback callback) {
        FusedLocationProviderClient client = LocationServices.getFusedLocationProviderClient(activity);

        // getCurrentLocation asks for a fresh fix (Lab 8 uses getLastLocation,
        // which can be old - not good enough for attendance)
        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, new CancellationTokenSource().getToken())
                .addOnSuccessListener(location -> {
                    if (location == null) {
                        callback.onRejected("Couldn't get your location. Turn on GPS (Location) and try again.", -1);
                        return;
                    }

                    // 1. Fake GPS app?
                    if (isMock(location)) {
                        callback.onRejected("Fake GPS detected. Turn off any mock location app.", -1);
                        return;
                    }

                    // 2. Too old?
                    long ageMs = (SystemClock.elapsedRealtimeNanos()
                            - location.getElapsedRealtimeNanos()) / 1_000_000L;
                    if (ageMs > MAX_AGE_MS) {
                        callback.onRejected("Your location is out of date. Please try again.", -1);
                        return;
                    }

                    // 3. Too inaccurate?
                    if (!location.hasAccuracy() || location.getAccuracy() > MAX_ACCURACY_M) {
                        callback.onRejected("GPS signal is weak. Move near a window or outdoors and try again.", -1);
                        return;
                    }

                    // 4. Distance to the venue
                    float[] result = new float[1];
                    Location.distanceBetween(
                            location.getLatitude(), location.getLongitude(),
                            event.getLat(), event.getLng(),
                            result);
                    int distance = Math.round(result[0]);

                    if (distance <= event.getRadius()) {
                        callback.onAllowed(distance);
                    } else {
                        callback.onRejected("You're too far from the venue", distance);
                    }
                })
                .addOnFailureListener(e ->
                        callback.onRejected("Location error: " + e.getMessage(), -1));
    }

    @SuppressWarnings("deprecation")
    private static boolean isMock(Location location) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {   // Android 12+
            return location.isMock();
        }
        return location.isFromMockProvider();                   // Android 7 - 11
    }
}