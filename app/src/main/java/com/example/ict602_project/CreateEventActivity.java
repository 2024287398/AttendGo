package com.example.ict602_project;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.ict602_project.model.Event;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class CreateEventActivity extends AppCompatActivity {

    EditText etTitle, etDescription, etDate, etStart, etEnd, etVenue;
    TextView tvHeader, tvLocation;
    Button btnPickLocation, btnSave, btnDelete;
    ImageButton btnBack;
    MaterialButtonToggleGroup toggleRadius;
    ProgressBar progressBar;

    DatabaseReference eventsRef;

    // If not null, we are editing an existing event
    String editingEventId;

    // Event date/time
    Calendar startCal = Calendar.getInstance();
    Calendar endCal = Calendar.getInstance();
    boolean dateSet = false, startSet = false, endSet = false;

    // Venue location (default: UiTM Shah Alam, until picked on the map)
    double venueLat = 3.0698;
    double venueLng = 101.5005;

    // Opens the map screen and receives the picked location back
    ActivityResultLauncher<Intent> pickLocationLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    venueLat = result.getData().getDoubleExtra(PickLocationActivity.EXTRA_LAT, venueLat);
                    venueLng = result.getData().getDoubleExtra(PickLocationActivity.EXTRA_LNG, venueLng);
                    showLocation();
                    Toast.makeText(this, "Venue location set", Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_create_event);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        eventsRef = FirebaseDatabase.getInstance().getReference(Constants.DB_EVENTS);

        etTitle = findViewById(R.id.etTitle);
        etDescription = findViewById(R.id.etDescription);
        etDate = findViewById(R.id.etDate);
        etStart = findViewById(R.id.etStart);
        etEnd = findViewById(R.id.etEnd);
        etVenue = findViewById(R.id.etVenue);
        tvHeader = findViewById(R.id.tvHeader);
        tvLocation = findViewById(R.id.tvLocation);
        btnPickLocation = findViewById(R.id.btnPickLocation);
        btnSave = findViewById(R.id.btnSave);
        btnDelete = findViewById(R.id.btnDelete);
        btnBack = findViewById(R.id.btnBack);
        toggleRadius = findViewById(R.id.toggleRadius);
        progressBar = findViewById(R.id.progressBar);

        // Coming back after a rotation? Restore what the user had picked.
        if (savedInstanceState != null) {
            startCal.setTimeInMillis(savedInstanceState.getLong("start"));
            endCal.setTimeInMillis(savedInstanceState.getLong("end"));
            dateSet = savedInstanceState.getBoolean("dateSet");
            startSet = savedInstanceState.getBoolean("startSet");
            endSet = savedInstanceState.getBoolean("endSet");
            venueLat = savedInstanceState.getDouble("lat");
            venueLng = savedInstanceState.getDouble("lng");
        }

        showLocation();

        // Pickers
        etDate.setOnClickListener(v -> pickDate());
        etStart.setOnClickListener(v -> pickTime(true));
        etEnd.setOnClickListener(v -> pickTime(false));

        // Open the map to pick the venue location
        btnPickLocation.setOnClickListener(v -> {
            int radius = 100;
            int checked = toggleRadius.getCheckedButtonId();
            if (checked == R.id.btn50) radius = 50;
            else if (checked == R.id.btn200) radius = 200;

            Intent intent = new Intent(this, PickLocationActivity.class);
            intent.putExtra(PickLocationActivity.EXTRA_LAT, venueLat);
            intent.putExtra(PickLocationActivity.EXTRA_LNG, venueLng);
            intent.putExtra(PickLocationActivity.EXTRA_RADIUS, radius);
            pickLocationLauncher.launch(intent);
        });

        btnBack.setOnClickListener(v -> finish());
        btnSave.setOnClickListener(v -> saveEvent());
        btnDelete.setOnClickListener(v -> confirmDelete());

        // Editing an existing event?
        editingEventId = getIntent().getStringExtra(Constants.EXTRA_EVENT_ID);
        if (editingEventId != null) {
            tvHeader.setText("Edit event");
            btnSave.setText("Save changes");
            btnDelete.setVisibility(View.VISIBLE);
            if (savedInstanceState == null) loadEvent();   // only the first time, not after rotation
        }
    }

    // ---------- READ (for editing) ----------
    private void loadEvent() {
        setLoading(true);
        eventsRef.child(editingEventId).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                setLoading(false);
                Event e = snapshot.getValue(Event.class);
                if (e == null) {
                    Toast.makeText(CreateEventActivity.this, "Event not found", Toast.LENGTH_SHORT).show();
                    finish();
                    return;
                }
                etTitle.setText(e.getTitle());
                etDescription.setText(e.getDescription());
                etVenue.setText(e.getVenueName());
                etDate.setText(e.getDate());
                etStart.setText(e.getStartTime());
                etEnd.setText(e.getEndTime());

                startCal.setTimeInMillis(e.getStartMillis());
                endCal.setTimeInMillis(e.getEndMillis());
                dateSet = startSet = endSet = true;

                venueLat = e.getLat();
                venueLng = e.getLng();
                showLocation();

                if (e.getRadius() == 50) toggleRadius.check(R.id.btn50);
                else if (e.getRadius() == 200) toggleRadius.check(R.id.btn200);
                else toggleRadius.check(R.id.btn100);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                setLoading(false);
            }
        });
    }

    // ---------- Date & time pickers ----------
    private void pickDate() {
        Calendar c = dateSet ? startCal : Calendar.getInstance();
        DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, day) -> {
            startCal.set(year, month, day);
            endCal.set(year, month, day);
            dateSet = true;
            etDate.setText(String.format(Locale.US, "%02d/%02d/%04d", day, month + 1, year));
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));

        // New events can't be in the past
        if (editingEventId == null) {
            dialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
        }
        dialog.show();
    }

    private void pickTime(boolean isStart) {
        Calendar c = isStart ? startCal : endCal;
        new TimePickerDialog(this, (view, hour, minute) -> {
            Calendar target = isStart ? startCal : endCal;
            target.set(Calendar.HOUR_OF_DAY, hour);
            target.set(Calendar.MINUTE, minute);
            target.set(Calendar.SECOND, 0);
            target.set(Calendar.MILLISECOND, 0);

            String text = String.format(Locale.US, "%02d:%02d", hour, minute);
            if (isStart) {
                etStart.setText(text);
                startSet = true;
            } else {
                etEnd.setText(text);
                endSet = true;
            }
        }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show();
    }

    // ---------- CREATE / UPDATE ----------
    private void saveEvent() {
        if (!NetworkHelper.isOnline(this)) {
            Toast.makeText(this, "No internet connection. Connect and try again.", Toast.LENGTH_LONG).show();
            return;
        }
        String title = etTitle.getText().toString().trim();
        String description = etDescription.getText().toString().trim();
        String venue = etVenue.getText().toString().trim();

        if (TextUtils.isEmpty(title)) {
            etTitle.setError("Please enter the event name");
            etTitle.requestFocus();
            return;
        }
        if (!dateSet || !startSet || !endSet) {
            Toast.makeText(this, "Please pick the date, start and end time", Toast.LENGTH_SHORT).show();
            return;
        }
        if (endCal.getTimeInMillis() <= startCal.getTimeInMillis()) {
            Toast.makeText(this, "End time must be after start time", Toast.LENGTH_SHORT).show();
            return;
        }
        if (TextUtils.isEmpty(venue)) {
            etVenue.setError("Please enter the venue name");
            etVenue.requestFocus();
            return;
        }

        int radius = 100;
        int checked = toggleRadius.getCheckedButtonId();
        if (checked == R.id.btn50) radius = 50;
        else if (checked == R.id.btn200) radius = 200;

        // New event -> new unique key (push, as in Lab 4). Edit -> same key.
        String eventId = (editingEventId != null) ? editingEventId : eventsRef.push().getKey();
        String myUid = FirebaseAuth.getInstance().getCurrentUser().getUid();

        Event event = new Event(eventId, title, description, venue,
                venueLat, venueLng, radius,
                etDate.getText().toString(),
                etStart.getText().toString(),
                etEnd.getText().toString(),
                startCal.getTimeInMillis(),
                endCal.getTimeInMillis(),
                myUid);

        setLoading(true);
        eventsRef.child(eventId).setValue(event).addOnCompleteListener(task -> {
            setLoading(false);
            if (task.isSuccessful()) {
                Toast.makeText(this, editingEventId == null ? "Event created" : "Event updated",
                        Toast.LENGTH_SHORT).show();
                finish();
            } else {
                Toast.makeText(this, "Error: " + task.getException().getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    // ---------- DELETE ----------
    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle("Delete event")
                .setMessage("Delete this event and its attendance records? This cannot be undone.")
                .setPositiveButton("Delete", (d, w) -> deleteEvent())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteEvent() {
        if (!NetworkHelper.isOnline(this)) {
            Toast.makeText(this, "No internet connection. Connect and try again.", Toast.LENGTH_LONG).show();
            return;
        }
        setLoading(true);

        // Delete the event AND its attendance list in ONE write.
        // The security rules then check both together, so neither is left behind.
        Map<String, Object> deletes = new HashMap<>();
        deletes.put("/" + Constants.DB_EVENTS + "/" + editingEventId, null);
        deletes.put("/" + Constants.DB_ATTENDANCE + "/" + editingEventId, null);

        FirebaseDatabase.getInstance().getReference().updateChildren(deletes)
                .addOnCompleteListener(task -> {
                    setLoading(false);
                    if (task.isSuccessful()) {
                        Toast.makeText(this, "Event deleted", Toast.LENGTH_SHORT).show();
                        finish();
                    } else {
                        Toast.makeText(this, "Error: " + task.getException().getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    // ---------- Helpers ----------
    private void showLocation() {
        tvLocation.setText(String.format(Locale.US, "%.5f, %.5f", venueLat, venueLng));
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnSave.setEnabled(!loading);
        btnDelete.setEnabled(!loading);
    }

    /** Called before the screen is recreated (e.g. rotation). */
    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong("start", startCal.getTimeInMillis());
        outState.putLong("end", endCal.getTimeInMillis());
        outState.putBoolean("dateSet", dateSet);
        outState.putBoolean("startSet", startSet);
        outState.putBoolean("endSet", endSet);
        outState.putDouble("lat", venueLat);
        outState.putDouble("lng", venueLng);
    }
}