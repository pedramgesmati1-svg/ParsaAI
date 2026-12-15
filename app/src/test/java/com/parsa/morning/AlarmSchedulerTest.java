package com.parsa.morning;

import static org.junit.Assert.assertEquals;
import java.util.Calendar;
import java.util.TimeZone;
import org.junit.Test;

public class AlarmSchedulerTest {
    @Test public void selectedTimeTodayIsUsedWhenStillInFuture() {
        Calendar now = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        now.clear();
        now.set(2026, Calendar.DECEMBER, 15, 5, 30, 0);
        Calendar expected = (Calendar) now.clone();
        expected.set(Calendar.HOUR_OF_DAY, 6);
        expected.set(Calendar.MINUTE, 15);
        long actual = AlarmScheduler.nextTriggerMillis(now, 6, 15);
        assertEquals(expected.getTimeInMillis(), actual);
    }

    @Test public void selectedTimeMovesToTomorrowWhenItHasPassed() {
        Calendar now = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        now.clear();
        now.set(2026, Calendar.DECEMBER, 15, 6, 15, 0);
        Calendar expected = (Calendar) now.clone();
        expected.add(Calendar.DAY_OF_YEAR, 1);
        long actual = AlarmScheduler.nextTriggerMillis(now, 6, 15);
        assertEquals(expected.getTimeInMillis(), actual);
    }
}
