package com.example.ict602_project;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Base64;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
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
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HistoryActivity extends AppCompatActivity {

    TextView tvTotal, tvThisMonth, tvWithSelfie, tvResultCount, tvSort, tvEmpty;
    EditText etSearch;
    ChipGroup chipGroup;
    ListView lvHistory;
    BottomNavigationView bottomNav;

    List<Attendance> allItems = new ArrayList<>();   // everything from Firebase
    List<Attendance> shownItems = new ArrayList<>(); // after search/filter/sort
    HistoryList adapter;

    boolean newestFirst = true;
    boolean loaded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_history);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        tvTotal = findViewById(R.id.tvTotal);
        tvThisMonth = findViewById(R.id.tvThisMonth);
        tvWithSelfie = findViewById(R.id.tvWithSelfie);
        tvResultCount = findViewById(R.id.tvResultCount);
        tvSort = findViewById(R.id.tvSort);
        tvEmpty = findViewById(R.id.tvEmpty);
        etSearch = findViewById(R.id.etSearch);
        chipGroup = findViewById(R.id.chipGroup);
        lvHistory = findViewById(R.id.lvHistory);
        bottomNav = findViewById(R.id.bottomNav);

        NavHelper.setup(this, bottomNav, R.id.nav_history);

        adapter = new HistoryList(this, shownItems);
        lvHistory.setAdapter(adapter);
        lvHistory.setOnItemClickListener((parent, view, position, id) ->
                showDetails(shownItems.get(position)));

        // Search: filter as the user types
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { applyFilters(); }
        });

        // Filter chips
        chipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> applyFilters());

        // Sort toggle
        tvSort.setOnClickListener(v -> {
            newestFirst = !newestFirst;
            tvSort.setText(newestFirst ? "Newest first ▾" : "Oldest first ▴");
            applyFilters();
        });

        loadHistory();
    }

    // ---------- READ: history/{uid} ----------
    private void loadHistory() {
        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseDatabase.getInstance().getReference(Constants.DB_HISTORY).child(uid)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        allItems.clear();
                        for (DataSnapshot child : snapshot.getChildren()) {
                            Attendance a = child.getValue(Attendance.class);
                            if (a != null) allItems.add(a);
                        }
                        loaded = true;
                        updateSummary();
                        applyFilters();
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) { }
                });
    }

    // ---------- Blue summary card ----------
    private void updateSummary() {
        Calendar now = Calendar.getInstance();
        int thisMonth = 0, withSelfie = 0;
        for (Attendance a : allItems) {
            if (isThisMonth(a.getCheckInTime(), now)) thisMonth++;
            if (hasSelfie(a)) withSelfie++;
        }
        tvTotal.setText(String.valueOf(allItems.size()));
        tvThisMonth.setText(String.valueOf(thisMonth));
        tvWithSelfie.setText(String.valueOf(withSelfie));
    }

    // ---------- Search + chip filter + sort ----------
    private void applyFilters() {
        if (!loaded) return;

        String q = etSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
        int chip = chipGroup.getCheckedChipId();

        Calendar now = Calendar.getInstance();
        Calendar threeMonthsAgo = Calendar.getInstance();
        threeMonthsAgo.add(Calendar.MONTH, -3);

        shownItems.clear();
        for (Attendance a : allItems) {
            // search by event title or venue
            if (!q.isEmpty()) {
                String title = a.getEventTitle() == null ? "" : a.getEventTitle().toLowerCase(Locale.ROOT);
                String venue = a.getVenueName() == null ? "" : a.getVenueName().toLowerCase(Locale.ROOT);
                if (!title.contains(q) && !venue.contains(q)) continue;
            }
            // chip filter
            if (chip == R.id.chipMonth && !isThisMonth(a.getCheckInTime(), now)) continue;
            if (chip == R.id.chip3Months && a.getCheckInTime() < threeMonthsAgo.getTimeInMillis()) continue;
            if (chip == R.id.chipSelfie && !hasSelfie(a)) continue;

            shownItems.add(a);
        }

        // sort by check-in time
        shownItems.sort((x, y) -> newestFirst
                ? Long.compare(y.getCheckInTime(), x.getCheckInTime())
                : Long.compare(x.getCheckInTime(), y.getCheckInTime()));

        adapter.notifyDataSetChanged();

        // result count + empty state
        if (allItems.isEmpty()) {
            tvResultCount.setText("");
            tvEmpty.setText("No check-ins yet.\nScan an event QR to get started.");
            tvEmpty.setVisibility(View.VISIBLE);
        } else if (shownItems.isEmpty()) {
            tvResultCount.setText("0 results");
            tvEmpty.setText("No check-ins match your search or filter.");
            tvEmpty.setVisibility(View.VISIBLE);
        } else {
            int n = shownItems.size();
            tvResultCount.setText(n == allItems.size()
                    ? n + (n == 1 ? " check-in" : " check-ins")
                    : "Showing " + n + " of " + allItems.size());
            tvEmpty.setVisibility(View.GONE);
        }
    }

    // ---------- Tap a row: details + full selfie ----------
    // ---------- Tap a row: details + full selfie (loaded only now) ----------
    private void showDetails(Attendance a) {
        SimpleDateFormat fmt = new SimpleDateFormat("EEEE, d MMM yyyy · h:mm a", Locale.ENGLISH);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);

        TextView info = new TextView(this);
        info.setText("Venue: " + a.getVenueName()
                + "\nChecked in: " + fmt.format(new Date(a.getCheckInTime()))
                + "\nDistance from venue: " + a.getDistance() + " m");
        info.setTextSize(14);
        box.addView(info);

        ImageView iv = new ImageView(this);
        iv.setAdjustViewBounds(true);
        iv.setPadding(0, pad / 2, 0, 0);

        if (hasSelfie(a)) {
            box.addView(iv);
            if (a.getSelfie() != null && !a.getSelfie().isEmpty()) {
                showBase64(iv, a.getSelfie());          // old check-in: full photo already here
            } else {
                showBase64(iv, a.getSelfieThumb());     // show the small one first...
                String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
                FirebaseDatabase.getInstance().getReference(Constants.DB_ATTENDANCE)
                        .child(a.getEventId()).child(uid).child("selfie")
                        .addListenerForSingleValueEvent(new ValueEventListener() {
                            @Override
                            public void onDataChange(@NonNull DataSnapshot snapshot) {
                                String full = snapshot.getValue(String.class);
                                if (full != null && !full.isEmpty()) showBase64(iv, full); // ...then the full one
                            }
                            @Override public void onCancelled(@NonNull DatabaseError error) { }
                        });
            }
        }

        new AlertDialog.Builder(this)
                .setTitle(a.getEventTitle())
                .setView(box)
                .setPositiveButton("OK", null)
                .show();
    }

    private void showBase64(ImageView iv, String s) {
        try {
            byte[] bytes = Base64.decode(s, Base64.DEFAULT);
            iv.setImageBitmap(BitmapFactory.decodeByteArray(bytes, 0, bytes.length));
        } catch (Exception ignored) { }
    }

    private boolean isThisMonth(long millis, Calendar now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        return c.get(Calendar.YEAR) == now.get(Calendar.YEAR)
                && c.get(Calendar.MONTH) == now.get(Calendar.MONTH);
    }

    private boolean hasSelfie(Attendance a) {
        return (a.getSelfieThumb() != null && !a.getSelfieThumb().isEmpty())
                || (a.getSelfie() != null && !a.getSelfie().isEmpty());
    }
}