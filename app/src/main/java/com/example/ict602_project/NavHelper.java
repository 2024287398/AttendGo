package com.example.ict602_project;

import android.app.Activity;
import android.content.Intent;

import com.google.android.material.bottomnavigation.BottomNavigationView;

public class NavHelper {

    /**
     * Sets up the bottom navigation bar on a student screen.
     * @param activity  the current screen
     * @param nav       the BottomNavigationView in its layout
     * @param currentId which tab this screen is (e.g. R.id.nav_home)
     */
    public static void setup(Activity activity, BottomNavigationView nav, int currentId) {
        nav.setSelectedItemId(currentId);

        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == currentId) return true;   // already on this tab

            Class<?> target;
            if (id == R.id.nav_home) target = StudentHomeActivity.class;
            else if (id == R.id.nav_map) target = VenueMapActivity.class;
            else if (id == R.id.nav_scan) target = ScanQrActivity.class;
            else if (id == R.id.nav_history) target = HistoryActivity.class;
            else target = ProfileActivity.class;

            Intent intent = new Intent(activity, target);
            intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);

            if (target == StudentHomeActivity.class) {
                // Go back to the existing Home screen instead of opening a new one
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            }

            activity.startActivity(intent);
            activity.overridePendingTransition(0, 0);

            // Home stays open underneath; other tabs close when you leave them,
            // so pressing Back always returns to Home.
            if (currentId != R.id.nav_home) {
                activity.finish();
            }
            return true;
        });
    }
}