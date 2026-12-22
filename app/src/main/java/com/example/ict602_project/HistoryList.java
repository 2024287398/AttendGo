package com.example.ict602_project;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.example.ict602_project.model.Attendance;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class HistoryList extends ArrayAdapter<Attendance> {

    private final Activity context;
    private final List<Attendance> list;

    // Decoded selfies are kept here so we don't decode again while scrolling
    private final Map<String, Bitmap> selfieCache = new HashMap<>();

    private final SimpleDateFormat monthFmt = new SimpleDateFormat("MMMM yyyy", Locale.ENGLISH);
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("EEE, d MMM · h:mm a", Locale.ENGLISH);

    public HistoryList(Activity context, List<Attendance> list) {
        super(context, R.layout.list_history, list);
        this.context = context;
        this.list = list;
    }

    @NonNull
    @Override
    public View getView(int position, View convertView, @NonNull ViewGroup parent) {
        View row = convertView;
        if (row == null) {
            row = context.getLayoutInflater().inflate(R.layout.list_history, parent, false);
        }

        TextView tvMonthHeader = row.findViewById(R.id.tvMonthHeader);
        ImageView ivSelfie = row.findViewById(R.id.ivSelfie);
        TextView tvTitle = row.findViewById(R.id.tvTitle);
        TextView tvVenue = row.findViewById(R.id.tvVenue);
        TextView tvTime = row.findViewById(R.id.tvTime);
        TextView tvDistance = row.findViewById(R.id.tvDistance);

        Attendance a = list.get(position);

        // ---- Month header: show only when the month changes ----
        String month = monthFmt.format(new Date(a.getCheckInTime()));
        String prevMonth = position == 0 ? null
                : monthFmt.format(new Date(list.get(position - 1).getCheckInTime()));
        if (!month.equals(prevMonth)) {
            tvMonthHeader.setText(month.toUpperCase(Locale.ENGLISH));
            tvMonthHeader.setVisibility(View.VISIBLE);
        } else {
            tvMonthHeader.setVisibility(View.GONE);
        }

        // ---- Text ----
        tvTitle.setText(a.getEventTitle());
        tvVenue.setText(a.getVenueName());
        tvTime.setText(timeFmt.format(new Date(a.getCheckInTime())));
        tvDistance.setText(Math.round(a.getDistance()) + " m");

        // ---- Selfie thumbnail, or a green tick if there's none ----
        Bitmap bmp = getSelfie(a);
        if (bmp != null) {
            ivSelfie.setImageTintList(null);
            ivSelfie.setPadding(0, 0, 0, 0);
            ivSelfie.setScaleType(ImageView.ScaleType.CENTER_CROP);
            ivSelfie.setImageBitmap(bmp);
        } else {
            int pad = (int) (14 * context.getResources().getDisplayMetrics().density);
            ivSelfie.setPadding(pad, pad, pad, pad);
            ivSelfie.setScaleType(ImageView.ScaleType.FIT_CENTER);
            ivSelfie.setImageResource(R.drawable.ic_check);
            ivSelfie.setImageTintList(ContextCompat.getColorStateList(context, R.color.success));
        }

        return row;
    }

    private Bitmap getSelfie(Attendance a) {
        // New check-ins: tiny thumbnail. Old ones: the full selfie (still works).
        String s = a.getSelfieThumb();
        boolean isThumb = s != null && !s.isEmpty();
        if (!isThumb) s = a.getSelfie();
        if (s == null || s.isEmpty()) return null;

        String key = a.getEventId() + "_" + s.length();
        if (selfieCache.containsKey(key)) return selfieCache.get(key);

        Bitmap bmp = null;
        try {
            byte[] bytes = Base64.decode(s, Base64.DEFAULT);
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = isThumb ? 1 : 4; // thumbnail is already small
            bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
        } catch (Exception ignored) { }
        selfieCache.put(key, bmp);
        return bmp;
    }
}