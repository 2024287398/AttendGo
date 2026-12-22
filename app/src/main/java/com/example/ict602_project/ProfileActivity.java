package com.example.ict602_project;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.ict602_project.model.Attendance;
import com.example.ict602_project.model.User;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;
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

public class ProfileActivity extends AppCompatActivity {

    TextView tvInitials, tvName, tvRole, tvStudentId, tvEmail, tvAttended, tvThisMonth;
    MaterialCardView cardStats;
    LinearLayout statsRow, rowEdit, rowPassword, rowNotifications, rowSupport, rowAbout;
    Button btnLogout;
    BottomNavigationView bottomNav;

    String uid;
    DatabaseReference myRef;
    User me;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_profile);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        tvInitials = findViewById(R.id.tvInitials);
        tvName = findViewById(R.id.tvName);
        tvRole = findViewById(R.id.tvRole);
        tvStudentId = findViewById(R.id.tvStudentId);
        tvEmail = findViewById(R.id.tvEmail);
        tvAttended = findViewById(R.id.tvAttended);
        tvThisMonth = findViewById(R.id.tvThisMonth);
        cardStats = findViewById(R.id.cardStats);
        statsRow = findViewById(R.id.statsRow);
        rowEdit = findViewById(R.id.rowEdit);
        rowPassword = findViewById(R.id.rowPassword);
        rowNotifications = findViewById(R.id.rowNotifications);
        rowSupport = findViewById(R.id.rowSupport);
        rowAbout = findViewById(R.id.rowAbout);
        btnLogout = findViewById(R.id.btnLogout);
        bottomNav = findViewById(R.id.bottomNav);

        NavHelper.setup(this, bottomNav, R.id.nav_profile);

        uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        myRef = FirebaseDatabase.getInstance().getReference(Constants.DB_USERS).child(uid);

        loadProfile();
        loadStats();

        statsRow.setOnClickListener(v -> bottomNav.setSelectedItemId(R.id.nav_history));
        rowEdit.setOnClickListener(v -> showEditDialog());
        rowPassword.setOnClickListener(v -> confirmPasswordReset());
        rowNotifications.setOnClickListener(v -> openNotificationSettings());
        rowSupport.setOnClickListener(v -> emailSupport());
        rowAbout.setOnClickListener(v -> showAbout());
        btnLogout.setOnClickListener(v -> confirmLogout());
    }

    // ---------- READ: profile ----------
    private void loadProfile() {
        myRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                me = snapshot.getValue(User.class);
                if (me == null) return;

                boolean organiser = Constants.ROLE_ORGANISER.equals(me.getRole());

                tvName.setText(me.getName());
                tvRole.setText(organiser ? "ORGANISER" : "STUDENT");
                tvStudentId.setText(me.getStudentId());
                tvEmail.setText(me.getEmail());
                tvInitials.setText(initials(me.getName()));

                // Organisers: no student bottom bar and no attendance stats
                if (organiser) {
                    bottomNav.setVisibility(View.GONE);
                    cardStats.setVisibility(View.GONE);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) { }
        });
    }

    // ---------- READ: attendance stats from history/{uid} ----------
    private void loadStats() {
        FirebaseDatabase.getInstance().getReference(Constants.DB_HISTORY).child(uid)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        Calendar now = Calendar.getInstance();
                        int total = 0, thisMonth = 0;
                        for (DataSnapshot child : snapshot.getChildren()) {
                            Attendance a = child.getValue(Attendance.class);
                            if (a == null) continue;
                            total++;
                            Calendar c = Calendar.getInstance();
                            c.setTimeInMillis(a.getCheckInTime());
                            if (c.get(Calendar.YEAR) == now.get(Calendar.YEAR)
                                    && c.get(Calendar.MONTH) == now.get(Calendar.MONTH)) {
                                thisMonth++;
                            }
                        }
                        tvAttended.setText(String.valueOf(total));
                        tvThisMonth.setText(String.valueOf(thisMonth));
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) { }
                });
    }

    // ---------- UPDATE: edit name + student ID ----------
    private void showEditDialog() {
        if (me == null) return;

        EditText etName = new EditText(this);
        etName.setHint("Full name");
        etName.setText(me.getName());
        etName.setInputType(InputType.TYPE_TEXT_VARIATION_PERSON_NAME | InputType.TYPE_TEXT_FLAG_CAP_WORDS);

        EditText etStudentId = new EditText(this);
        etStudentId.setHint("Student / staff ID");
        etStudentId.setText(me.getStudentId());
        etStudentId.setInputType(InputType.TYPE_CLASS_NUMBER);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(etName);
        box.addView(etStudentId);

        new AlertDialog.Builder(this)
                .setTitle("Edit profile")
                .setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    String name = etName.getText().toString().trim();
                    String studentId = etStudentId.getText().toString().trim();
                    if (TextUtils.isEmpty(name) || TextUtils.isEmpty(studentId)) {
                        Toast.makeText(this, "Name and ID can't be empty", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Map<String, Object> changes = new HashMap<>();
                    changes.put("name", name);
                    changes.put("studentId", studentId);
                    myRef.updateChildren(changes).addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            Toast.makeText(this, "Profile updated", Toast.LENGTH_SHORT).show();
                            loadProfile();
                        } else {
                            Toast.makeText(this, "Error: " + task.getException().getMessage(),
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---------- Change password (Firebase reset email) ----------
    private void confirmPasswordReset() {
        if (me == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Change password")
                .setMessage("We'll email a link to " + me.getEmail()
                        + " where you can set a new password.")
                .setPositiveButton("Send link", (d, w) ->
                        FirebaseAuth.getInstance().sendPasswordResetEmail(me.getEmail())
                                .addOnCompleteListener(task -> Toast.makeText(this,
                                        task.isSuccessful()
                                                ? "Link sent. Check your email."
                                                : "Could not send: " + task.getException().getMessage(),
                                        Toast.LENGTH_LONG).show()))
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---------- Opens the phone's notification settings for AttendGo ----------
    private void openNotificationSettings() {
        Intent intent;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        } else {
            intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName()));
        }
        startActivity(intent);
    }

    // ---------- Connectivity: email intent (Lab 7) ----------
    private void emailSupport() {
        Intent intent = new Intent(Intent.ACTION_SENDTO);
        intent.setData(Uri.parse("mailto:"));
        intent.putExtra(Intent.EXTRA_EMAIL, new String[]{"support@attendgo.example"});
        intent.putExtra(Intent.EXTRA_SUBJECT, "AttendGo help");
        intent.putExtra(Intent.EXTRA_TEXT, "Hi, I need help with: ");
        try {
            startActivity(Intent.createChooser(intent, "Send email"));
        } catch (Exception e) {
            Toast.makeText(this, "No email app found", Toast.LENGTH_SHORT).show();
        }
    }

    private void showAbout() {
        new AlertDialog.Builder(this)
                .setTitle("About AttendGo")
                .setMessage("AttendGo v1.0\n\nSmart event attendance with QR code and GPS verification.\n\n"
                        + "Organisers create events and show a QR code. Students scan it, and the "
                        + "check-in only counts if they are at the venue.\n\nICT602 Mobile Technology and Development")
                .setPositiveButton("OK", null)
                .show();
    }

    // ---------- Logout ----------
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
    }

    private String initials(String name) {
        if (name == null || name.trim().isEmpty()) return "?";
        String[] parts = name.trim().split("\\s+");
        String s = parts[0].substring(0, 1) + (parts.length > 1 ? parts[1].substring(0, 1) : "");
        return s.toUpperCase(Locale.ROOT);
    }
}