package com.encoreflash;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** What happened, newest first, kept in preferences so what ran during a call can be read afterwards. */
final class Journal {
    static final String PREFS = "journal", KEY = "log";
    private static final int MAX_CHARS = 12000;

    private Journal() { }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static synchronized void add(Context c, String line) {
        SharedPreferences p = prefs(c);
        // Milliseconds, so the delay between a call or message and the first flash can be read off.
        String time = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(new Date());
        String all = time + "  " + line + "\n" + p.getString(KEY, "");
        if (all.length() > MAX_CHARS) all = all.substring(0, MAX_CHARS);
        p.edit().putString(KEY, all).apply();
    }

    static String text(Context c) {
        return prefs(c).getString(KEY, "");
    }

    static void clear(Context c) {
        prefs(c).edit().remove(KEY).apply();
    }
}
