package com.parsa.ai;

import android.app.Activity;
import android.app.role.RoleManager;
import android.telecom.TelecomManager;
import android.net.Uri;
import android.os.Bundle;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.Manifest;
import android.widget.*;
import android.view.View;
import java.util.*;

public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private EditText number, apiKey;
    private TextView list;
    private static final int ROLE_REQUEST = 100;
    private static final int PERM_REQUEST = 101;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("parsa", MODE_PRIVATE);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(28, 30, 28, 28);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(0xFFF5F6FA);
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("پارسا AI");
        title.setTextSize(28);
        title.setTextColor(0xFF18243A);
        root.addView(title);

        TextView desc = new TextView(this);
        desc.setText("دستیار صوتی تماس — صفحه اختصاصی تماس پارسا");
        desc.setTextSize(15);
        root.addView(desc);

        Switch auto = new Switch(this);
        auto.setText("پاسخ خودکار به شماره‌های مجاز");
        auto.setChecked(prefs.getBoolean("enabled", false));
        auto.setOnCheckedChangeListener((v, checked) -> prefs.edit().putBoolean("enabled", checked).apply());
        root.addView(auto);

        Button role = new Button(this);
        role.setText("فعال‌سازی به‌عنوان برنامه تماس پیش‌فرض");
        role.setOnClickListener(v -> requestDialerRole());
        root.addView(role);

        number = new EditText(this);
        number.setSingleLine(true);
        number.setHint("شماره تلفن مجاز");
        number.setInputType(3);
        root.addView(number);

        Button add = new Button(this);
        add.setText("افزودن شماره");
        add.setOnClickListener(v -> {
            String n = number.getText().toString().trim();
            if (n.isEmpty()) return;
            Set<String> s = new HashSet<>(prefs.getStringSet("allowed", new HashSet<>()));
            s.add(n);
            prefs.edit().putStringSet("allowed", s).apply();
            number.setText("");
            refresh();
        });
        root.addView(add);

        list = new TextView(this);
        list.setTextSize(16);
        root.addView(list);

        apiKey = new EditText(this);
        apiKey.setSingleLine(true);
        apiKey.setHint("کلید API هوش مصنوعی (OpenAI)");
        apiKey.setInputType(129);
        apiKey.setText(prefs.getString("api_key", ""));
        root.addView(apiKey);
        Button saveKey = new Button(this);
        saveKey.setText("ذخیره کلید API");
        saveKey.setOnClickListener(v -> {
            String key = apiKey.getText().toString().trim();
            prefs.edit().putString("api_key", key).apply();
            Toast.makeText(this, key.isEmpty() ? "کلید پاک شد" : "کلید ذخیره شد", Toast.LENGTH_SHORT).show();
        });
        root.addView(saveKey);

        Button permissions = new Button(this);
        permissions.setText("بررسی مجوزهای لازم");
        permissions.setOnClickListener(v -> requestPermissionsIfNeeded());
        root.addView(permissions);

        TextView note = new TextView(this);
        note.setText("برای مکالمه هوشمند، کلید API معتبر لازم است. برنامه صدای مخاطب را با میکروفون گوشی و در حالت بلندگو دریافت می‌کند؛ کیفیت این روش به گوشی و محیط بستگی دارد و باید در تماس واقعی آزمایش شود. از تماس‌گیرنده درباره پردازش صدا رضایت بگیرید.");
        note.setTextSize(13);
        root.addView(note);

        setContentView(scroll);
        refresh();
        requestPermissionsIfNeeded();
    }

    private void refresh() {
        Set<String> s = prefs.getStringSet("allowed", new HashSet<>());
        list.setText("شماره‌های مجاز:\n" + (s.isEmpty() ? "هنوز شماره‌ای ثبت نشده" : android.text.TextUtils.join("\n", s)));
    }

    private void requestDialerRole() {
        try {
            RoleManager rm = (RoleManager)getSystemService(Context.ROLE_SERVICE);
            if (rm != null && android.os.Build.VERSION.SDK_INT >= 29
                    && rm.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                if (rm.isRoleHeld(RoleManager.ROLE_DIALER)) {
                    Toast.makeText(this, "Parsa AI از قبل برنامه تماس پیش‌فرض است", Toast.LENGTH_LONG).show();
                } else {
                    startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_DIALER), ROLE_REQUEST);
                }
                return;
            }
        } catch (Exception e) {
            android.util.Log.e("ParsaAI", "RoleManager request failed", e);
        }

        // Compatibility fallback for Android versions / OEMs where ROLE_DIALER is unavailable.
        try {
            Intent intent = new Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER);
            intent.putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, getPackageName());
            startActivityForResult(intent, ROLE_REQUEST);
        } catch (Exception e) {
            Toast.makeText(this, "امکان بازکردن درخواست برنامه تماس وجود ندارد: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == ROLE_REQUEST) {
            RoleManager rm = (RoleManager)getSystemService(Context.ROLE_SERVICE);
            boolean selected = false;
            try { selected = rm != null && rm.isRoleHeld(RoleManager.ROLE_DIALER); } catch (Exception ignored) {}
            Toast.makeText(this, selected ? "Parsa AI به‌عنوان برنامه تماس پیش‌فرض فعال شد" : "درخواست فعال‌سازی پذیرفته نشد؛ برنامه Phone همچنان پیش‌فرض است", Toast.LENGTH_LONG).show();
        }
    }

    private void requestPermissionsIfNeeded() {
        ArrayList<String> p = new ArrayList<>();
        for (String x : new String[]{Manifest.permission.ANSWER_PHONE_CALLS, Manifest.permission.READ_PHONE_STATE, Manifest.permission.RECORD_AUDIO}) {
            if (checkSelfPermission(x) != PackageManager.PERMISSION_GRANTED) p.add(x);
        }
        if (!p.isEmpty()) requestPermissions(p.toArray(new String[0]), PERM_REQUEST);
    }
}