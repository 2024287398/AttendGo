package com.example.ict602_project;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;

import com.example.ict602_project.model.Event;

import java.util.List;
import java.util.Map;

public class EventOrganiserList extends ArrayAdapter<Event> {

    private final Activity context;
    private final List<Event> events;
    private final Map<String, Integer> checkInCounts;   // eventId -> number of check-ins

    // Constructor
    public EventOrganiserList(Activity context, List<Event> events, Map<String, Integer> checkInCounts) {
        super(context, R.layout.list_event_organiser, events);
        this.context = context;
        this.events = events;
        this.checkInCounts = checkInCounts;
    }

    @NonNull
    @Override
    public View getView(int position, View convertView, @NonNull ViewGroup parent) {
        LayoutInflater inflater = context.getLayoutInflater();
        View listViewItem = (convertView != null)
                ? convertView
                : inflater.inflate(R.layout.list_event_organiser, parent, false);

        TextView tvStatus = listViewItem.findViewById(R.id.tvStatus);
        TextView tvTitle = listViewItem.findViewById(R.id.tvTitle);
        TextView tvMeta = listViewItem.findViewById(R.id.tvMeta);
        ImageButton btnEdit = listViewItem.findViewById(R.id.btnEdit);
        Button btnQr = listViewItem.findViewById(R.id.btnQr);
        Button btnAttendees = listViewItem.findViewById(R.id.btnAttendees);

        Event event = events.get(position);

        // Title and details
        tvTitle.setText(event.getTitle());
        tvMeta.setText(event.getDate() + " · " + event.getStartTime() + " · " + event.getVenueName());

        // Status badge: UPCOMING / LIVE / ENDED
        long now = System.currentTimeMillis();
        long checkInOpens = event.getStartMillis() - Constants.CHECKIN_OPEN_BEFORE_MIN * 60 * 1000L;

        if (now > event.getEndMillis()) {
            setBadge(tvStatus, "ENDED", Color.parseColor("#F1F5F9"), Color.parseColor("#475569"));
        } else if (now >= checkInOpens) {
            setBadge(tvStatus, "LIVE · CHECK-IN OPEN", Color.parseColor("#DCFCE7"), Color.parseColor("#166534"));
        } else {
            setBadge(tvStatus, "UPCOMING",
                    ContextCompat.getColor(context, R.color.primary_light),
                    ContextCompat.getColor(context, R.color.primary));
        }

        // Number of check-ins
        Integer count = checkInCounts.get(event.getEventId());
        btnAttendees.setText("Attendees · " + (count == null ? 0 : count));

        // Buttons -> open other screens, passing the event ID
        btnQr.setOnClickListener(v -> openScreen(EventQrActivity.class, event));
        btnAttendees.setOnClickListener(v -> openScreen(AttendeesActivity.class, event));
        btnEdit.setOnClickListener(v -> openScreen(CreateEventActivity.class, event));

        return listViewItem;
    }

    private void setBadge(TextView badge, String text, int bgColor, int textColor) {
        badge.setText(text);
        badge.setTextColor(textColor);
        ViewCompat.setBackgroundTintList(badge, ColorStateList.valueOf(bgColor));
    }

    private void openScreen(Class<?> screen, Event event) {
        Intent intent = new Intent(context, screen);
        intent.putExtra(Constants.EXTRA_EVENT_ID, event.getEventId());
        context.startActivity(intent);
    }
}