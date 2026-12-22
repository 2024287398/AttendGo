package com.example.ict602_project;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

public class SplashActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        // Wait 2 seconds (Lab 5), then decide where to go
        new Handler(Looper.getMainLooper()).postDelayed(this::goNext, 2000);
    }

    private void goNext() {
        boolean loggedIn = FirebaseAuth.getInstance().getCurrentUser() != null;

        if (!NetworkHelper.isOnline(this)) {
            showNoInternet(loggedIn);
            return;
        }

        if (loggedIn) {
            LoginActivity.openHome(this);
        } else {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        }
    }

    /** Connectivity check: explain the problem instead of hanging. */
    private void showNoInternet(boolean loggedIn) {
        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                .setTitle("No internet connection")
                .setMessage("AttendGo needs internet to log in and check in. "
                        + "Turn on Wi-Fi or mobile data, then tap Retry.")
                .setCancelable(false)
                .setPositiveButton("Retry", (d, w) -> goNext());

        if (loggedIn) {
            // Already logged in: can still open and see saved data (offline cache)
            dialog.setNegativeButton("Open anyway", (d, w) -> LoginActivity.openHome(this));
        } else {
            dialog.setNegativeButton("Close app", (d, w) -> finish());
        }
        dialog.show();
    }
}