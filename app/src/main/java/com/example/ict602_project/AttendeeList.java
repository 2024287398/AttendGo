package com.example.ict602_project;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.util.Base64;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.example.ict602_project.model.Attendance;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AttendeeList extends ArrayAdapter<Attendance> {

    private final Activity context;
    private final List<Attendance> attendees;
    private double radius = 0; // event radius, for the amber "near the edge" badge

    // Decoded selfies, so scrolling doesn't decode again
    private final Map<String, Bitmap> selfieCache = new HashMap<>();
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("h:mm a", Locale.ENGLISH);

    public AttendeeList(Activity context, List<Attendance> attendees) {
        super(context, R.layout.list_attendee, attendees);
        this.context = context;
        this.attendees = attendees;
    }

    public void setRadius(double radius) {
        this.radius = radius;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public View getView(int position, View convertView, @NonNull ViewGroup parent) {
        View item = (convertView != null)
                ? convertView
                : context.getLayoutInflater().inflate(R.layout.list_attendee, parent, false);

        MaterialCardView cardAvatar = item.findViewById(R.id.cardAvatar);
        TextView tvInitials = item.findViewById(R.id.tvInitials);
        ImageView ivSelfie = item.findViewById(R.id.ivSelfie);
        TextView tvName = item.findViewById(R.id.tvName);
        TextView tvInfo = item.findViewById(R.id.tvInfo);
        TextView tvTime = item.findViewById(R.id.tvTime);
        TextView tvDistance = item.findViewById(R.id.tvDistance);

        Attendance a = attendees.get(position);
        float dp = context.getResources().getDisplayMetrics().density;

        tvName.setText(a.getStudentName());
        tvTime.setText(timeFmt.format(new Date(a.getCheckInTime())));

        // ---- Avatar: selfie with green ring, or initials ----
        Bitmap bmp = getSelfie(a);
        if (bmp != null) {
            ivSelfie.setImageBitmap(bmp);
            ivSelfie.setVisibility(View.VISIBLE);
            tvInitials.setVisibility(View.GONE);
            cardAvatar.setStrokeWidth((int) (2 * dp));
            tvInfo.setText(a.getStudentId());
        } else {
            ivSelfie.setVisibility(View.GONE);
            tvInitials.setVisibility(View.VISIBLE);
            tvInitials.setText(initials(a.getStudentName()));
            cardAvatar.setStrokeWidth(0);
            tvInfo.setText(a.getStudentId() + " · No selfie");
        }

        // ---- Distance badge: green, or amber if near the edge of the radius ----
        long dist = Math.round(a.getDistance());
        tvDistance.setText(dist + " m");
        boolean nearEdge = radius > 0 && dist >= radius * 0.75;
        if (nearEdge) {
            tvDistance.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#FEF3C7")));
            tvDistance.setTextColor(Color.parseColor("#B45309"));
        } else {
            tvDistance.setBackgroundTintList(ContextCompat.getColorStateList(context, R.color.success_light));
            tvDistance.setTextColor(ContextCompat.getColor(context, R.color.success));
        }

        return item;
    }

    private Bitmap getSelfie(Attendance a) {
        String s = a.getSelfie();
        if (s == null || s.isEmpty()) return null;
        String key = a.getUid() + "_" + s.length(); // new selfie -> new key
        if (selfieCache.containsKey(key)) return selfieCache.get(key);

        Bitmap bmp = null;
        try {
            byte[] bytes = Base64.decode(s, Base64.DEFAULT);
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = 4; // small thumbnail
            bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
        } catch (Exception ignored) { }
        selfieCache.put(key, bmp);
        return bmp;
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