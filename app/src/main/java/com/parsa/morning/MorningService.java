package com.parsa.morning;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MorningService extends Service {
    private static final String CHANNEL = "parsa_morning_report";
    private TextToSpeech tts;
    private ExecutorService worker;
    private boolean started = false;

    @Override public void onCreate() {
        super.onCreate();
        createChannel();
        Notification.Builder b = new Notification.Builder(this, CHANNEL)
                .setContentTitle("Parsa Morning").setContentText("گزارش صبحگاهی در حال آماده‌سازی است")
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setOngoing(true);
        startForeground(6101, b.build());
        worker = Executors.newSingleThreadExecutor();
    }
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        AlarmScheduler.scheduleNext(this);
        if (!started) {
            started = true;
            worker.execute(() -> {
                WeatherClient.Forecast weather = null;
                try { weather = WeatherClient.load(); } catch (Exception ignored) {}
                NewsClient.News news = NewsClient.load();
                String greeting = greeting();
                String weatherSpeech = weather == null ? "اطلاعات آب‌وهوا در دسترس نیست." : weather.speech;
                String important = news.urgent == null ? "" : news.urgent;
                String speech = greeting + ". " + weatherSpeech + (important.isEmpty() ? "" : ". " + important);
                getSharedPreferences("morning", MODE_PRIVATE).edit()
                        .putString("weather", weather == null ? "دریافت آب‌وهوا ناموفق بود." : weather.display)
                        .putString("news", news.display).putString("message", greeting).apply();
                tts = new TextToSpeech(getApplicationContext(), status -> {
                    if (status == TextToSpeech.SUCCESS) {
                        int lang = tts.setLanguage(new Locale("fa", "IR"));
                        if (lang == TextToSpeech.LANG_MISSING_DATA || lang == TextToSpeech.LANG_NOT_SUPPORTED)
                            tts.setLanguage(new Locale("fa"));
                        tts.setSpeechRate(0.94f);
                        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                            @Override public void onStart(String id) {}
                            @Override public void onDone(String id) { stopSelf(); }
                            @Override public void onError(String id) { stopSelf(); }
                        });
                        tts.speak(speech, TextToSpeech.QUEUE_FLUSH, null, "parsa_morning_done");
                    } else stopSelf();
                });
            });
        }
        return START_NOT_STICKY;
    }
    private String greeting() {
        String[] messages = {"صبح بخیر پدرام، روزت را با انرژی شروع کن.",
                "صبح بخیر پدرام، امیدوارم امروز پر از اتفاق‌های خوب باشد.",
                "پدرام عزیز، وقت یک روز تازه و پرانرژی است. روز خوبی داشته باشی.",
                "صبح به‌خیر، امروز هم می‌تواند شروع یک اتفاق عالی باشد."};
        int day = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR);
        return messages[day % messages.length];
    }
    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "گزارش صبحگاهی", NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
        }
    }
    @Override public void onDestroy() {
        if (tts != null) { tts.stop(); tts.shutdown(); }
        if (worker != null) worker.shutdownNow();
        stopForeground(true); super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
