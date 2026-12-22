package com.example.ict602_project;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.location.LocationManager;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.ict602_project.model.Attendance;
import com.example.ict602_project.model.Event;
import com.example.ict602_project.model.User;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.ResultPoint;
import com.journeyapps.barcodescanner.BarcodeCallback;
import com.journeyapps.barcodescanner.BarcodeResult;
import com.journeyapps.barcodescanner.DecoratedBarcodeView;
import com.journeyapps.barcodescanner.DefaultDecoderFactory;

import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.firebase.database.ServerValue;

public class ScanQrActivity extends AppCompatActivity {

    DecoratedBarcodeView barcodeView;
    LinearLayout layoutVerifying;
    TextView tvVerifying, tvGpsStatus, tvGpsDot, tvEventName;
    ImageButton btnClose;

    String expectedEventId;      // set when opened from an event's details page
    boolean busy = false;        // true while checking a scan
    String uid;
    // Stops the same "wrong QR" message repeating while the QR stays in view
    String lastRejectedText = null;
    long lastRejectedAt = 0;
    long serverOffset = 0;   // difference between the phone's clock and Firebase's clock

    // Ask for camera + location permission together
    ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (hasPermission(Manifest.permission.CAMERA)) {
                    startScanning();
                } else {
                    Toast.makeText(this, "Camera permission is needed to scan", Toast.LENGTH_LONG).show();
                }
                updateGpsStatus();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_scan_qr);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), systemBars.top, v.getPaddingRight(), systemBars.bottom);
            return insets;
        });

        barcodeView = findViewById(R.id.barcodeView);
        layoutVerifying = findViewById(R.id.layoutVerifying);
        tvVerifying = findViewById(R.id.tvVerifying);
        tvGpsStatus = findViewById(R.id.tvGpsStatus);
        tvGpsDot = findViewById(R.id.tvGpsDot);
        tvEventName = findViewById(R.id.tvEventName);
        btnClose = findViewById(R.id.btnClose);

        uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        expectedEventId = getIntent().getStringExtra(Constants.EXTRA_EVENT_ID);

        // Find out how far the phone's clock is from the server's clock
        FirebaseDatabase.getInstance().getReference(".info/serverTimeOffset")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        Long offset = snapshot.getValue(Long.class);
                        if (offset != null) serverOffset = offset;
                    }
                    @Override public void onCancelled(@NonNull DatabaseError error) { }
                });

        btnClose.setOnClickListener(v -> finish());

        // Only look for QR codes, and hide ZXing's own status text
        barcodeView.getBarcodeView().setDecoderFactory(
                new DefaultDecoderFactory(Collections.singletonList(BarcodeFormat.QR_CODE)));
        barcodeView.setStatusText("");

        if (hasPermission(Manifest.permission.CAMERA)
                && hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) {
            startScanning();
        } else {
            permissionLauncher.launch(new String[]{
                    Manifest.permission.CAMERA,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION});
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!busy) barcodeView.resume();
        updateGpsStatus();
    }

    @Override
    protected void onPause() {
        super.onPause();
        barcodeView.pause();
    }

    private boolean hasPermission(String permission) {
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED;
    }

    private void startScanning() {
        barcodeView.decodeContinuous(new BarcodeCallback() {
            @Override
            public void barcodeResult(BarcodeResult result) {
                if (!busy && result.getText() != null) onQrScanned(result.getText());
            }

            @Override
            public void possibleResultPoints(List<ResultPoint> resultPoints) { }
        });
        barcodeView.resume();
    }

    /** Green / red dot: is location permission given and GPS switched on? */
    private void updateGpsStatus() {
        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        boolean gpsOn = lm != null && lm.isProviderEnabled(LocationManager.GPS_PROVIDER);

        if (!hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) {
            setGps("Location permission needed", "#DC2626");
        } else if (!gpsOn) {
            setGps("GPS is off. Turn on Location in quick settings.", "#DC2626");
        } else {
            setGps("GPS ready", "#22C55E");
        }
    }

    private void setGps(String text, String dotColor) {
        tvGpsStatus.setText(text);
        ViewCompat.setBackgroundTintList(tvGpsDot, ColorStateList.valueOf(Color.parseColor(dotColor)));
    }

    // ================= Check-in steps =================

    /** Step 1: is it an AttendGo QR, and the right event? */
    /** Step 1: is it an AttendGo QR, and the right event? */
    private void onQrScanned(String text) {
        if (!text.startsWith(EventQrActivity.QR_PREFIX)) {
            rejectScan(text, "This is not an AttendGo event QR code");
            return;
        }
        String eventId = text.substring(EventQrActivity.QR_PREFIX.length());

        if (expectedEventId != null && !expectedEventId.equals(eventId)) {
            rejectScan(text, "This QR code is for a different event");
            return;
        }

        if (!hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) {
            rejectScan(text, "Location permission is needed to check in");
            return;
        }

        if (!NetworkHelper.isOnline(this)) {
            rejectScan(text, "No internet connection. Check-in needs internet.");
            return;
        }

        busy = true;
        barcodeView.pause();
        showVerifying("Loading event…");
        loadEvent(eventId);
    }

    /** Shows a message once per QR, not again for the next 3 seconds. */
    private void rejectScan(String text, String message) {
        long now = System.currentTimeMillis();
        if (text.equals(lastRejectedText) && now - lastRejectedAt < 3000) {
            return;   // same QR still in view -> stay quiet
        }
        lastRejectedText = text;
        lastRejectedAt = now;
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    /** Step 2: load the event and check the time window. */
    private void loadEvent(String eventId) {
        FirebaseDatabase.getInstance().getReference(Constants.DB_EVENTS).child(eventId)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        Event event = snapshot.getValue(Event.class);
                        if (event == null) {
                            showResult(false, eventId, "This event no longer exists.", -1);
                            return;
                        }

                        long now = System.currentTimeMillis() + serverOffset;   // server time
                        long opens = event.getStartMillis() - Constants.CHECKIN_OPEN_BEFORE_MIN * 60 * 1000L;

                        if (now < opens) {
                            String time = new SimpleDateFormat("d MMM, HH:mm", Locale.US).format(new Date(opens));
                            showResult(false, eventId, "Check-in hasn't opened yet. It opens at " + time + ".", -1);
                        } else if (now > event.getEndMillis()) {
                            showResult(false, eventId, "This event has ended. Check-in is closed.", -1);
                        } else {
                            checkNotAlreadyIn(event);
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        showResult(false, eventId, "Database error: " + error.getMessage(), -1);
                    }
                });
    }

    /** Step 3: has this student already checked in? */
    private void checkNotAlreadyIn(Event event) {
        FirebaseDatabase.getInstance().getReference(Constants.DB_HISTORY)
                .child(uid).child(event.getEventId())
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (snapshot.exists()) {
                            showResult(false, event.getEventId(), "You have already checked in to this event.", -1);
                        } else {
                            verifyLocation(event);
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) { }
                });
    }

    /** Step 4: GPS check. */
    private void verifyLocation(Event event) {
        showVerifying("Checking your location…");
        LocationVerifier.verify(this, event, new LocationVerifier.Callback() {
            @Override
            public void onAllowed(int distanceM) {
                saveAttendance(event, distanceM);
            }

            @Override
            public void onRejected(String reason, int distanceM) {
                showResult(false, event.getEventId(), reason, distanceM);
            }
        });
    }

    /** Step 5: save to attendance/{eventId}/{uid} AND history/{uid}/{eventId}, with SERVER time. */
    private void saveAttendance(Event event, int distanceM) {
        showVerifying("Saving your check-in…");

        FirebaseDatabase.getInstance().getReference(Constants.DB_USERS).child(uid)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        User me = snapshot.getValue(User.class);

                        // Same fields as the Attendance model, but checkInTime = server time
                        Map<String, Object> record = new HashMap<>();
                        record.put("eventId", event.getEventId());
                        record.put("uid", uid);
                        record.put("studentName", me != null ? me.getName() : "");
                        record.put("studentId", me != null ? me.getStudentId() : "");
                        record.put("eventTitle", event.getTitle());
                        record.put("venueName", event.getVenueName());
                        record.put("distance", distanceM);
                        record.put("selfie", "");
                        record.put("checkInTime", ServerValue.TIMESTAMP);   // filled in by Firebase

                        Map<String, Object> updates = new HashMap<>();
                        updates.put("/" + Constants.DB_ATTENDANCE + "/" + event.getEventId() + "/" + uid, record);
                        updates.put("/" + Constants.DB_HISTORY + "/" + uid + "/" + event.getEventId(), record);

                        FirebaseDatabase.getInstance().getReference().updateChildren(updates)
                                .addOnCompleteListener(task -> {
                                    if (task.isSuccessful()) {
                                        showResult(true, event.getEventId(), null, distanceM);
                                    } else {
                                        String msg = task.getException() != null ? task.getException().getMessage() : "";
                                        if (msg != null && msg.toLowerCase().contains("permission")) {
                                            msg = "Check-in refused: the check-in time is closed (checked with server time).";
                                        } else {
                                            msg = "Could not save: " + msg;
                                        }
                                        showResult(false, event.getEventId(), msg, distanceM);
                                    }
                                });
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        showResult(false, event.getEventId(), "Database error: " + error.getMessage(), distanceM);
                    }
                });
    }

    // ================= Helpers =================

    private void showVerifying(String message) {
        tvVerifying.setText(message);
        layoutVerifying.setVisibility(View.VISIBLE);
    }

    /** Opens the result screen (success or rejected). */
    private void showResult(boolean success, String eventId, String reason, int distanceM) {
        Intent intent = new Intent(this, CheckInResultActivity.class);
        intent.putExtra("success", success);
        intent.putExtra(Constants.EXTRA_EVENT_ID, eventId);
        intent.putExtra(Constants.EXTRA_REASON, reason);
        intent.putExtra(Constants.EXTRA_DISTANCE, distanceM);
        startActivity(intent);
        finish();
    }
}