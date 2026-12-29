package com.perday.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

/** Daily reminder, plus a widget refresh just after midnight. */
public class Reminder extends BroadcastReceiver {
    private static final String REMIND = "com.perday.app.REMIND", NEW_DAY = "com.perday.app.NEW_DAY";

    static void schedule(Context c) {
        Store s = new Store(c);
        AlarmManager alarms = c.getSystemService(AlarmManager.class);

        PendingIntent remind = pending(c, REMIND, 1);
        alarms.cancel(remind);
        if (s.get("local.reminder.on", 0) == 1) {
            int minutes = s.get("local.reminder.minutes", 19 * 60);
            LocalDateTime next = LocalDate.now().atTime(LocalTime.of(minutes / 60, minutes % 60));
            if (!next.isAfter(LocalDateTime.now())) next = next.plusDays(1);
            // Inexact on purpose: no special permission and kind to the battery.
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis(next), remind);
        }
        alarms.set(AlarmManager.RTC, millis(LocalDate.now().plusDays(1).atTime(0, 1)), pending(c, NEW_DAY, 2));
    }

    private static long millis(LocalDateTime t) {
        return t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private static PendingIntent pending(Context c, String action, int code) {
        return PendingIntent.getBroadcast(c, code, new Intent(c, Reminder.class).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Also receives boot, app update, time and time-zone changes, which reschedule. */
    @Override public void onReceive(Context c, Intent i) {
        if (REMIND.equals(i.getAction())) notify(c);
        PerDayWidget.refresh(c);
        schedule(c);
    }

    private static void notify(Context c) {
        Store s = new Store(c);
        if (s.get("local.reminder.on", 0) != 1 || s.get("local.reminded", 0) == Store.today()) return;
        NotificationManager n = c.getSystemService(NotificationManager.class);
        n.createNotificationChannel(new NotificationChannel("daily", "Daily reminder",
                NotificationManager.IMPORTANCE_DEFAULT));
        String message = s.string("reminder_message",
                "Your daily learning is ready! Open Per Day and keep making progress.");
        PendingIntent open = PendingIntent.getActivity(c, 3, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        n.notify(1, new Notification.Builder(c, "daily")
                .setSmallIcon(R.drawable.ic_notify)
                .setContentTitle("Per Day")
                .setContentText(message)
                .setStyle(new Notification.BigTextStyle().bigText(message))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build());
        s.put("local.reminded", Store.today());
    }
}
