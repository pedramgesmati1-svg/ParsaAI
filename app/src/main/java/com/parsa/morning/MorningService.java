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
    public static final String ACTION_STATUS = "com.parsa.morning.STATUS";
    public static final String EXTRA_STATUS = "status";
    private static final String CHANNEL = "parsa_morning_report";
    private static final int NOTIFICATION_ID = 6101;
    private static final String UTTERANCE_ID = "parsa_morning_done";
    private static final String OFFLINE_TTS_ENGINE = "com.oncillaai.tinyava";

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private TextToSpeech tts;
    private ExecutorService worker;
    private boolean started = false;
    private boolean destroyed = false;
    private int currentStartId;

    @Override public void onCreate() {
        super.onCreate();
        createChannel();
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        startForeground(NOTIFICATION_ID, builder.setContentTitle("Parsa Morning")
                .setContentText("گزارش صبحگاهی در حال آماده‌سازی است")
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setOngoing(true).build());
        worker = Executors.newSingleThreadExecutor();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        currentStartId = startId;
        AlarmScheduler.scheduleNext(this);
        if (!started) {
            started = true;
            publish("در حال دریافت آب‌وهوا و خبرهای روز...");
            worker.execute(() -> prepareReport(startId));
        } else {
            publish("گزارش در حال آماده‌سازی است؛ کمی صبر کن.");
        }
        return START_NOT_STICKY;
    }

    private void prepareReport(int startId) {
        WeatherClient.Forecast weather = null;
        String weatherError = "";
        try { weather = WeatherClient.load(); }
        catch (Exception e) { weatherError = "دریافت آب‌وهوا ناموفق بود: " + safeMessage(e); }

        NewsClient.News news = NewsClient.load();
        if (news == null) news = new NewsClient.News();

        String greeting = greeting();
        String weatherSpeech = weather == null ? "اطلاعات آب‌وهوا در دسترس نیست." : weather.speech;
        String important = news.urgent == null ? "" : news.urgent;
        String speech = greeting + ". " + weatherSpeech
                + (important.isEmpty() ? "" : ". " + important);

        getSharedPreferences("morning", MODE_PRIVATE).edit()
                .putString("weather", weather == null ? weatherError : weather.display)
                .putString("news", news.display)
                .putString("message", greeting).apply();

        mainHandler.post(() -> {
            if (destroyed) return;
            publish("اطلاعات دریافت شد؛ در حال آماده‌سازی صدای فارسی...");
            initializeSpeech(speech, startId);
        });
    }

    private String safeMessage(Exception e) {
        String m = e.getMessage();
        return m == null ? e.getClass().getSimpleName() : m;
    }

    private void initializeSpeech(String speech, int startId) {
        if (destroyed) return;
        try {
            getPackageManager().getPackageInfo(OFFLINE_TTS_ENGINE, 0);
            tts = new TextToSpeech(getApplicationContext(),
                    status -> mainHandler.post(() -> speakWhenReady(status, speech, startId)),
                    OFFLINE_TTS_ENGINE);
        } catch (RuntimeException error) {
            publish("موتور صدای آفلاین آوا نصب نیست یا اجرا نمی‌شود. از داخل برنامه دکمه «نصب موتور صدای زنانه آفلاین» را بزن. جزئیات: " + safeMessage(error));
            stopSelf(startId);
        }
    }

    private void speakWhenReady(int status, String speech, int startId) {
        if (destroyed || tts == null) return;
        if (status != TextToSpeech.SUCCESS) {
            publish("موتور تبدیل متن به گفتار گوشی راه‌اندازی نشد. موتور گفتار را در تنظیمات بررسی کن.");
            stopSelf(startId);
            return;
        }

        Locale fa = new Locale("fa", "IR");
        int availability = tts.isLanguageAvailable(fa);
        int language = availability >= TextToSpeech.LANG_AVAILABLE ? tts.setLanguage(fa) : availability;
        if (language < TextToSpeech.LANG_AVAILABLE) {
            publish("صدای فارسی روی موتور گفتار گوشی نصب یا پشتیبانی نمی‌شود. دکمه «تنظیم صدای فارسی» را بزن و داده فارسی را نصب کن.");
            stopSelf(startId);
            return;
        }

        String selectedVoice = getSharedPreferences("morning", MODE_PRIVATE).getString("voice", "mana");
        String desiredVoice = selectedVoice.equals("parisa") ? "fa-IR-parisa-local" : "fa-IR-mana-local";
        if (Build.VERSION.SDK_INT >= 21 && tts.getVoices() != null) {
            for (android.speech.tts.Voice voice : tts.getVoices()) {
                if (desiredVoice.equals(voice.getName())) {
                    int voiceResult = tts.setVoice(voice);
                    if (voiceResult == TextToSpeech.ERROR) publish("صدای انتخاب‌شده در موتور آوا قابل فعال‌سازی نبود؛ صدای پیش‌فرض استفاده می‌شود.");
                    break;
                }
            }
        }
        tts.setSpeechRate(0.94f);
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { mainHandler.post(() -> publish("🔊 در حال پخش گزارش صوتی فارسی...")); }
            @Override public void onDone(String id) { mainHandler.post(() -> { publish("گزارش صبحگاهی با موفقیت پخش شد."); stopSelf(startId); }); }
            @Override public void onError(String id) { mainHandler.post(() -> { publish("پخش صدا با خطا متوقف شد. صدای رسانه و موتور گفتار را بررسی کن."); stopSelf(startId); }); }
            @Override public void onError(String id, int errorCode) { onError(id); }
        });
        int result = tts.speak(speech, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID);
        if (result == TextToSpeech.ERROR) {
            publish("موتور گفتار نتوانست پخش صدا را شروع کند.");
            stopSelf(startId);
        }
    }

    private void publish(String message) {
        Intent update = new Intent(ACTION_STATUS);
        update.setPackage(getPackageName());
        update.putExtra(EXTRA_STATUS, message);
        sendBroadcast(update);
        NotificationManager nm = (NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        nm.notify(NOTIFICATION_ID, b.setContentTitle("Parsa Morning").setContentText(message)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setOngoing(true).build());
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
            NotificationChannel channel = new NotificationChannel(CHANNEL, "گزارش صبحگاهی", NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(channel);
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