package pk.bannu.namaz;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import org.json.JSONException;
import org.json.JSONObject;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        AlarmReceiver.createChannel(this);
        WebView web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.addJavascriptInterface(new Bridge(), "Android");
        web.loadUrl("file:///android_asset/index.html");
        setContentView(web);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        Schedule.scheduleNext(this);
    }

    private class Bridge {
        @JavascriptInterface
        public String csv() {
            return Schedule.csv(MainActivity.this);
        }

        @JavascriptInterface
        public String settings() {
            return new JSONObject(Schedule.prefs(MainActivity.this).getAll()).toString();
        }

        @JavascriptInterface
        public void save(String json) throws JSONException {
            JSONObject o = new JSONObject(json);
            android.content.SharedPreferences.Editor e = Schedule.prefs(MainActivity.this).edit();
            e.putString("jumma", o.getString("jumma"));
            e.putInt("warn", o.getInt("warn"));
            for (String k : new String[]{"hanafi", "fajr", "zuhr", "asr", "maghrib", "isha"}) {
                e.putBoolean(k, o.getBoolean(k));
            }
            e.commit();
            Schedule.scheduleNext(MainActivity.this);
        }

        @JavascriptInterface
        public void sound() {
            startActivity(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())
                    .putExtra(Settings.EXTRA_CHANNEL_ID, AlarmReceiver.CHANNEL));
        }
    }
}
