package com.encoreflash;

import android.content.Context;
import android.content.SharedPreferences;

/** Every user choice, kept in one preferences file. */
final class Settings {
    static final String PREFS = "settings";
    static final String K_CALL = "on_call", K_SMS = "on_sms", K_SPEED = "speed", K_CALL_MAX = "call_max",
            K_SMS_COUNT = "sms_count", K_SILENT_ONLY = "silent_only", K_QUIET = "quiet", K_QUIET_FROM = "quiet_from",
            K_QUIET_TO = "quiet_to";

    static final int[] SPEEDS_MS = {500, 250, 120};
    static final String[] SPEED_NAMES = {"Chậm", "Vừa", "Nhanh"};
    static final int[] CALL_MAX_S = {15, 30, 60};
    static final int[] SMS_COUNTS = {1, 2, 3, 5};
    /** Quiet hours step by half an hour; the times are minutes after midnight. */
    static final int QUIET_STEP_MIN = 30;

    private Settings() { }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean call(Context c) {
        return prefs(c).getBoolean(K_CALL, true);
    }

    static boolean sms(Context c) {
        return prefs(c).getBoolean(K_SMS, true);
    }

    static int speedIndex(Context c) {
        return clamp(prefs(c).getInt(K_SPEED, 1), 0, SPEEDS_MS.length - 1);
    }

    static int speedMs(Context c) {
        return SPEEDS_MS[speedIndex(c)];
    }

    static int callMaxS(Context c) {
        int v = prefs(c).getInt(K_CALL_MAX, 60);
        for (int s : CALL_MAX_S) if (s == v) return v;
        return 60;
    }

    static int smsCount(Context c) {
        int v = prefs(c).getInt(K_SMS_COUNT, 2);
        for (int s : SMS_COUNTS) if (s == v) return v;
        return 2;
    }

    static boolean silentOnly(Context c) {
        return prefs(c).getBoolean(K_SILENT_ONLY, false);
    }

    static boolean quiet(Context c) {
        return prefs(c).getBoolean(K_QUIET, false);
    }

    static int quietFrom(Context c) {
        return clamp(prefs(c).getInt(K_QUIET_FROM, 22 * 60), 0, 24 * 60 - 1);
    }

    static int quietTo(Context c) {
        return clamp(prefs(c).getInt(K_QUIET_TO, 7 * 60), 0, 24 * 60 - 1);
    }

    static String time(int minutes) {
        return String.format(java.util.Locale.US, "%02d:%02d", minutes / 60, minutes % 60);
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
