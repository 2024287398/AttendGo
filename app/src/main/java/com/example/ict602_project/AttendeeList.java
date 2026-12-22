package com.example.ict602_project;

import android.app.Activity;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.example.ict602_project.model.Attendance;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class AttendeeList extends ArrayAdapter<Attendance> {

    private final Activity context;
    private final List<Attendance> attendees;

    public AttendeeList(Activity context, List<Attendance> attendees) {
        super(context, R.layout.list_attendee, attendees);
        this.context = context;
        this.attendees = attendees;
    }

    @NonNull
    @Override
    public View getView(int position, View convertView, @NonNull ViewGroup parent) {
        LayoutInflater inflater = context.getLayoutInflater();
        View item = (convertView != null)
                ? convertView
                : inflater.inflate(R.layout.list_attendee, parent, false);

        TextView tvInitials = item.findViewById(R.id.tvInitials);
        TextView tvName = item.findViewById(R.id.tvName);
        TextView tvInfo = item.findViewById(R.id.tvInfo);
        TextView tvTime = item.findViewById(R.id.tvTime);
        TextView tvSelfie = item.findViewById(R.id.tvSelfie);

        Attendance a = attendees.get(position);

        tvInitials.setText(initials(a.getStudentName()));
        tvName.setText(a.getStudentName());
        tvInfo.setText(a.getStudentId() + " · " + a.getDistance() + " m from venue");
        tvTime.setText(new SimpleDateFormat("HH:mm", Locale.US).format(new Date(a.getCheckInTime())));

        boolean hasSelfie = a.getSelfie() != null && !a.getSelfie().isEmpty();
        tvSelfie.setText(hasSelfie ? "Selfie ✓ (tap)" : "No selfie");
        tvSelfie.setTextColor(Color.parseColor(hasSelfie ? "#15803D" : "#64748B"));

        return item;
    }

    /** "Nur Aisyah binti Ahmad" -> "NA" */
    private String initials(String name) {
        if (name == null || name.trim().isEmpty()) return "?";
        String[] parts = name.trim().split("\\s+");
        String first = parts[0].substring(0, 1);
        String second = parts.length > 1 ? parts[1].substring(0, 1) : "";
        return (first + second).toUpperCase(Locale.ROOT);
    }
}