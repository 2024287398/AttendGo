package com.example.ict602_project;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.exifinterface.media.ExifInterface;

import com.example.ict602_project.model.Event;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class CheckInResultActivity extends AppCompatActivity {

    FrameLayout iconOuter;
    ImageView ivIcon, ivSelfie;
    TextView tvTitle, tvMessage, tvEventTitle, tvDetails, tvSelfie;
    MaterialCardView cardDetails, cardSelfie;
    Button btnPrimary, btnSecondary, btnSelfie;

    boolean success;
    String eventId, reason;
    int distance;
    Event event;

    Uri photoUri;   // where the camera app saves the selfie

    // Opens the phone's camera app (Lab 9)
    ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), saved -> {
                if (saved) processSelfie();
            });

    ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) takeSelfie();
                else Toast.makeText(this, "Camera permission is needed for a selfie", Toast.LENGTH_SHORT).show();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_check_in_result);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        iconOuter = findViewById(R.id.iconOuter);
        ivIcon = findViewById(R.id.ivIcon);
        ivSelfie = findViewById(R.id.ivSelfie);
        tvTitle = findViewById(R.id.tvTitle);
        tvMessage = findViewById(R.id.tvMessage);
        tvEventTitle = findViewById(R.id.tvEventTitle);
        tvDetails = findViewById(R.id.tvDetails);
        tvSelfie = findViewById(R.id.tvSelfie);
        cardDetails = findViewById(R.id.cardDetails);
        cardSelfie = findViewById(R.id.cardSelfie);
        btnPrimary = findViewById(R.id.btnPrimary);
        btnSecondary = findViewById(R.id.btnSecondary);
        btnSelfie = findViewById(R.id.btnSelfie);

        success = getIntent().getBooleanExtra("success", false);
        eventId = getIntent().getStringExtra(Constants.EXTRA_EVENT_ID);
        reason = getIntent().getStringExtra(Constants.EXTRA_REASON);
        distance = getIntent().getIntExtra(Constants.EXTRA_DISTANCE, -1);

        if (success) showSuccess();
        else showFailure();

        loadEvent();
    }

    // ---------- Success ----------
    private void showSuccess() {
        setIcon(R.drawable.ic_check, R.color.success_light, R.color.success);
        tvTitle.setText("You're checked in!");
        tvMessage.setText("Your attendance has been recorded.");
        cardSelfie.setVisibility(View.VISIBLE);

        btnPrimary.setText("Done");
        btnPrimary.setOnClickListener(v -> goHome());

        btnSecondary.setText("View attendance history");
        btnSecondary.setOnClickListener(v -> {
            startActivity(new Intent(this, HistoryActivity.class));
            finish();
        });

        btnSelfie.setOnClickListener(v -> takeSelfie());
    }

    // ---------- Rejected ----------
    private void showFailure() {
        setIcon(R.drawable.ic_close, R.color.error_light, R.color.error);
        cardSelfie.setVisibility(View.GONE);

        tvTitle.setText(distance > 0 ? "You're too far from the venue" : "Check-in not accepted");
        tvMessage.setText(reason != null ? reason : "Please try again.");

        btnPrimary.setText("Try again");
        btnPrimary.setOnClickListener(v -> {
            Intent intent = new Intent(this, ScanQrActivity.class);
            intent.putExtra(Constants.EXTRA_EVENT_ID, eventId);
            startActivity(intent);
            finish();
        });

        btnSecondary.setText("Get directions to venue");
        btnSecondary.setOnClickListener(v -> openDirections());
    }

    private void setIcon(int iconRes, int outerColor, int innerColor) {
        ivIcon.setImageResource(iconRes);
        ViewCompat.setBackgroundTintList(iconOuter,
                ColorStateList.valueOf(ContextCompat.getColor(this, outerColor)));
        ViewCompat.setBackgroundTintList(ivIcon,
                ColorStateList.valueOf(ContextCompat.getColor(this, innerColor)));
    }

    // ---------- Event details for the card ----------
    private void loadEvent() {
        if (eventId == null) {
            cardDetails.setVisibility(View.GONE);
            return;
        }
        FirebaseDatabase.getInstance().getReference(Constants.DB_EVENTS).child(eventId)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        event = snapshot.getValue(Event.class);
                        if (event == null) {
                            cardDetails.setVisibility(View.GONE);
                            return;
                        }
                        tvEventTitle.setText(event.getTitle());

                        if (success) {
                            String now = new SimpleDateFormat("HH:mm, d MMM yyyy", Locale.US).format(new Date());
                            tvDetails.setText("Checked in at: " + now
                                    + "\nVenue: " + event.getVenueName()
                                    + "\nDistance from venue: " + distance + " m (limit " + event.getRadius() + " m)"
                                    + "\nLocation check: Verified ✓");
                        } else if (distance > 0) {
                            tvMessage.setText("You are " + distance + " m away. Move within "
                                    + event.getRadius() + " m of " + event.getVenueName() + " and scan again.");
                            tvDetails.setText("Check-in can also be rejected when:"
                                    + "\n•  a fake GPS app is turned on"
                                    + "\n•  the check-in time has closed"
                                    + "\n•  you have already checked in");
                        } else {
                            tvDetails.setText(event.getVenueName() + " · " + event.getDate()
                                    + " · " + event.getStartTime() + " – " + event.getEndTime());
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) { }
                });
    }

    // ================= Selfie (Lab 9: camera app + Base64 in Realtime Database) =================

    private void takeSelfie() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
            return;
        }
        try {
            File dir = new File(getCacheDir(), "selfies");
            if (!dir.exists()) dir.mkdirs();
            File photo = new File(dir, "selfie_" + System.currentTimeMillis() + ".jpg");
            photoUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photo);
            takePictureLauncher.launch(photoUri);
        } catch (Exception e) {
            Toast.makeText(this, "Could not open camera: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    /** Shrink, fix rotation, convert to Base64, then save. */
    private void processSelfie() {
        try {
            // 1. Read the size first, then load a smaller version (saves memory)
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(photoUri)) {
                BitmapFactory.decodeStream(in, null, bounds);
            }
            int sample = 1;
            while (bounds.outWidth / sample > 1200 || bounds.outHeight / sample > 1200) sample *= 2;

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            Bitmap bitmap;
            try (InputStream in = getContentResolver().openInputStream(photoUri)) {
                bitmap = BitmapFactory.decodeStream(in, null, opts);
            }
            if (bitmap == null) throw new Exception("empty photo");

            // 2. Fix rotation using EXIF (Lab 9)
            int rotation = 0;
            try (InputStream in = getContentResolver().openInputStream(photoUri)) {
                ExifInterface exif = new ExifInterface(in);
                int o = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                if (o == ExifInterface.ORIENTATION_ROTATE_90) rotation = 90;
                else if (o == ExifInterface.ORIENTATION_ROTATE_180) rotation = 180;
                else if (o == ExifInterface.ORIENTATION_ROTATE_270) rotation = 270;
            }

            // 3. Scale down to max 480 px (small enough for the database)
            float scale = 480f / Math.max(bitmap.getWidth(), bitmap.getHeight());
            Matrix matrix = new Matrix();
            if (scale < 1f) matrix.postScale(scale, scale);
            if (rotation != 0) matrix.postRotate(rotation);
            Bitmap small = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);

            // 4. Compress to JPEG and convert to Base64 text
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            small.compress(Bitmap.CompressFormat.JPEG, 60, out);
            String base64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);

            // Show it on screen
            ivSelfie.setImageTintList(null);
            ivSelfie.setPadding(0, 0, 0, 0);
            ivSelfie.setImageBitmap(small);

            saveSelfie(base64, small);
        } catch (Exception e) {
            Toast.makeText(this, "Could not process photo: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    /** Full selfie -> attendance (organiser sees it). Tiny thumbnail -> history (fast lists). */
    private void saveSelfie(String base64, Bitmap small) {
        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();

        // Make a 96 px thumbnail (about 3 KB)
        float s = 96f / Math.max(small.getWidth(), small.getHeight());
        Bitmap thumb = Bitmap.createScaledBitmap(small,
                Math.max(1, Math.round(small.getWidth() * s)),
                Math.max(1, Math.round(small.getHeight() * s)), true);
        ByteArrayOutputStream tOut = new ByteArrayOutputStream();
        thumb.compress(Bitmap.CompressFormat.JPEG, 70, tOut);
        String thumbBase64 = Base64.encodeToString(tOut.toByteArray(), Base64.NO_WRAP);

        Map<String, Object> updates = new HashMap<>();
        updates.put("/" + Constants.DB_ATTENDANCE + "/" + eventId + "/" + uid + "/selfie", base64);
        updates.put("/" + Constants.DB_HISTORY + "/" + uid + "/" + eventId + "/selfieThumb", thumbBase64);

        tvSelfie.setText("Uploading selfie…");
        btnSelfie.setEnabled(false);

        FirebaseDatabase.getInstance().getReference().updateChildren(updates)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        tvSelfie.setText("Selfie added ✓\nThe organiser can see it");
                        btnSelfie.setText("Retake");
                    } else {
                        tvSelfie.setText("Upload failed. Try again.");
                    }
                    btnSelfie.setEnabled(true);
                });
    }

    // ================= Helpers =================

    private void openDirections() {
        if (event == null) return;
        Intent intent = new Intent(Intent.ACTION_VIEW,
                Uri.parse("google.navigation:q=" + event.getLat() + "," + event.getLng()));
        intent.setPackage("com.google.android.apps.maps");
        try {
            startActivity(intent);
        } catch (Exception e) {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(
                    "https://www.google.com/maps/dir/?api=1&destination="
                            + event.getLat() + "," + event.getLng())));
        }
    }

    private void goHome() {
        Intent intent = new Intent(this, StudentHomeActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }
}