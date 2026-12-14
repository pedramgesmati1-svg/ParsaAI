package com.parsa.ai;

import android.telecom.Call;
import android.telecom.InCallService;
import android.telecom.CallAudioState;
import android.telecom.VideoProfile;
import android.os.Handler;
import android.os.Looper;
import android.content.SharedPreferences;
import android.content.Intent;
import android.os.Bundle;
import android.speech.SpeechRecognizer;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.content.Context;
import android.util.Log;
import org.json.JSONArray;
import org.json.JSONObject;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.OutputStream;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.HashSet;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ParsaInCallService extends InCallService implements RecognitionListener {
    private static final String TAG = "ParsaAI";
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService network = Executors.newSingleThreadExecutor();
    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private Call activeCall;
    private static volatile Call currentCall;
    private boolean speaking = false;
    private boolean sessionReady = false;
    private String apiKey = "";

    @Override public void onCallAdded(Call call) {
        super.onCallAdded(call);
        currentCall = call;
        String callerNumber = call.getDetails().getHandle() == null ? "" : call.getDetails().getHandle().getSchemeSpecificPart();
        try { Intent screen = new Intent(this, InCallActivity.class); screen.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP); screen.putExtra("caller", callerNumber); startActivity(screen); } catch (Exception e) { Log.e(TAG, "Cannot open call screen", e); }
        if (call.getDetails().getState() != Call.STATE_RINGING) return;
        SharedPreferences p = getSharedPreferences("parsa", MODE_PRIVATE);
        if (!p.getBoolean("enabled", false)) return;
        String incoming = call.getDetails().getHandle() == null ? "" : call.getDetails().getHandle().getSchemeSpecificPart();
        Set<String> allowed = p.getStringSet("allowed", new HashSet<>());
        boolean match = false;
        for (String n : allowed) {
            String a = digits(incoming), b = digits(n);
            if (!a.isEmpty() && !b.isEmpty() && (a.endsWith(b) || b.endsWith(a))) { match = true; break; }
        }
        if (!match) return;
        apiKey = p.getString("api_key", "");
        activeCall = call;
        call.registerCallback(new Call.Callback() {
            @Override public void onStateChanged(Call c, int state) {
                if (state == Call.STATE_DISCONNECTED) stopConversation();
            }
        });
        call.answer(VideoProfile.STATE_AUDIO_ONLY);
        main.postDelayed(() -> {
            if (activeCall != call) return;
            try { setAudioRoute(CallAudioState.ROUTE_SPEAKER); } catch (Exception e) { Log.e(TAG, "speaker route", e); }
            startConversation();
        }, 1800);
    }

    public static void answerCurrentCall() { Call c = currentCall; if (c != null && c.getState() == Call.STATE_RINGING) c.answer(VideoProfile.STATE_AUDIO_ONLY); }
    public static void disconnectCurrentCall() { Call c = currentCall; if (c != null) c.disconnect(); }
    private String digits(String s) { return s == null ? "" : s.replaceAll("[^0-9]", ""); }

    private void startConversation() {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            speak("سلام. برای فعال شدن دستیار هوشمند، لطفاً کلید اتصال هوش مصنوعی را در برنامه تنظیم کنید.");
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            speak("سرویس تشخیص گفتار روی این گوشی در دسترس نیست.");
            return;
        }
        recognizer = SpeechRecognizer.createSpeechRecognizer(this);
        recognizer.setRecognitionListener(this);
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(new Locale("fa", "IR"));
                tts.setSpeechRate(0.96f);
                sessionReady = true;
                listenAgain();
            } else speak("سامانه گفتار گوشی آماده نشد.");
        });
    }

    private void listenAgain() {
        if (activeCall == null || !sessionReady || speaking || recognizer == null) return;
        try {
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR");
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fa-IR");
            i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
            i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
            recognizer.startListening(i);
        } catch (Exception e) {
            main.postDelayed(this::listenAgain, 1500);
        }
    }

    @Override public void onResults(Bundle results) {
        if (activeCall == null) return;
        java.util.ArrayList<String> values = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (values == null || values.isEmpty()) { main.postDelayed(this::listenAgain, 700); return; }
        String text = values.get(0).trim();
        if (text.isEmpty()) { listenAgain(); return; }
        askAI(text);
    }

    private void askAI(String userText) {
        network.execute(() -> {
            HttpURLConnection c = null;
            try {
                URL url = new URL("https://api.openai.com/v1/chat/completions");
                c = (HttpURLConnection) url.openConnection();
                c.setRequestMethod("POST");
                c.setConnectTimeout(15000);
                c.setReadTimeout(25000);
                c.setDoOutput(true);
                c.setRequestProperty("Authorization", "Bearer " + apiKey);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                JSONObject body = new JSONObject();
                body.put("model", "gpt-4o-mini");
                JSONArray messages = new JSONArray();
                messages.put(new JSONObject().put("role", "system").put("content", "تو پارسا، دستیار تلفنی فارسی‌زبان هستی. کوتاه، طبیعی، مؤدب و محاوره‌ای جواب بده. پاسخ را برای شنیده‌شدن در تماس تلفنی بنویس. اگر چیزی را نمی‌دانی صادقانه بگو."));
                messages.put(new JSONObject().put("role", "user").put("content", userText));
                body.put("messages", messages);
                body.put("temperature", 0.6);
                byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream out = c.getOutputStream()) { out.write(data); }
                InputStream in = c.getResponseCode() >= 400 ? c.getErrorStream() : c.getInputStream();
                String response = readAll(in);
                JSONObject json = new JSONObject(response);
                String answer = json.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim();
                main.post(() -> speak(answer));
            } catch (Exception e) {
                Log.e(TAG, "AI request failed", e);
                main.post(() -> { speak("ببخشید، ارتباط با هوش مصنوعی برقرار نشد."); });
            } finally { if (c != null) c.disconnect(); }
        });
    }

    private String readAll(InputStream in) throws Exception {
        if (in == null) return "";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] b = new byte[4096]; int n;
        while ((n = in.read(b)) != -1) out.write(b, 0, n);
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private void speak(String text) {
        if (activeCall == null) return;
        if (tts == null) {
            tts = new TextToSpeech(this, status -> {
                if (status == TextToSpeech.SUCCESS) {
                    tts.setLanguage(new Locale("fa", "IR"));
                    speak(text);
                }
            });
            return;
        }
        speaking = true;
        String id = "parsa_" + System.currentTimeMillis();
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String utteranceId) {}
            @Override public void onDone(String utteranceId) { main.postDelayed(() -> { speaking = false; listenAgain(); }, 350); }
            @Override public void onError(String utteranceId) { main.postDelayed(() -> { speaking = false; listenAgain(); }, 700); }
        });
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id);
    }

    @Override public void onCallRemoved(Call call) {
        if (call == activeCall) stopConversation();
        if (call == currentCall) currentCall = null;
        super.onCallRemoved(call);
    }

    private void stopConversation() {
        activeCall = null;
        sessionReady = false;
        speaking = false;
        if (recognizer != null) { try { recognizer.cancel(); recognizer.destroy(); } catch (Exception ignored) {} recognizer = null; }
        if (tts != null) { try { tts.stop(); tts.shutdown(); } catch (Exception ignored) {} tts = null; }
    }

    @Override public void onReadyForSpeech(Bundle p) {}
    @Override public void onBeginningOfSpeech() {}
    @Override public void onRmsChanged(float rms) {}
    @Override public void onBufferReceived(byte[] b) {}
    @Override public void onEndOfSpeech() {}
    @Override public void onError(int error) { if (activeCall != null) main.postDelayed(this::listenAgain, 900); }
    @Override public void onPartialResults(Bundle p) {}
    @Override public void onEvent(int type, Bundle p) {}
    @Override public void onDestroy() { stopConversation(); network.shutdownNow(); super.onDestroy(); }
}