package com.example.ict602_project;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.ict602_project.model.Event;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.zxing.BarcodeFormat;
import com.journeyapps.barcodescanner.BarcodeEncoder;

public class EventQrActivity extends AppCompatActivity {

    // Every AttendGo QR starts with this, so the scanner can reject other QR codes
    public static final String QR_PREFIX = "ATTENDGO:";

    TextView tvTitle, tvMeta, tvCount;
    ImageView ivQr;
    ImageButton btnBack;
    Button btnAttendees;

    String eventId;
    DatabaseReference attendanceRef;
    ValueEventListener countListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_event_qr);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Keep the screen on while the QR is being shown (e.g. on a projector)
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        tvTitle = findViewById(R.id.tvTitle);
        tvMeta = findViewById(R.id.tvMeta);
        tvCount = findViewById(R.id.tvCount);
        ivQr = findViewById(R.id.ivQr);
        btnBack = findViewById(R.id.btnBack);
        btnAttendees = findViewById(R.id.btnAttendees);

        eventId = getIntent().getStringExtra(Constants.EXTRA_EVENT_ID);
        if (eventId == null) {
            finish();
            return;
        }

        // 1. Generate the QR code (ZXing)
        generateQr(QR_PREFIX + eventId);

        // 2. Show the event title and details
        loadEvent();

        attendanceRef = FirebaseDatabase.getInstance()
                .getReference(Constants.DB_ATTENDANCE)
                .child(eventId);

        btnBack.setOnClickListener(v -> finish());
        btnAttendees.setOnClickListener(v -> {
            Intent intent = new Intent(this, AttendeesActivity.class);
            intent.putExtra(Constants.EXTRA_EVENT_ID, eventId);
            startActivity(intent);
        });
    }

    private void generateQr(String content) {
        try {
            BarcodeEncoder encoder = new BarcodeEncoder();
            Bitmap bitmap = encoder.encodeBitmap(content, BarcodeFormat.QR_CODE, 700, 700);
            ivQr.setImageBitmap(bitmap);
        } catch (Exception e) {
            Toast.makeText(this, "Could not create QR code", Toast.LENGTH_SHORT).show();
        }
    }

    private void loadEvent() {
        FirebaseDatabase.getInstance().getReference(Constants.DB_EVENTS).child(eventId)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        Event e = snapshot.getValue(Event.class);
                        if (e != null) {
                            tvTitle.setText(e.getTitle());
                            tvMeta.setText(e.getDate() + " · " + e.getStartTime() + " · " + e.getVenueName());
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) { }
                });
    }

    @Override
    protected void onStart() {
        super.onStart();
        // 3. Live check-in count (updates instantly when students check in)
        countListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                long count = snapshot.getChildrenCount();
                tvCount.setText("●  " + count + (count == 1 ? " student" : " students") + " checked in");
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) { }
        };
        attendanceRef.addValueEventListener(countListener);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (countListener != null) attendanceRef.removeEventListener(countListener);
    }
}