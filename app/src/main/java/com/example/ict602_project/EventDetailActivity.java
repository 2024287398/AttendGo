package com.example.ict602_project;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.ict602_project.model.Event;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.CircleOptions;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;

public class EventDetailActivity extends AppCompatActivity {

    TextView tvStatus, tvTitle, tvDateTime, tvVenue, tvWindow, tvDescription, tvZone;
    ImageButton btnBack;
    Button btnDirections, btnScan;
    MaterialSwitch switchRemind;
    TextView tvRemindHint;

    String eventId;
    Event event;
    GoogleMap map;
    boolean alreadyCheckedIn = false;

    // Android 13+ asks the user before showing notifications
    ActivityResultLauncher<String> notifPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    turnOnReminder();
                } else {
                    switchRemind.setChecked(false);
                    Toast.makeText(this, "Allow notifications to get reminders", Toast.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_event_detail);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        tvStatus = findViewById(R.id.tvStatus);
        tvTitle = findViewById(R.id.tvTitle);
        tvDateTime = findViewById(R.id.tvDateTime);
        tvVenue = findViewById(R.id.tvVenue);
        tvWindow = findViewById(R.id.tvWindow);
        tvDescription = findViewById(R.id.tvDescription);
        tvZone = findViewById(R.id.tvZone);
        btnBack = findViewById(R.id.btnBack);
        btnDirections = findViewById(R.id.btnDirections);
        btnScan = findViewById(R.id.btnScan);
        switchRemind = findViewById(R.id.switchRemind);
        tvRemindHint = findViewById(R.id.tvRemindHint);

        eventId = getIntent().getStringExtra(Constants.EXTRA_EVENT_ID);
        if (eventId == null) {
            finish();
            return;
        }

        // Small map preview (lite mode)
        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.mapPreview);
        mapFragment.getMapAsync(googleMap -> {
            map = googleMap;
            showOnMap();
        });

        btnBack.setOnClickListener(v -> finish());
        btnDirections.setOnClickListener(v -> openDirections());
        btnScan.setOnClickListener(v -> {
            Intent intent = new Intent(this, ScanQrActivity.class);
            intent.putExtra(Constants.EXTRA_EVENT_ID, eventId);
            startActivity(intent);
        });

        // Reminder switch (connected in the Notification step)
        switchRemind.setOnCheckedChangeListener((button, isChecked) -> {
            if (button.isPressed()) setReminder(isChecked);
        });

        loadEvent();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Re-check after coming back from the scanner
        if (event != null) checkIfCheckedIn();
    }

    // ---------- Load the event (Read) ----------
    private void loadEvent() {
        FirebaseDatabase.getInstance().getReference(Constants.DB_EVENTS).child(eventId)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        event = snapshot.getValue(Event.class);
                        if (event == null) {
                            Toast.makeText(EventDetailActivity.this, "This event no longer exists",
                                    Toast.LENGTH_SHORT).show();
                            finish();
                            return;
                        }
                        showEvent();
                        showOnMap();
                        checkIfCheckedIn();
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) { }
                });
    }

    private void showEvent() {
        SimpleDateFormat dayFormat = new SimpleDateFormat("EEE, d MMM yyyy", Locale.US);
        SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.US);

        long opens = event.getStartMillis() - Constants.CHECKIN_OPEN_BEFORE_MIN * 60 * 1000L;

        tvTitle.setText(event.getTitle());
        tvDateTime.setText(dayFormat.format(new Date(event.getStartMillis())) + "\n"
                + event.getStartTime() + " – " + event.getEndTime());
        tvVenue.setText(event.getVenueName() + "\nYou must be within "
                + event.getRadius() + " m to check in");
        tvWindow.setText("Check-in window\n" + timeFormat.format(new Date(opens))
                + " – " + event.getEndTime());
        tvZone.setText("Check-in zone · " + event.getRadius() + " m");

        String desc = event.getDescription();
        tvDescription.setText(desc == null || desc.isEmpty() ? "No description." : desc);


        updateStatus();
    }

    /** Badge + scan button depend on the time and whether you already checked in. */
    private void updateStatus() {
        long now = System.currentTimeMillis();
        long opens = event.getStartMillis() - Constants.CHECKIN_OPEN_BEFORE_MIN * 60 * 1000L;

        if (alreadyCheckedIn) {
            setBadge("You're checked in ✓", "#DCFCE7", "#166534");
            btnScan.setEnabled(false);
            btnScan.setText("Already checked in");
        } else if (now > event.getEndMillis()) {
            setBadge("Event ended", "#F1F5F9", "#475569");
            btnScan.setEnabled(false);
            btnScan.setText("Check-in closed");
        } else if (now >= opens) {
            setBadge("Check-in open", "#DCFCE7", "#166534");
            btnScan.setEnabled(true);
            btnScan.setText("Scan QR to check in");
        } else {
            setBadge("Upcoming", "#EFF6FF", "#1D4ED8");
            btnScan.setEnabled(true);   // scanner will say "not open yet"
            btnScan.setText("Scan QR to check in");
        }
        updateReminderUi();
    }

    private void setBadge(String text, String bg, String fg) {
        tvStatus.setText(text);
        tvStatus.setTextColor(Color.parseColor(fg));
        ViewCompat.setBackgroundTintList(tvStatus, ColorStateList.valueOf(Color.parseColor(bg)));
    }

    /** history/{uid}/{eventId} exists = this student already checked in. */
    private void checkIfCheckedIn() {
        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseDatabase.getInstance().getReference(Constants.DB_HISTORY).child(uid).child(eventId)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        alreadyCheckedIn = snapshot.exists();
                        updateStatus();
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) { }
                });
    }

    // ---------- Map preview: pin + check-in circle ----------
    private void showOnMap() {
        if (map == null || event == null) return;
        LatLng venue = new LatLng(event.getLat(), event.getLng());
        map.clear();
        map.addMarker(new MarkerOptions().position(venue).title(event.getVenueName()));
        map.addCircle(new CircleOptions()
                .center(venue)
                .radius(event.getRadius())
                .strokeColor(Color.parseColor("#1D4ED8"))
                .strokeWidth(4f)
                .fillColor(Color.parseColor("#331D4ED8")));
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(venue, 16));
    }

    // ---------- Connectivity: open Google Maps navigation (implicit intent, Lab 7) ----------
    private void openDirections() {
        if (event == null) return;
        Uri navUri = Uri.parse("google.navigation:q=" + event.getLat() + "," + event.getLng());
        Intent intent = new Intent(Intent.ACTION_VIEW, navUri);
        intent.setPackage("com.google.android.apps.maps");
        try {
            startActivity(intent);
        } catch (Exception e) {
            // Google Maps app not installed -> open in the browser instead
            Uri web = Uri.parse("https://www.google.com/maps/dir/?api=1&destination="
                    + event.getLat() + "," + event.getLng());
            startActivity(new Intent(Intent.ACTION_VIEW, web));
        }
    }

    /** Shows whether the reminder can be used, and explains why not. */
    private void updateReminderUi() {
        if (event == null) return;
        long now = System.currentTimeMillis();
        long remindAt = event.getStartMillis() - 60 * 60 * 1000L;

        String blockedReason = null;
        if (alreadyCheckedIn) {
            blockedReason = "You've already checked in, so no reminder is needed.";
        } else if (now > event.getEndMillis()) {
            blockedReason = "Reminders are unavailable because this event has ended.";
        } else if (now >= event.getStartMillis()) {
            blockedReason = "Reminders are unavailable because this event has already started.";
        }

        if (blockedReason != null) {
            // Can't use it: switch off, greyed out, and say why
            if (ReminderHelper.isOn(this, event.getEventId())) {
                ReminderHelper.cancel(this, event);
            }
            switchRemind.setChecked(false);
            switchRemind.setEnabled(false);
            switchRemind.setAlpha(0.5f);
            tvRemindHint.setText(blockedReason);
            tvRemindHint.setTextColor(android.graphics.Color.parseColor("#B45309"));
            return;
        }

        // Can use it
        switchRemind.setEnabled(true);
        switchRemind.setAlpha(1f);
        switchRemind.setChecked(ReminderHelper.isOn(this, event.getEventId()));
        tvRemindHint.setTextColor(android.graphics.Color.parseColor("#475569"));

        if (remindAt <= now) {
            tvRemindHint.setText("Starts in less than an hour, so you'll be reminded right away.");
        } else {
            String time = new SimpleDateFormat("HH:mm", Locale.US).format(new Date(remindAt));
            tvRemindHint.setText("We'll remind you at " + time + " (1 hour before).");
        }
    }

    // ---------- Reminder (filled in during the Notification step) ----------
    // ---------- Reminder: local notification 1 hour before ----------
    private void setReminder(boolean on) {
        if (event == null) return;

        if (!on) {
            ReminderHelper.cancel(this, event);
            Toast.makeText(this, "Reminder turned off", Toast.LENGTH_SHORT).show();
            return;
        }

        // Ask for notification permission first on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            turnOnReminder();
        }
        updateReminderUi();
    }

    private void turnOnReminder() {
        String message = ReminderHelper.schedule(this, event);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        // If it couldn't be set (e.g. event already started), switch back off
        if (!ReminderHelper.isOn(this, event.getEventId())) {
            switchRemind.setChecked(false);
        }
    }
}