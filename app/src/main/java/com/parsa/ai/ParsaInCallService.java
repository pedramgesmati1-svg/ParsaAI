package com.parsa.ai;

import android.telecom.Call;
import android.telecom.InCallService;
import android.telecom.CallAudioState;
import android.telecom.VideoProfile;
import android.os.Handler;
import android.os.Looper;
import android.content.SharedPreferences;
import java.util.Set;
import java.util.HashSet;

public class ParsaInCallService extends InCallService {
    @Override public void onCallAdded(Call call) {
        super.onCallAdded(call);
        if (call.getDetails().getState() != Call.STATE_RINGING) return;
        SharedPreferences p = getSharedPreferences("parsa", MODE_PRIVATE);
        if (!p.getBoolean("enabled", false)) return;
        String incoming = call.getDetails().getHandle() == null ? "" : call.getDetails().getHandle().getSchemeSpecificPart();
        Set<String> allowed = p.getStringSet("allowed", new HashSet<>());
        boolean match = false;
        for (String n : allowed) if (incoming.endsWith(n) || n.endsWith(incoming)) { match = true; break; }
        if (!match) return;
        call.answer(VideoProfile.STATE_AUDIO_ONLY);
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            try { setAudioRoute(CallAudioState.ROUTE_SPEAKER); } catch (Exception ignored) {}
        }, 1200);
    }
}
