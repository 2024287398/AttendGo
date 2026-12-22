package com.example.ict602_project;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;

import androidx.core.app.NotificationCompat;

import androidx.annotation.NonNull;
import com.example.ict602_project.model.Event;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class AlarmReceiver extends BroadcastReceiver {

    public static final String CHANNEL_ID = "event_reminder_channel";

    // Extras sent with the alarm
    public static final String EXTRA_TITLE = "title";
    public static final String EXTRA_VENUE = "venue";
    public static final String EXTRA_TIME = "time";

    @Override
    public void onReceive(Context context, Intent intent) {
        String eventId = intent.getStringExtra(Constants.EXTRA_EVENT_ID);
        if (eventId == null || FirebaseAuth.getInstance().getCurrentUser() == null) return;

        // Keep the receiver alive while we check Firebase
        final PendingResult pending = goAsync();

        FirebaseDatabase.getInstance().getReference(Constants.DB_EVENTS).child(eventId)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        try {
                            Event event = snapshot.getValue(Event.class);
                            long now = System.currentTimeMillis();

                            if (event == null) {
                                // Event was deleted: forget the reminder, no notification
                                ReminderHelper.cancel(context, fakeEvent(eventId));
                            } else if (event.getStartMillis() - now > 70 * 60 * 1000L) {
                                // Event was moved LATER: set the reminder for the new time
                                ReminderHelper.schedule(context, event);
                            } else if (now < event.getStartMillis()) {
                                // Still correct: show it with the latest details
                                intent.putExtra(EXTRA_TITLE, event.getTitle());
                                intent.putExtra(EXTRA_VENUE, event.getVenueName());
                                intent.putExtra(EXTRA_TIME, event.getStartTime());
                                showNotification(context, intent);
                            }
                            // else: event already started -> skip
                        } finally {
                            pending.finish();
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        pending.finish();
                    }
                });
    }

    /** An Event with only its ID set, enough to cancel its alarm. */
    private static Event fakeEvent(String eventId) {
        Event e = new Event();
        e.setEventId(eventId);
        e.setTitle("");
        e.setVenueName("");
        e.setStartTime("");
        return e;
    }

    private void showNotification(Context context, Intent intent) {
        String eventId = intent.getStringExtra(Constants.EXTRA_EVENT_ID);
        String title = intent.getStringExtra(EXTRA_TITLE);
        String venue = intent.getStringExtra(EXTRA_VENUE);
        String time = intent.getStringExtra(EXTRA_TIME);

        // Vibrate (Lab 6)
        Vibrator vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        if (vibrator != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(1000, VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                vibrator.vibrate(1000);
            }
        }

        NotificationManager notificationManager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        // Notification channel (Android 8+), as in Lab 6
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Event reminders", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Reminds you 1 hour before an event");
            channel.enableLights(true);
            channel.setLightColor(Color.BLUE);
            channel.enableVibration(true);
            channel.setVibrationPattern(new long[]{0, 1000, 500, 1000});
            notificationManager.createNotificationChannel(channel);
        }

        // Tapping the notification opens the event details
        Intent openIntent = new Intent(context, EventDetailActivity.class);
        openIntent.putExtra(Constants.EXTRA_EVENT_ID, eventId);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                eventId == null ? 0 : eventId.hashCode(),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_pin)
                .setContentTitle("Starts in 1 hour: " + title)
                .setContentText(time + " · " + venue + " · Tap to check in")
                .setStyle(new NotificationCompat.BigTextStyle()
                        .bigText(time + " at " + venue + "\nDon't forget to scan the QR code to check in."))
                .setColor(Color.parseColor("#1D4ED8"))
                .setDefaults(Notification.DEFAULT_ALL)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        // Each event gets its own notification
        notificationManager.notify(eventId == null ? 1 : eventId.hashCode(), builder.build());
    }
}