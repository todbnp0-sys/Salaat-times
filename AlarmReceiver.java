package pk.bannu.namaz;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;

public class AlarmReceiver extends BroadcastReceiver {
    static final String CHANNEL = "namaz_alarm";

    static void createChannel(Context c) {
        NotificationChannel ch = new NotificationChannel(CHANNEL, "نماز الارم", NotificationManager.IMPORTANCE_HIGH);
        ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
        ch.enableVibration(true);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        c.getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        String title = intent.getStringExtra("title");
        long at = intent.getLongExtra("at", 0);
        // Bohat purana alarm (maslan phone band tha) na bajayen.
        if (title != null && System.currentTimeMillis() - at < 10 * 60000L) {
            createChannel(c);
            PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                    PendingIntent.FLAG_IMMUTABLE);
            Notification n = new Notification.Builder(c, CHANNEL)
                    .setSmallIcon(R.drawable.icon)
                    .setContentTitle(title)
                    .setContentText(intent.getStringExtra("text"))
                    .setCategory(Notification.CATEGORY_ALARM)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .setTimeoutAfter(5 * 60000L)
                    .build();
            n.flags |= Notification.FLAG_INSISTENT; // band karne tak awaaz dohrata hai
            c.getSystemService(NotificationManager.class).notify((int) (at / 60000L), n);
        }
        Schedule.scheduleNext(c);
    }
}
