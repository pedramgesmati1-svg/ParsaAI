package com.parsa.morning;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.AlarmManager;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.speech.tts.TextToSpeech;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private LinearLayout root;
    private TextView weather, news, status, greeting;
    private boolean statusReceiverRegistered = false;
    private final BroadcastReceiver statusReceiver = new BroadcastReceiver() {
        @Override public void onReceive(android.content.Context context, Intent intent) {
            if (status != null && intent != null) status.setText(intent.getStringExtra(MorningService.EXTRA_STATUS));
        }
    };
    private final int navy = 0xFF071B3B, blue = 0xFF123A70, gold = 0xFFFFBD32;
    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xFF08234A);
        getWindow().setNavigationBarColor(0xFF061A38);
        getWindow().getDecorView().setSystemUiVisibility(0);
        buildUi();
        AlarmScheduler.scheduleNext(this);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 100);
        if (Build.VERSION.SDK_INT >= 31) {
            AlarmManager am = (AlarmManager)getSystemService(ALARM_SERVICE);
            if (!am.canScheduleExactAlarms()) {
                status.setText("برای اجرای دقیق، اجازه آلارم را فعال کن.");
                Button allow = actionButton("فعال‌سازی آلارم دقیق");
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
        scroll.setFillViewport(true);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(28));
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF0A3975, 0xFF071B3B, 0xFF03132C}));
        scroll.addView(root);
        setContentView(scroll);

        LinearLayout header = row();
        TextView logo = text("☀", 42, gold); logo.setGravity(Gravity.CENTER); logo.setBackground(round(0xFF174A87, 0xFF4F9FFF, 2, 60));
        header.addView(logo, new LinearLayout.LayoutParams(dp(66), dp(66)));
        LinearLayout brand = column(); brand.setPadding(dp(12), 0, 0, 0);
        brand.addView(text("Parsa Morning", 27, 0xFFFFFFFF));
        brand.addView(text("Your Smart Morning Assistant", 13, 0xFFE0EEFF));
        header.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        TextView settings = text("⚙", 28, 0xFFFFFFFF); settings.setGravity(Gravity.CENTER);
        settings.setBackground(round(0xFF173C70, 0xFF5C91D4, 1, 50));
        header.addView(settings, new LinearLayout.LayoutParams(dp(48), dp(48)));
        root.addView(header);
        space(16);

        LinearLayout welcome = cardColumn();
        greeting = text("👋 صبح بخیر پدرام!", 26, 0xFF08285A);
        greeting.setGravity(Gravity.RIGHT);
        greeting.setTypeface(null, android.graphics.Typeface.BOLD);
        welcome.addView(greeting);
        TextView sub = text("روز خوبی داشته باشی و با انرژی و لبخند شروع کنی... ❤️", 17, 0xFF142B4C);
        sub.setGravity(Gravity.RIGHT);
        welcome.addView(sub);
        root.addView(welcome);
        space(14);

        LinearLayout weatherCard = cardColumn();
        weatherCard.addView(sectionTitle("📍  تبریز                         آب‌وهوای امروز"));
        LinearLayout weatherRow = row();
        TextView sun = text("☀️", 54, gold); sun.setGravity(Gravity.CENTER);
        weatherRow.addView(sun, new LinearLayout.LayoutParams(dp(78), dp(88)));
        LinearLayout tempCol = column(); tempCol.setGravity(Gravity.CENTER_VERTICAL);
        TextView temp = text("--°", 37, 0xFFFFFFFF); temp.setTypeface(null, android.graphics.Typeface.BOLD);
        tempCol.addView(temp); tempCol.addView(text("وضعیت فعلی", 14, 0xFFE1EDFF));
        weatherRow.addView(tempCol, new LinearLayout.LayoutParams(0, -2, 1));
        weatherCard.addView(weatherRow);
        weather = text("برای دریافت پیش‌بینی، گزارش را اجرا یا به‌روزرسانی کن.", 15, 0xFFFFFFFF);
        weather.setGravity(Gravity.RIGHT);
        weatherCard.addView(weather);
        root.addView(weatherCard);
        space(12);

        LinearLayout newsCard = cardColumn();
        newsCard.addView(sectionTitle("📰  اخبار مهم امروز"));
        news = text("خبرها پس از دریافت گزارش صبحگاهی اینجا نمایش داده می‌شوند.", 15, 0xFFFFFFFF);
        news.setGravity(Gravity.RIGHT);
        news.setLineSpacing(dp(5), 1f);
        newsCard.addView(news);
        root.addView(newsCard);
        space(12);

        LinearLayout daily = cardColumn();
        daily.addView(sectionTitle("🌅  طلوع یک روز تازه در تبریز"));
        status = text("", 14, 0xFFFFD36A); status.setGravity(Gravity.RIGHT);
        daily.addView(status);
        Button chooseTime = actionButton("تنظیم ساعت اجرای روزانه");
        chooseTime.setOnClickListener(v -> showTimePicker());
        daily.addView(chooseTime);
        Button run = actionButton("▶  اجرای آزمایشی همین حالا");
        run.setOnClickListener(v -> {
            status.setText("در حال شروع گزارش؛ لطفاً چند لحظه صبر کن...");
            try {
                Intent i = new Intent(this, MorningService.class);
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
            } catch (Exception e) {
                status.setText("شروع سرویس ناموفق بود: " + e.getClass().getSimpleName());
            }
        });
        daily.addView(run);
        Button installVoice = actionButton("⬇  نصب موتور صدای زنانه آفلاین");
        installVoice.setOnClickListener(v -> {
            if (isTinyAvaInstalled()) {
                status.setText("موتور صدای آفلاین نصب است؛ صدای انتخاب‌شده: " + selectedVoiceLabel());
                return;
            }
            new AlertDialog.Builder(this)
                    .setTitle("نصب صدای فارسی آفلاین")
                    .setMessage("برای پخش صدای طبیعی زنانه و فارسی، موتور آوا باید یک‌بار نصب شود (حدود ۷۱ مگابایت). پس از نصب، Parsa Morning بدون اینترنت از آن استفاده می‌کند.")
                    .setNegativeButton("بعداً", null)
                    .setPositiveButton("دریافت موتور", (dialog, which) -> {
                        try {
                            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/mallah yari/tiny-ava/releases/latest/download/tiny-ava-v2.1.2-arm64.apk".replace("mallah yari","mallahyari"))));
                        } catch (Exception e) {
                            status.setText("باز کردن صفحه دریافت موتور ممکن نشد.");
                        }
                    }).show();
        });
        daily.addView(installVoice);
        Button chooseVoice = actionButton("🎙  انتخاب صدای گوینده");
        chooseVoice.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("صدای گوینده")
                .setSingleChoiceItems(new String[]{"مانا — زنانه، استودیویی", "پریسا — زنانه، گرم و صمیمی"},
                        getSharedPreferences("morning", MODE_PRIVATE).getString("voice", "mana").equals("mana") ? 0 : 1,
                        (dialog, which) -> {
                            String voice = which == 0 ? "mana" : "parisa";
                            getSharedPreferences("morning", MODE_PRIVATE).edit().putString("voice", voice).apply();
                            status.setText("صدای " + (which == 0 ? "مانا" : "پریسا") + " برای گزارش بعدی انتخاب شد.");
                            dialog.dismiss();
                        }).setNegativeButton("بستن", null).show());
        daily.addView(chooseVoice);
        Button reload = actionButton("⟳  به‌روزرسانی اطلاعات");
        reload.setOnClickListener(v -> { refresh(); status.setText("نمایش اطلاعات ذخیره‌شده به‌روزرسانی شد."); });
        daily.addView(reload);
        root.addView(daily);
        space(14);

        LinearLayout footer = row(); footer.setGravity(Gravity.CENTER);
        footer.addView(text("🌿  هر روز، فرصتی تازه برای ساختن یک روز بهتر  🌿", 14, 0xFFE5F2FF));
        root.addView(footer);
    }

    private LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout cardColumn() {
        LinearLayout c = column(); c.setPadding(dp(16), dp(14), dp(16), dp(14));
        c.setBackground(round(0xDD153967, 0xFF477DC0, 2, 24));
        return c;
    }
    private GradientDrawable round(int color, int stroke, int sw, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); d.setStroke(dp(sw), stroke); return d;
    }
    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setPadding(0, dp(5), 0, dp(5)); t.setGravity(Gravity.CENTER_VERTICAL);
        t.setFontFeatureSettings("kern"); return t;
    }
    private TextView sectionTitle(String value) {
        TextView t = text(value, 19, gold); t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setGravity(Gravity.RIGHT); return t;
    }
    private Button actionButton(String value) {
        Button b = new Button(this); b.setText(value); b.setTextSize(14);
        b.setTextColor(0xFFFFFFFF); b.setAllCaps(false);
        b.setBackground(round(0xFF17549A, 0xFF64A5FF, 1, 16));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(50)); p.topMargin = dp(8);
        b.setLayoutParams(p); return b;
    }
    private void space(int h) { View v = new View(this); root.addView(v, new LinearLayout.LayoutParams(1, dp(h))); }

    private boolean isTinyAvaInstalled() {
        try {
            getPackageManager().getPackageInfo("com.oncillaai.tinyava", 0);
            return true;
        } catch (Exception ignored) { return false; }
    }
    private String selectedVoiceLabel() {
        return getSharedPreferences("morning", MODE_PRIVATE).getString("voice", "mana").equals("mana") ? "مانا" : "پریسا";
    }

    private void showTimePicker() {
        android.content.SharedPreferences prefs = getSharedPreferences("morning", MODE_PRIVATE);
        int hour = prefs.getInt("run_hour", 6), minute = prefs.getInt("run_minute", 0);
        new TimePickerDialog(this, (view, h, m) -> {
            getSharedPreferences("morning", MODE_PRIVATE).edit().putInt("run_hour", h).putInt("run_minute", m).apply();
            AlarmScheduler.scheduleNext(this); updateScheduleStatus();
        }, hour, minute, true).show();
    }
    private String selectedTime() {
        android.content.SharedPreferences p = getSharedPreferences("morning", MODE_PRIVATE);
        return String.format(Locale.US, "%02d:%02d", p.getInt("run_hour", 6), p.getInt("run_minute", 0));
    }
    private void updateScheduleStatus() { if (status != null) status.setText("گزارش روزانه هر روز ساعت " + selectedTime()); }

    private void refresh() {
        android.content.SharedPreferences p = getSharedPreferences("morning", MODE_PRIVATE);
        String msg = p.getString("message", "صبح بخیر پدرام! روز خوبی داشته باشی.");
        if (greeting != null) greeting.setText("👋 " + msg);
        if (weather != null) weather.setText(formatReport(p.getString("weather", "پس از اولین دریافت گزارش، پیش‌بینی اینجا نمایش داده می‌شود.")));
        if (news != null) news.setText(formatReport(p.getString("news", "خبرها پس از اولین دریافت گزارش اینجا نمایش داده می‌شوند.")));
    }
    private String formatReport(String value) {
        if (value == null || value.trim().isEmpty()) return "اطلاعاتی برای نمایش موجود نیست.";
        return value.replace("•", "  •  ").trim();
    }
    @Override protected void onResume() {
        super.onResume();
        if (!statusReceiverRegistered) {
            IntentFilter filter = new IntentFilter(MorningService.ACTION_STATUS);
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(statusReceiver, filter, RECEIVER_NOT_EXPORTED);
            else registerReceiver(statusReceiver, filter);
            statusReceiverRegistered = true;
        }
        if (weather != null) { refresh(); updateScheduleStatus(); AlarmScheduler.scheduleNext(this); }
    }

    @Override protected void onPause() {
        if (statusReceiverRegistered) {
            try { unregisterReceiver(statusReceiver); } catch (IllegalArgumentException ignored) { }
            statusReceiverRegistered = false;
        }
        super.onPause();
    }
}
