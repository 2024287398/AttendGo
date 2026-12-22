package com.example.ict602_project;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import com.example.ict602_project.model.Event;

import java.util.HashSet;
import java.util.Set;

public class ReminderHelper {

    private static final long ONE_HOUR = 60 * 60 * 1000L;
    private static final String PREFS = "reminders";
    private static final String KEY_EVENTS = "event_ids";

    /**
     * Schedules a reminder 1 hour before the event starts.
     * @return a message to show the user
     */
    public static String schedule(Context context, Event event) {
        long now = System.currentTimeMillis();
        if (now >= event.getStartMillis()) {
            return "This event has already started.";
        }

        long triggerAt = event.getStartMillis() - ONE_HOUR;
        String message = "Reminder set for 1 hour before the event.";

        // Less than 1 hour left: remind in 5 seconds (handy for the demo too)
        if (triggerAt <= now) {
            triggerAt = now + 5000;
            message = "Event starts within the hour, so you'll be reminded now.";
        }

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pendingIntent = buildPendingIntent(context, event);

        // Exact alarm when allowed (Lab 6), otherwise a close-enough one
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
        }

        remember(context, event.getEventId(), true);
        return message;
    }

    /** Cancels the reminder for this event. */
    public static void cancel(Context context, Event event) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        alarmManager.cancel(buildPendingIntent(context, event));
        remember(context, event.getEventId(), false);
    }

    /** Is a reminder switched on for this event? (saved on the phone) */
    public static boolean isOn(Context context, String eventId) {
        return getSet(context).contains(eventId);
    }

    /** All event IDs that have a reminder switched on. */
    public static Set<String> getAllIds(Context context) {
        return getSet(context);
    }

    /**
     * Quietly updates a reminder to the event's CURRENT time.
     * Used after an event is edited, and after the phone restarts.
     */
    public static void resync(Context context, Event event) {
        long now = System.currentTimeMillis();
        if (now >= event.getStartMillis()) {
            cancel(context, event);           // already started: no reminder needed
        } else if (event.getStartMillis() - ONE_HOUR > now) {
            schedule(context, event);         // still more than 1 hour away: (re)set it
        }
        // within the last hour: it has already fired (or is about to), so leave it
    }

    // ---------- helpers ----------

    private static PendingIntent buildPendingIntent(Context context, Event event) {
        Intent intent = new Intent(context, AlarmReceiver.class);
        intent.putExtra(Constants.EXTRA_EVENT_ID, event.getEventId());
        intent.putExtra(AlarmReceiver.EXTRA_TITLE, event.getTitle());
        intent.putExtra(AlarmReceiver.EXTRA_VENUE, event.getVenueName());
        intent.putExtra(AlarmReceiver.EXTRA_TIME, event.getStartTime());

        return PendingIntent.getBroadcast(
                context,
                event.getEventId().hashCode(),   // one alarm per event
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static Set<String> getSet(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return new HashSet<>(prefs.getStringSet(KEY_EVENTS, new HashSet<>()));
    }

    private static void remember(Context context, String eventId, boolean on) {
        Set<String> set = getSet(context);
        if (on) set.add(eventId);
        else set.remove(eventId);
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putStringSet(KEY_EVENTS, set).apply();
    }
}