package com.parsa.morning;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import java.util.Calendar;

public final class AlarmScheduler {
    private AlarmScheduler() {}

    static long nextTriggerMillis(Calendar now, int hour, int minute) {
        Calendar next = (Calendar) now.clone();
        next.set(Calendar.HOUR_OF_DAY, hour);
        next.set(Calendar.MINUTE, minute);
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        if (!next.after(now)) next.add(Calendar.DAY_OF_YEAR, 1);
        return next.getTimeInMillis();
    }

    public static void scheduleNext(Context context) {
        android.content.SharedPreferences prefs =
                context.getSharedPreferences("morning", Context.MODE_PRIVATE);
        int hour = prefs.getInt("run_hour", 6);
        int minute = prefs.getInt("run_minute", 0);

        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(context, MorningAlarmReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(context, 6100, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        long triggerAt = nextTriggerMillis(Calendar.getInstance(), hour, minute);
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
            } else if (Build.VERSION.SDK_INT >= 23) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pi);
            }
        } catch (SecurityException deniedOrRevoked) {
            if (Build.VERSION.SDK_INT >= 23)
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
            else
                am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi);
        }
    }
}
