package com.example.ict602_project;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Base64;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.ict602_project.model.Attendance;
import com.example.ict602_project.model.Event;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AttendeesActivity extends AppCompatActivity {

    TextView tvSubtitle, tvEmpty;
    EditText etSearch;
    ListView listViewAttendees;
    ImageButton btnBack;

    String eventId, eventTitle = "Event";
    DatabaseReference attendanceRef;
    ValueEventListener attendanceListener;

    List<Attendance> allAttendees = new ArrayList<>();
    List<Attendance> shown = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_attendees);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), systemBars.top, v.getPaddingRight(), systemBars.bottom);
            return insets;
        });

        tvSubtitle = findViewById(R.id.tvSubtitle);
        tvEmpty = findViewById(R.id.tvEmpty);
        etSearch = findViewById(R.id.etSearch);
        listViewAttendees = findViewById(R.id.listViewAttendees);
        btnBack = findViewById(R.id.btnBack);

        eventId = getIntent().getStringExtra(Constants.EXTRA_EVENT_ID);
        if (eventId == null) {
            finish();
            return;
        }

        attendanceRef = FirebaseDatabase.getInstance()
                .getReference(Constants.DB_ATTENDANCE).child(eventId);

        btnBack.setOnClickListener(v -> finish());

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { applySearch(); }
            @Override public void afterTextChanged(Editable s) { }
        });

        // Tap a row with a selfie -> show the photo
        listViewAttendees.setOnItemClickListener((parent, view, position, id) ->
                showSelfie(shown.get(position)));

        loadEventTitle();
    }

    private void loadEventTitle() {
        FirebaseDatabase.getInstance().getReference(Constants.DB_EVENTS).child(eventId)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        Event e = snapshot.getValue(Event.class);
                        if (e != null) eventTitle = e.getTitle();
                        updateSubtitle();
                    }
                    @Override public void onCancelled(@NonNull DatabaseError error) { }
                });
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Real-time list of who checked in (Lab 4)
        attendanceListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                allAttendees.clear();
                for (DataSnapshot child : snapshot.getChildren()) {
                    Attendance a = child.getValue(Attendance.class);
                    if (a != null) allAttendees.add(a);
                }
                // Latest check-in first
                allAttendees.sort((a, b) -> Long.compare(b.getCheckInTime(), a.getCheckInTime()));
                updateSubtitle();
                applySearch();
            }
            @Override public void onCancelled(@NonNull DatabaseError error) { }
        };
        attendanceRef.addValueEventListener(attendanceListener);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (attendanceListener != null) attendanceRef.removeEventListener(attendanceListener);
    }

    private void updateSubtitle() {
        tvSubtitle.setText(eventTitle + " · " + allAttendees.size() + " checked in");
    }

    private void applySearch() {
        String q = etSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
        shown.clear();
        for (Attendance a : allAttendees) {
            String name = a.getStudentName() == null ? "" : a.getStudentName().toLowerCase(Locale.ROOT);
            String id = a.getStudentId() == null ? "" : a.getStudentId();
            if (q.isEmpty() || name.contains(q) || id.contains(q)) shown.add(a);
        }
        listViewAttendees.setAdapter(new AttendeeList(this, shown));
        tvEmpty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
    }

    /** Decode the Base64 selfie (Lab 9 style) and show it in a dialog. */
    private void showSelfie(Attendance a) {
        if (a.getSelfie() == null || a.getSelfie().isEmpty()) return;
        try {
            byte[] bytes = Base64.decode(a.getSelfie(), Base64.DEFAULT);
            Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);

            ImageView imageView = new ImageView(this);
            imageView.setImageBitmap(bitmap);
            imageView.setAdjustViewBounds(true);
            imageView.setPadding(24, 24, 24, 24);

            new AlertDialog.Builder(this)
                    .setTitle(a.getStudentName())
                    .setView(imageView)
                    .setPositiveButton("Close", null)
                    .show();
        } catch (Exception e) {
            // ignore broken images
        }
    }
}