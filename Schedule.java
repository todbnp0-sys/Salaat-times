package pk.bannu.namaz;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** times.csv se agla alarm nikalta aur set karta hai. */
final class Schedule {
    // csv: month,day,sehri,fajr,sunrise,ishraq,zuhr,asrShafi,asrHanafi,maghrib,isha
    static final int FAJR = 3, RISE = 4, ZUHR = 6, ASR_S = 7, ASR_H = 8, MAGHRIB = 9, ISHA = 10;

    static final class Event {
        long at; String title; String text;
        Event(long at, String title, String text) { this.at = at; this.title = title; this.text = text; }
    }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("s", Context.MODE_PRIVATE); }

    static String csv(Context c) {
        StringBuilder b = new StringBuilder();
        try (InputStream in = c.getAssets().open("times.csv");
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) b.append(line).append('\n');
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return b.toString();
    }

    private static long at(Calendar day, String hm, int plusMinutes) {
        String[] p = hm.split(":");
        Calendar c = (Calendar) day.clone();
        c.set(Calendar.HOUR_OF_DAY, Integer.parseInt(p[0]));
        c.set(Calendar.MINUTE, Integer.parseInt(p[1]));
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.MINUTE, plusMinutes);
        return c.getTimeInMillis();
    }

    private static String[] row(String[] rows, Calendar d) {
        String key = (d.get(Calendar.MONTH) + 1) + "," + d.get(Calendar.DAY_OF_MONTH) + ",";
        for (String r : rows) if (r.startsWith(key)) return r.split(",");
        return null;
    }

    static List<Event> events(Context c, Calendar day) {
        SharedPreferences p = prefs(c);
        List<Event> list = new ArrayList<>();
        String[] rows = csv(c).split("\n");
        String[] t = row(rows, day);
        Calendar next = (Calendar) day.clone();
        next.add(Calendar.DAY_OF_MONTH, 1);
        String[] n = row(rows, next);
        if (t == null || n == null) return list;

        int warn = p.getInt("warn", 15);
        boolean friday = day.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY;
        int asr = p.getBoolean("hanafi", true) ? ASR_H : ASR_S;
        String jumma = p.getString("jumma", "13:30");

        String[] names = {"فجر", friday ? "جمعہ" : "ظہر", "عصر", "مغرب", "عشاء"};
        String[] keys = {"fajr", "zuhr", "asr", "maghrib", "isha"};
        long[] start = {at(day, t[FAJR], 0), at(day, friday ? jumma : t[ZUHR], 0), at(day, t[asr], 0),
                at(day, t[MAGHRIB], 0), at(day, t[ISHA], 0)};
        long[] end = {at(day, t[RISE], 0), at(day, t[asr], 0), at(day, t[MAGHRIB], 0),
                at(day, t[ISHA], 0), at(next, n[FAJR], 0)};

        for (int i = 0; i < 5; i++) {
            if (!p.getBoolean(keys[i], true)) continue;
            list.add(new Event(start[i], names[i] + " کا وقت", "نماز ادا کیجیے"));
            if (warn > 0) list.add(new Event(end[i] - warn * 60000L, names[i] + " قضا ہونے والی ہے",
                    "وقت ختم ہونے میں " + warn + " منٹ باقی ہیں"));
        }
        if (friday && p.getBoolean("zuhr", true)) {
            list.add(new Event(at(day, jumma, -30), "جمعہ کی تیاری", "جمعہ میں 30 منٹ باقی ہیں"));
        }
        return list;
    }

    static void scheduleNext(Context c) {
        long now = System.currentTimeMillis();
        Event best = null;
        // Kal raat ki isha ka waqt aaj fajr par khatam hota hai, is liye -1 se shuru.
        for (int offset = -1; offset <= 8; offset++) {
            Calendar d = Calendar.getInstance();
            d.set(Calendar.HOUR_OF_DAY, 12);
            d.add(Calendar.DAY_OF_MONTH, offset);
            for (Event e : events(c, d)) {
                if (e.at > now + 1000 && (best == null || e.at < best.at)) best = e;
            }
        }
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        Intent i = new Intent(c, AlarmReceiver.class);
        if (best != null) i.putExtra("title", best.title).putExtra("text", best.text).putExtra("at", best.at);
        PendingIntent pi = PendingIntent.getBroadcast(c, 1, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
        if (best == null) return;
        PendingIntent show = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(best.at, show), pi);
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, best.at, pi);
        }
    }
}
