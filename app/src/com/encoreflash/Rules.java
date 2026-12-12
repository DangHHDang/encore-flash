package com.encoreflash;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.Calendar;

/** Whether the flash may go off now: quiet hours, and the "only when the phone makes no sound" choice. */
final class Rules {
    /** Published by BB10's notification service: sound::on or sound::off for the active profile. */
    private static final String NOTIFY_STATUS = "/pps/services/notify/status";

    private Rules() { }

    /** Null when the flash may go off, else the reason it should not, for the journal. */
    static String blocked(Context c) {
        if (Settings.quiet(c) && inQuietHours(c)) {
            return "giờ yên lặng " + Settings.time(Settings.quietFrom(c)) + "–" + Settings.time(Settings.quietTo(c));
        }
        if (Settings.silentOnly(c) && Boolean.TRUE.equals(phoneSounds())) return "máy đang để có chuông";
        return null;
    }

    static boolean inQuietHours(Context c) {
        Calendar now = Calendar.getInstance();
        int m = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        int from = Settings.quietFrom(c), to = Settings.quietTo(c);
        if (from == to) return false;
        // Over midnight (22:00–07:00) or within one day (13:00–14:00).
        return from < to ? m >= from && m < to : m >= from || m < to;
    }

    /**
     * True when BB10's active profile plays sounds, false when it is silent or vibrate only, null when unknown.
     * An Android app cannot see BB10 profiles through AudioManager, but it can read this PPS object.
     */
    static Boolean phoneSounds() {
        FileInputStream in = null;
        try {
            in = new FileInputStream(NOTIFY_STATUS);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            for (String line : out.toString("UTF-8").split("\n")) {
                if (line.startsWith("sound:")) return line.endsWith(":on");
            }
            return null;
        } catch (IOException | RuntimeException e) {
            return null;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignored) {
                    // read already done
                }
            }
        }
    }
}
