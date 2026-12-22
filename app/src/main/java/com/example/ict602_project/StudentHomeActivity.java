package com.example.ict602_project;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.ict602_project.model.Event;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class StudentHomeActivity extends AppCompatActivity {

    // Page
    ListView lvEvents;
    BottomNavigationView bottomNav;

    // Header views (inside home_header.xml)
    TextView tvGreeting, tvName, tvAvatar, tvLiveCount, tvSeeMap, tvEmpty;
    EditText etSearch;
    LinearLayout sectionLive, liveContainer;
    ChipGroup chipGroup;

    DatabaseReference eventsRef, historyRef;
    ValueEventListener eventsListener, historyListener;

    List<Event> allUpcoming = new ArrayList<>();   // every event that hasn't ended
    List<Event> shownUpcoming = new ArrayList<>(); // upcoming after search + chip
    Set<String> checkedIn = new HashSet<>();       // eventIds I've checked in to
    EventStudentList adapter;
    boolean loaded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_student_home);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        lvEvents = findViewById(R.id.lvEvents);
        bottomNav = findViewById(R.id.bottomNav);
        NavHelper.setup(this, bottomNav, R.id.nav_home);

        // ---- Put the header on top of the list so everything scrolls together ----
        View header = getLayoutInflater().inflate(R.layout.home_header, lvEvents, false);
        lvEvents.addHeaderView(header, null, false);

        tvGreeting = header.findViewById(R.id.tvGreeting);
        tvName = header.findViewById(R.id.tvName);
        tvAvatar = header.findViewById(R.id.tvAvatar);
        tvLiveCount = header.findViewById(R.id.tvLiveCount);
        tvSeeMap = header.findViewById(R.id.tvSeeMap);
        tvEmpty = header.findViewById(R.id.tvEmpty);
        etSearch = header.findViewById(R.id.etSearch);
        sectionLive = header.findViewById(R.id.sectionLive);
        liveContainer = header.findViewById(R.id.liveContainer);
        chipGroup = header.findViewById(R.id.chipGroup);

        adapter = new EventStudentList(this, shownUpcoming);
        lvEvents.setAdapter(adapter);

        // Tap an upcoming event -> details (getItemAtPosition skips the header)
        lvEvents.setOnItemClickListener((parent, view, position, id) -> {
            Object item = parent.getItemAtPosition(position);
            if (item instanceof Event) openDetail((Event) item);
        });

        tvAvatar.setOnClickListener(v -> bottomNav.setSelectedItemId(R.id.nav_profile));
        tvSeeMap.setOnClickListener(v -> bottomNav.setSelectedItemId(R.id.nav_map));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { applyFilters(); }
        });

        chipGroup.setOnCheckedStateChangeListener((group, ids) -> applyFilters());

        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        eventsRef = FirebaseDatabase.getInstance().getReference(Constants.DB_EVENTS);
        historyRef = FirebaseDatabase.getInstance().getReference(Constants.DB_HISTORY).child(uid);

        setGreeting();
        loadUser(uid);
    }

    @Override
    protected void onStart() {
        super.onStart();

        // All events, real time (Lab 4)
        eventsListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                long now = System.currentTimeMillis();
                allUpcoming.clear();
                for (DataSnapshot postSnapshot : snapshot.getChildren()) {
                    Event e = postSnapshot.getValue(Event.class);
                    if (e != null && e.getEndMillis() > now) allUpcoming.add(e);
                }
                allUpcoming.sort((a, b) -> Long.compare(a.getStartMillis(), b.getStartMillis()));
                loaded = true;
                applyFilters();
                syncReminders();
            }
            @Override public void onCancelled(@NonNull DatabaseError error) { }
        };
        eventsRef.addValueEventListener(eventsListener);

        // My check-ins, so live cards can show "Checked in"
        historyListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                checkedIn.clear();
                for (DataSnapshot child : snapshot.getChildren()) {
                    String id = child.child("eventId").getValue(String.class);
                    checkedIn.add(id != null ? id : child.getKey());
                }
                applyFilters();
            }
            @Override public void onCancelled(@NonNull DatabaseError error) { }
        };
        historyRef.addValueEventListener(historyListener);
    }

    @Override
    protected void onStop() {
        super.onStop();
        eventsRef.removeEventListener(eventsListener);
        historyRef.removeEventListener(historyListener);
    }

    @Override
    protected void onResume() {
        super.onResume();
        bottomNav.getMenu().findItem(R.id.nav_home).setChecked(true);
        // Refresh: live/upcoming split changes with time, and reminders may have changed
        applyFilters();
    }

    // ---------- Greeting + name + avatar ----------
    private void setGreeting() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String g = h < 12 ? "Good morning," : h < 18 ? "Good afternoon," : "Good evening,";
        tvGreeting.setText(g);
    }

    private void loadUser(String uid) {
        FirebaseDatabase.getInstance().getReference(Constants.DB_USERS).child(uid).child("name")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        String name = snapshot.getValue(String.class);
                        if (name == null || name.trim().isEmpty()) return;
                        String[] parts = name.trim().split("\\s+");
                        tvName.setText(parts[0]);
                        String ini = parts[0].substring(0, 1)
                                + (parts.length > 1 ? parts[1].substring(0, 1) : "");
                        tvAvatar.setText(ini.toUpperCase(Locale.ROOT));
                    }
                    @Override public void onCancelled(@NonNull DatabaseError error) { }
                });
    }

    // ---------- Split into live + upcoming, then search + chips ----------
    private void applyFilters() {
        if (!loaded) return;

        long now = System.currentTimeMillis();
        String q = etSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
        int chip = chipGroup.getCheckedChipId();
        Set<String> reminders = ReminderHelper.getAllIds(this);

        Calendar today = Calendar.getInstance();
        long weekEnd = now + 7L * 24 * 60 * 60 * 1000;

        List<Event> live = new ArrayList<>();
        shownUpcoming.clear();

        for (Event e : allUpcoming) {
            if (e.getEndMillis() <= now) continue;      // ended while screen was open
            if (!matches(e, q)) continue;

            if (e.getStartMillis() <= now) {
                live.add(e);                            // happening now -> carousel
                continue;
            }

            // Upcoming -> chip filter
            if (chip == R.id.chipToday && !isSameDay(e.getStartMillis(), today)) continue;
            if (chip == R.id.chipWeek && e.getStartMillis() > weekEnd) continue;
            if (chip == R.id.chipReminders && !reminders.contains(e.getEventId())) continue;
            shownUpcoming.add(e);
        }

        renderLive(live);
        adapter.notifyDataSetChanged();

        // Empty message for the upcoming list
        if (shownUpcoming.isEmpty()) {
            String msg;
            if (!q.isEmpty()) msg = "No events match \"" + q + "\"";
            else if (chip == R.id.chipToday) msg = "Nothing else on today.";
            else if (chip == R.id.chipWeek) msg = "No events in the next 7 days.";
            else if (chip == R.id.chipReminders)
                msg = "No reminders yet.\nOpen an event and switch on \"Remind me\".";
            else msg = "No upcoming events yet.";
            tvEmpty.setText(msg);
            tvEmpty.setVisibility(View.VISIBLE);
        } else {
            tvEmpty.setVisibility(View.GONE);
        }
    }

    // ---------- "Happening now" carousel ----------
    private void renderLive(List<Event> live) {
        liveContainer.removeAllViews();
        if (live.isEmpty()) {
            sectionLive.setVisibility(View.GONE);
            return;
        }
        sectionLive.setVisibility(View.VISIBLE);
        tvLiveCount.setText("● " + live.size() + " live");

        float dp = getResources().getDisplayMetrics().density;
        int screenW = getResources().getDisplayMetrics().widthPixels;

        for (Event e : live) {
            View card = getLayoutInflater().inflate(R.layout.list_live_event, liveContainer, false);

            // Only one live event -> card fills the width
            if (live.size() == 1) {
                ViewGroup.LayoutParams lp = card.getLayoutParams();
                lp.width = screenW - (int) (40 * dp);
                card.setLayoutParams(lp);
            }

            TextView tvEnds = card.findViewById(R.id.tvEnds);
            TextView tvTitle = card.findViewById(R.id.tvTitle);
            TextView tvVenue = card.findViewById(R.id.tvVenue);
            Button btnScan = card.findViewById(R.id.btnScan);
            TextView tvCheckedIn = card.findViewById(R.id.tvCheckedIn);

            tvEnds.setText("Ends " + e.getEndTime());
            tvTitle.setText(e.getTitle());
            tvVenue.setText(e.getVenueName());

            boolean done = checkedIn.contains(e.getEventId());
            btnScan.setVisibility(done ? View.GONE : View.VISIBLE);
            tvCheckedIn.setVisibility(done ? View.VISIBLE : View.GONE);

            btnScan.setOnClickListener(v -> startActivity(new Intent(this, ScanQrActivity.class)));
            card.setOnClickListener(v -> openDetail(e));

            liveContainer.addView(card);
        }
    }

    private boolean matches(Event e, String q) {
        if (q.isEmpty()) return true;
        String t = e.getTitle() == null ? "" : e.getTitle().toLowerCase(Locale.ROOT);
        String v = e.getVenueName() == null ? "" : e.getVenueName().toLowerCase(Locale.ROOT);
        return t.contains(q) || v.contains(q);
    }

    private boolean isSameDay(long millis, Calendar day) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        return c.get(Calendar.YEAR) == day.get(Calendar.YEAR)
                && c.get(Calendar.DAY_OF_YEAR) == day.get(Calendar.DAY_OF_YEAR);
    }

    private void openDetail(Event e) {
        Intent intent = new Intent(this, EventDetailActivity.class);
        intent.putExtra(Constants.EXTRA_EVENT_ID, e.getEventId());
        startActivity(intent);
    }

    /** Moves reminders to the latest event times, and removes ones for deleted/ended events. */
    private void syncReminders() {
        Set<String> withReminder = ReminderHelper.getAllIds(this);
        Set<String> stillUpcoming = new HashSet<>();

        for (Event e : allUpcoming) {
            stillUpcoming.add(e.getEventId());
            if (withReminder.contains(e.getEventId())) {
                ReminderHelper.resync(this, e);
            }
        }
        // Reminder switched on, but the event is gone or over -> cancel it
        for (String id : withReminder) {
            if (!stillUpcoming.contains(id)) {
                Event gone = new Event();
                gone.setEventId(id);
                gone.setTitle("");
                gone.setVenueName("");
                gone.setStartTime("");
                ReminderHelper.cancel(this, gone);
            }
        }
    }
}