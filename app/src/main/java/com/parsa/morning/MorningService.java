package com.parsa.morning;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MorningService extends Service {
    private static final String CHANNEL = "parsa_morning_report";
    private static final int NOTIFICATION_ID = 6101;
    private static final String UTTERANCE_ID = "parsa_morning_done";

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private TextToSpeech tts;
    private ExecutorService worker;
    private boolean started = false;

    @Override public void onCreate() {
        super.onCreate();
        createChannel();
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        Notification notification = builder
                .setContentTitle("Parsa Morning")
                .setContentText("گزارش صبحگاهی در حال آماده‌سازی است")
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setOngoing(true)
                .build();
        startForeground(NOTIFICATION_ID, notification);
        worker = Executors.newSingleThreadExecutor();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        AlarmScheduler.scheduleNext(this);
        if (!started) {
            started = true;
            worker.execute(() -> prepareReport(startId));
        }
        return START_NOT_STICKY;
    }

    private void prepareReport(int startId) {
        WeatherClient.Forecast weather = null;
        try { weather = WeatherClient.load(); } catch (Exception ignored) { }
        NewsClient.News news = NewsClient.load();
        if (news == null) news = new NewsClient.News();

        String greeting = greeting();
        String weatherSpeech = weather == null
                ? "اطلاعات آب‌وهوا در دسترس نیست." : weather.speech;
        String important = news.urgent == null ? "" : news.urgent;
        String speech = greeting + ". " + weatherSpeech
                + (important.isEmpty() ? "" : ". " + important);

        getSharedPreferences("morning", MODE_PRIVATE).edit()
                .putString("weather", weather == null
                        ? "دریافت آب‌وهوا ناموفق بود." : weather.display)
                .putString("news", news.display)
                .putString("message", greeting)
                .apply();

        // Always marshal initialization handling to the main queue. This guarantees
        // the tts field has received the constructed instance before it is accessed.
        mainHandler.post(() -> initializeSpeech(speech, startId));
    }

    private void initializeSpeech(String speech, int startId) {
        if (isFinishingOrDestroyed()) return;
        try {
            tts = new TextToSpeech(getApplicationContext(),
                    status -> mainHandler.post(() -> speakWhenReady(status, speech, startId)));
        } catch (RuntimeException error) {
            stopSelf(startId);
        }
    }

    private boolean destroyed;
    private boolean isFinishingOrDestroyed() { return destroyed; }

    private void speakWhenReady(int status, String speech, int startId) {
        if (destroyed || tts == null) return;
        if (status != TextToSpeech.SUCCESS) {
            stopSelf(startId);
            return;
        }

        int language = tts.setLanguage(new Locale("fa", "IR"));
        if (language < TextToSpeech.LANG_AVAILABLE)
            language = tts.setLanguage(new Locale("fa"));
        if (language < TextToSpeech.LANG_AVAILABLE) {
            // Keep the text report available in the app rather than speaking it
            // with an unrelated language/voice.
            stopSelf(startId);
            return;
        }

        tts.setSpeechRate(0.94f);
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { }
            @Override public void onDone(String id) { stopSelf(startId); }
            @Override public void onError(String id) { stopSelf(startId); }
        });
        int result = tts.speak(speech, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID);
        if (result == TextToSpeech.ERROR) stopSelf(startId);
    }

    private String greeting() {
        String[] messages = {
                "صبح بخیر پدرام، روزت را با انرژی شروع کن.",
                "صبح بخیر پدرام، امیدوارم امروز پر از اتفاق‌های خوب باشد.",
                "پدرام عزیز، وقت یک روز تازه و پرانرژی است. روز خوبی داشته باشی.",
                "صبح به‌خیر، امروز هم می‌تواند شروع یک اتفاق عالی باشد."
        };
        int day = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR);
        return messages[day % messages.length];
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL, "گزارش صبحگاهی", NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE))
                    .createNotificationChannel(channel);
        }
    }

    @Override public void onDestroy() {
        destroyed = true;
        mainHandler.removeCallbacksAndMessages(null);
        if (tts != null) {
            try { tts.stop(); } catch (RuntimeException ignored) { }
            try { tts.shutdown(); } catch (RuntimeException ignored) { }
            tts = null;
        }
        if (worker != null) worker.shutdownNow();
        stopForeground(true);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
