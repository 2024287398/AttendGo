package com.example.ict602_project;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.example.ict602_project.model.Event;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class EventStudentList extends ArrayAdapter<Event> {

    private final Activity context;
    private final List<Event> events;

    public EventStudentList(Activity context, List<Event> events) {
        super(context, R.layout.list_event_student, events);
        this.context = context;
        this.events = events;
    }

    @NonNull
    @Override
    public View getView(int position, View convertView, @NonNull ViewGroup parent) {
        View row = (convertView != null)
                ? convertView
                : context.getLayoutInflater().inflate(R.layout.list_event_student, parent, false);

        TextView tvDayHeader = row.findViewById(R.id.tvDayHeader);
        TextView tvMonth = row.findViewById(R.id.tvMonth);
        TextView tvDay = row.findViewById(R.id.tvDay);
        TextView tvTitle = row.findViewById(R.id.tvTitle);
        TextView tvMeta = row.findViewById(R.id.tvMeta);
        ImageView ivBell = row.findViewById(R.id.ivBell);

        Event event = events.get(position);
        Date start = new Date(event.getStartMillis());

        // ---- Day header: only when the day changes ----
        String day = dayLabel(event.getStartMillis());
        String prevDay = position == 0 ? null : dayLabel(events.get(position - 1).getStartMillis());
        if (!day.equals(prevDay)) {
            tvDayHeader.setText(day);
            tvDayHeader.setVisibility(View.VISIBLE);
        } else {
            tvDayHeader.setVisibility(View.GONE);
        }

        // ---- Date box + text ----
        tvMonth.setText(new SimpleDateFormat("MMM", Locale.US).format(start).toUpperCase(Locale.US));
        tvDay.setText(new SimpleDateFormat("d", Locale.US).format(start));
        tvTitle.setText(event.getTitle());
        tvMeta.setText(event.getStartTime() + " · " + event.getVenueName());

        // ---- Bell if a reminder is on for this event ----
        Set<String> reminders = ReminderHelper.getAllIds(context);
        ivBell.setVisibility(reminders.contains(event.getEventId()) ? View.VISIBLE : View.GONE);

        return row;
    }

    /** "TODAY", "TOMORROW", or e.g. "MON, 28 DEC" */
    private String dayLabel(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        Calendar today = Calendar.getInstance();
        Calendar tomorrow = Calendar.getInstance();
        tomorrow.add(Calendar.DAY_OF_YEAR, 1);

        if (sameDay(c, today)) return "TODAY";
        if (sameDay(c, tomorrow)) return "TOMORROW";
        return new SimpleDateFormat("EEE, d MMM", Locale.US).format(new Date(millis)).toUpperCase(Locale.US);
    }

    private boolean sameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }
}