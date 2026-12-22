package com.example.ict602_project;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ListView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.ict602_project.model.Event;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class OrganiserDashboardActivity extends AppCompatActivity {

    TextView tvUpcoming, tvTotalCheckins, tvEmpty;
    ListView listViewEvents;
    ImageButton btnProfile;
    ExtendedFloatingActionButton fabNewEvent;

    // Database references (Lab 4)
    Query myEventsQuery;
    DatabaseReference attendanceRef;
    ValueEventListener eventsListener, attendanceListener;

    List<Event> eventList = new ArrayList<>();
    Map<String, Integer> checkInCounts = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_organiser_dashboard);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        tvUpcoming = findViewById(R.id.tvUpcoming);
        tvTotalCheckins = findViewById(R.id.tvTotalCheckins);
        tvEmpty = findViewById(R.id.tvEmpty);
        listViewEvents = findViewById(R.id.listViewEvents);
        btnProfile = findViewById(R.id.btnProfile);
        fabNewEvent = findViewById(R.id.fabNewEvent);

        String myUid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseDatabase db = FirebaseDatabase.getInstance();

        // Only events created by this organiser
        myEventsQuery = db.getReference(Constants.DB_EVENTS)
                .orderByChild("createdBy")
                .equalTo(myUid);

        attendanceRef = db.getReference(Constants.DB_ATTENDANCE);

        // + New event -> Create event screen (no event ID = new event)
        fabNewEvent.setOnClickListener(v ->
                startActivity(new Intent(this, CreateEventActivity.class)));

        btnProfile.setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));
    }

    @Override
    protected void onStart() {
        super.onStart();

        // 1. Listen to my events (updates in real time, as in Lab 4)
        eventsListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                eventList.clear();
                for (DataSnapshot postSnapshot : snapshot.getChildren()) {
                    Event event = postSnapshot.getValue(Event.class);
                    if (event != null) eventList.add(event);
                }
                // Sort by start time (earliest first)
                eventList.sort((a, b) -> Long.compare(a.getStartMillis(), b.getStartMillis()));
                refreshScreen();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) { }
        };
        myEventsQuery.addValueEventListener(eventsListener);

        // 2. Listen to attendance, to count check-ins per event
        attendanceListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                checkInCounts.clear();
                for (DataSnapshot eventNode : snapshot.getChildren()) {
                    checkInCounts.put(eventNode.getKey(), (int) eventNode.getChildrenCount());
                }
                refreshScreen();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) { }
        };
        attendanceRef.addValueEventListener(attendanceListener);
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Stop listening when the screen is not visible
        myEventsQuery.removeEventListener(eventsListener);
        attendanceRef.removeEventListener(attendanceListener);
    }

    private void refreshScreen() {
        long now = System.currentTimeMillis();
        int upcoming = 0;
        int totalCheckins = 0;

        for (Event e : eventList) {
            if (e.getEndMillis() > now) upcoming++;
            Integer c = checkInCounts.get(e.getEventId());
            if (c != null) totalCheckins += c;
        }

        tvUpcoming.setText(String.valueOf(upcoming));
        tvTotalCheckins.setText(String.valueOf(totalCheckins));
        tvEmpty.setVisibility(eventList.isEmpty() ? View.VISIBLE : View.GONE);

        // Attach adapter to the ListView (Lab 4)
        EventOrganiserList adapter = new EventOrganiserList(this, eventList, checkInCounts);
        listViewEvents.setAdapter(adapter);
    }

    /*
    private void confirmLogout() {
        new AlertDialog.Builder(this)
                .setTitle("Log out")
                .setMessage("Are you sure you want to log out?")
                .setPositiveButton("Log out", (d, w) -> {
                    FirebaseAuth.getInstance().signOut();
                    Intent intent = new Intent(this, LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }*/
}