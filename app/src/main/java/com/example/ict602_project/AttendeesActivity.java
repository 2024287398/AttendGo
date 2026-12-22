package com.example.ict602_project;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Base64;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.ict602_project.model.Attendance;
import com.example.ict602_project.model.Event;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.io.File;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class AttendeesActivity extends AppCompatActivity {

    TextView tvSubtitle, tvVenueTime, tvLive, tvCount, tvSelfieCount, tvAvgDistance,
            tvResultCount, tvSort, tvEmpty;
    EditText etSearch;
    ChipGroup chipGroup;
    Chip chipAll, chipSelfie, chipNoSelfie;
    ListView listViewAttendees;
    ImageButton btnBack;
    MaterialButton btnExport;

    String eventId;
    Event event;
    DatabaseReference attendanceRef;
    ValueEventListener attendanceListener;

    List<Attendance> allAttendees = new ArrayList<>();
    List<Attendance> shown = new ArrayList<>();
    AttendeeList adapter;

    int sortMode = 0; // 0 = latest first, 1 = earliest first, 2 = name A–Z
    boolean loaded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_attendees);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        tvSubtitle = findViewById(R.id.tvSubtitle);
        tvVenueTime = findViewById(R.id.tvVenueTime);
        tvLive = findViewById(R.id.tvLive);
        tvCount = findViewById(R.id.tvCount);
        tvSelfieCount = findViewById(R.id.tvSelfieCount);
        tvAvgDistance = findViewById(R.id.tvAvgDistance);
        tvResultCount = findViewById(R.id.tvResultCount);
        tvSort = findViewById(R.id.tvSort);
        tvEmpty = findViewById(R.id.tvEmpty);
        etSearch = findViewById(R.id.etSearch);
        chipGroup = findViewById(R.id.chipGroup);
        chipAll = findViewById(R.id.chipAll);
        chipSelfie = findViewById(R.id.chipSelfie);
        chipNoSelfie = findViewById(R.id.chipNoSelfie);
        listViewAttendees = findViewById(R.id.listViewAttendees);
        btnBack = findViewById(R.id.btnBack);
        btnExport = findViewById(R.id.btnExport);

        eventId = getIntent().getStringExtra(Constants.EXTRA_EVENT_ID);
        if (eventId == null) {
            finish();
            return;
        }

        attendanceRef = FirebaseDatabase.getInstance()
                .getReference(Constants.DB_ATTENDANCE).child(eventId);

        adapter = new AttendeeList(this, shown);
        listViewAttendees.setAdapter(adapter);

        btnBack.setOnClickListener(v -> finish());
        btnExport.setOnClickListener(v -> exportCsv());

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { applyFilters(); }
        });

        chipGroup.setOnCheckedStateChangeListener((group, ids) -> applyFilters());

        tvSort.setOnClickListener(v -> {
            sortMode = (sortMode + 1) % 3;
            tvSort.setText(sortMode == 0 ? "Latest first ▾"
                    : sortMode == 1 ? "Earliest first ▴" : "Name A–Z");
            applyFilters();
        });

        listViewAttendees.setOnItemClickListener((parent, view, position, id) ->
                showDetails(shown.get(position)));

        loadEvent();
    }

    // ---------- Event info: title, venue/time, LIVE tag, radius ----------
    private void loadEvent() {
        FirebaseDatabase.getInstance().getReference(Constants.DB_EVENTS).child(eventId)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        event = snapshot.getValue(Event.class);
                        if (event == null) return;

                        tvSubtitle.setText(event.getTitle());
                        tvVenueTime.setText(event.getVenueName() + " · "
                                + event.getStartTime() + " – " + event.getEndTime());

                        long now = System.currentTimeMillis();
                        boolean live = now >= event.getStartMillis() && now <= event.getEndMillis();
                        tvLive.setVisibility(live ? View.VISIBLE : View.GONE);

                        adapter.setRadius(event.getRadius());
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
                loaded = true;
                updateSummary();
                applyFilters();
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

    // ---------- Blue card + chip counts ----------
    private void updateSummary() {
        int withSelfie = 0;
        double totalDist = 0;
        for (Attendance a : allAttendees) {
            if (hasSelfie(a)) withSelfie++;
            totalDist += a.getDistance();
        }
        int n = allAttendees.size();
        tvCount.setText(String.valueOf(n));
        tvSelfieCount.setText(String.valueOf(withSelfie));
        tvAvgDistance.setText(n == 0 ? "–" : Math.round(totalDist / n) + " m");

        chipAll.setText("All · " + n);
        chipSelfie.setText("With selfie · " + withSelfie);
        chipNoSelfie.setText("No selfie · " + (n - withSelfie));
    }

    // ---------- Search + chips + sort ----------
    private void applyFilters() {
        if (!loaded) return;

        String q = etSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
        int chip = chipGroup.getCheckedChipId();

        shown.clear();
        for (Attendance a : allAttendees) {
            String name = a.getStudentName() == null ? "" : a.getStudentName().toLowerCase(Locale.ROOT);
            String id = a.getStudentId() == null ? "" : a.getStudentId().toLowerCase(Locale.ROOT);
            if (!q.isEmpty() && !name.contains(q) && !id.contains(q)) continue;
            if (chip == R.id.chipSelfie && !hasSelfie(a)) continue;
            if (chip == R.id.chipNoSelfie && hasSelfie(a)) continue;
            shown.add(a);
        }

        if (sortMode == 0) {
            shown.sort((x, y) -> Long.compare(y.getCheckInTime(), x.getCheckInTime()));
        } else if (sortMode == 1) {
            shown.sort((x, y) -> Long.compare(x.getCheckInTime(), y.getCheckInTime()));
        } else {
            shown.sort((x, y) -> safe(x.getStudentName()).compareToIgnoreCase(safe(y.getStudentName())));
        }

        adapter.notifyDataSetChanged();

        int n = shown.size();
        if (allAttendees.isEmpty()) {
            tvResultCount.setText("");
            tvEmpty.setText("No one has checked in yet.");
            tvEmpty.setVisibility(View.VISIBLE);
        } else if (n == 0) {
            tvResultCount.setText("0 results");
            tvEmpty.setText("No attendees match your search or filter.");
            tvEmpty.setVisibility(View.VISIBLE);
        } else {
            tvResultCount.setText(n == allAttendees.size()
                    ? n + (n == 1 ? " attendee" : " attendees")
                    : "Showing " + n + " of " + allAttendees.size());
            tvEmpty.setVisibility(View.GONE);
        }
    }

    // ---------- Tap a row: details + full selfie ----------
    private void showDetails(Attendance a) {
        SimpleDateFormat fmt = new SimpleDateFormat("d MMM yyyy · h:mm:ss a", Locale.ENGLISH);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);

        TextView info = new TextView(this);
        info.setText("Student ID: " + a.getStudentId()
                + "\nChecked in: " + fmt.format(new Date(a.getCheckInTime()))
                + "\nDistance from venue: " + Math.round(a.getDistance()) + " m"
                + (hasSelfie(a) ? "" : "\nNo selfie taken"));
        info.setTextSize(14);
        box.addView(info);

        if (hasSelfie(a)) {
            try {
                byte[] bytes = Base64.decode(a.getSelfie(), Base64.DEFAULT);
                Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                ImageView iv = new ImageView(this);
                iv.setAdjustViewBounds(true);
                iv.setImageBitmap(bmp);
                iv.setPadding(0, pad / 2, 0, 0);
                box.addView(iv);
            } catch (Exception ignored) { }
        }

        new AlertDialog.Builder(this)
                .setTitle(a.getStudentName())
                .setView(box)
                .setPositiveButton("Close", null)
                .show();
    }

    // ---------- Export: CSV file shared via WhatsApp / email / Drive (Lab 7 intent) ----------
    private void exportCsv() {
        if (allAttendees.isEmpty()) {
            Toast.makeText(this, "No attendees to export yet", Toast.LENGTH_SHORT).show();
            return;
        }

        List<Attendance> rows = new ArrayList<>(allAttendees);
        rows.sort((x, y) -> Long.compare(x.getCheckInTime(), y.getCheckInTime()));

        String title = event != null ? event.getTitle() : "Event";
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH);

        StringBuilder csv = new StringBuilder();
        csv.append("No,Name,Student ID,Check-in time,Distance (m),Selfie\n");
        int i = 1;
        for (Attendance a : rows) {
            csv.append(i++).append(',')
                    .append(cell(a.getStudentName())).append(',')
                    .append(cell(a.getStudentId())).append(',')
                    .append(fmt.format(new Date(a.getCheckInTime()))).append(',')
                    .append(Math.round(a.getDistance())).append(',')
                    .append(hasSelfie(a) ? "Yes" : "No").append('\n');
        }

        try {
            File dir = new File(getCacheDir(), "exports");
            if (!dir.exists()) dir.mkdirs();
            String safeName = title.replaceAll("[^A-Za-z0-9]+", "_");
            File file = new File(dir, "Attendance_" + safeName + ".csv");
            try (FileWriter w = new FileWriter(file)) {
                w.write(csv.toString());
            }

            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/csv");
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.putExtra(Intent.EXTRA_SUBJECT, "Attendance: " + title);
            share.putExtra(Intent.EXTRA_TEXT, title + " · " + rows.size() + " checked in");
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, "Export attendance"));
        } catch (Exception e) {
            Toast.makeText(this, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    /** Wraps a CSV cell in quotes if it has commas or quotes. */
    private String cell(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    private String safe(String s) {
        return s == null ? "" : s;
    }

    private boolean hasSelfie(Attendance a) {
        return a.getSelfie() != null && !a.getSelfie().isEmpty();
    }
}