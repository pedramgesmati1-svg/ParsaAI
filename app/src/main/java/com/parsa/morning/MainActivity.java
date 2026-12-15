package com.parsa.morning;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Locale;

public class MainActivity extends Activity {
    private LinearLayout root;
    private TextView weather, news, status;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
        AlarmScheduler.scheduleNext(this);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 100);
        if (Build.VERSION.SDK_INT >= 31) {
            AlarmManager am = (AlarmManager)getSystemService(ALARM_SERVICE);
            if (!am.canScheduleExactAlarms()) {
                status.setText("برای اجرای دقیق در ساعت انتخاب‌شده، اجازه آلارم دقیق را فعال کن.");
                Button allow = button("فعال‌سازی آلارم دقیق");
                allow.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + getPackageName()))));
                root.addView(allow);
            }
        }
        refresh();
        updateScheduleStatus();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(28, 36, 28, 36); root.setBackgroundColor(0xFF0D1B2A);
        scroll.addView(root); setContentView(scroll);
        TextView title = text("PARSA MORNING", 28, 0xFFFFC857); title.setGravity(Gravity.CENTER);
        root.addView(title);
        TextView subtitle = text("طلوع یک روز تازه در تبریز", 16, 0xFFE0E6ED); subtitle.setGravity(Gravity.CENTER);
        root.addView(subtitle);
        status = text("", 15, 0xFFFFC857); root.addView(status);

        Button chooseTime = button("تنظیم ساعت اجرای روزانه");
        chooseTime.setOnClickListener(v -> showTimePicker());
        root.addView(chooseTime);

        root.addView(text("آب‌وهوای تبریز",20,0xFFFFC857)); weather = text("",16,0xFFFFFFFF); root.addView(weather);
        root.addView(text("اخبار مهم",20,0xFFFFC857)); news = text("",16,0xFFFFFFFF); root.addView(news);
        Button run = button("اجرای آزمایشی همین حالا");
        run.setOnClickListener(v -> {
            Intent i = new Intent(this, MorningService.class);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
            status.setText("گزارش آزمایشی شروع شد؛ اجرای روزانه: " + selectedTime());
        });
        root.addView(run);
        Button reload = button("به‌روزرسانی نمایش"); reload.setOnClickListener(v -> refresh()); root.addView(reload);
    }

    private void showTimePicker() {
        android.content.SharedPreferences prefs = getSharedPreferences("morning", MODE_PRIVATE);
        int hour = prefs.getInt("run_hour", 6);
        int minute = prefs.getInt("run_minute", 0);
        new TimePickerDialog(this, (view, selectedHour, selectedMinute) -> {
            getSharedPreferences("morning", MODE_PRIVATE).edit()
                    .putInt("run_hour", selectedHour)
                    .putInt("run_minute", selectedMinute)
                    .apply();
            AlarmScheduler.scheduleNext(this);
            updateScheduleStatus();
        }, hour, minute, true).show();
    }

    private String selectedTime() {
        android.content.SharedPreferences p = getSharedPreferences("morning", MODE_PRIVATE);
        return String.format(Locale.US, "%02d:%02d",
                p.getInt("run_hour", 6), p.getInt("run_minute", 0));
    }

    private void updateScheduleStatus() {
        status.setText("گزارش روزانه هر روز ساعت " + selectedTime());
    }

    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color); t.setPadding(0,14,0,14); return t;
    }
    private Button button(String value) {
        Button b = new Button(this); b.setText(value); return b;
    }
    private void refresh() {
        android.content.SharedPreferences p = getSharedPreferences("morning", MODE_PRIVATE);
        weather.setText(p.getString("weather", "پس از اولین دریافت گزارش، پیش‌بینی اینجا نمایش داده می‌شود."));
        news.setText(p.getString("news", "خبرها پس از اولین دریافت گزارش اینجا نمایش داده می‌شوند."));
    }
    @Override protected void onResume() {
        super.onResume();
        if (weather != null) {
            refresh();
            updateScheduleStatus();
            AlarmScheduler.scheduleNext(this);
        }
    }
}