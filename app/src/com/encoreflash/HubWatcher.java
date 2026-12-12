package com.encoreflash;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.FileInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Watches the BB10 Hub's unread counts (/pps/services/pim/notifybar, readable by Android apps) and pulses the flash
 * when a text-message account's count goes up. A second route to new SMS, in case the runtime sends Android no
 * SMS broadcast. The read blocks until the object changes, so the thread costs nothing while waiting.
 */
public final class HubWatcher extends Service {
    private static final String NOTIFYBAR = "/pps/services/pim/notifybar";

    private volatile boolean running;
    private volatile FileInputStream stream;
    private final Map<String, Integer> last = new HashMap<>();

    static void sync(Context c) {
        Intent i = new Intent(c, HubWatcher.class);
        if (Settings.sms(c)) c.startService(i);
        else c.stopService(i);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!running) {
            running = true;
            new Thread(this::watch, "hub-watch").start();
        }
        return START_STICKY;
    }

    private void watch() {
        Journal.add(this, "Bắt đầu theo dõi số tin chưa đọc trong Hub");
        boolean first = true;
        while (running) {
            try {
                stream = new FileInputStream(NOTIFYBAR + "?wait");
                byte[] buf = new byte[8192];
                int n;
                while (running && (n = stream.read(buf)) > 0) {
                    check(new String(buf, 0, n, "UTF-8"), first);
                    first = false;
                }
            } catch (IOException e) {
                if (!running) break;
                Journal.add(this, "LỖI đọc Hub: " + e.getMessage());
                try {
                    Thread.sleep(30_000);
                } catch (InterruptedException ie) {
                    break;
                }
            } finally {
                close();
            }
        }
    }

    /** Compares each account's unread count with the last one seen; the first read only sets the baseline. */
    private void check(String text, boolean baseline) {
        String json = null;
        for (String line : text.split("\n")) {
            int at = line.indexOf("dat:json:");
            if (at >= 0) json = line.substring(at + 9);
        }
        if (json == null) return;
        try {
            JSONArray a = new JSONArray(json);
            boolean newText = false;
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                String type = o.optString("type"), name = o.optString("accountName");
                String key = o.optString("accountId") + "|" + type;
                int unread = o.optInt("unreadCount", 0);
                Integer before = last.put(key, unread);
                if (!baseline && before != null && unread > before && isText(type, name)) newText = true;
            }
            if (newText) SmsReceiver.onMessage(this, "tin nhắn mới trong Hub");
        } catch (Exception e) {
            Journal.add(this, "LỖI đọc số tin Hub: " + e.getMessage());
        }
    }

    /** Text messages, by the account's type or name; the journal shows the real names if this misses. */
    private static boolean isText(String type, String name) {
        String s = (type + " " + name).toLowerCase(Locale.ROOT);
        return s.contains("text") || s.contains("sms") || s.contains("tin nhắn") || s.contains("message");
    }

    private void close() {
        FileInputStream s = stream;
        stream = null;
        if (s == null) return;
        try {
            s.close();
        } catch (IOException ignored) {
            // already closed
        }
    }

    @Override
    public void onDestroy() {
        running = false;
        close();
        Journal.add(this, "Ngừng theo dõi Hub");
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
