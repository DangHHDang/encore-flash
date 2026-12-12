package com.encoreflash;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;
import android.telephony.TelephonyManager;

/**
 * Starts blinking when the phone rings, if turned on and allowed now, and stops when the call is answered or ends.
 * With the screen off the system keeps the CPU up only while onReceive runs, so a wake lock is taken here and
 * handed to FlashService, which releases it once it holds its own.
 */
public final class CallReceiver extends BroadcastReceiver {
    private static PowerManager.WakeLock handoff;

    /** Held from the signal until FlashService takes over; times out by itself in case the service never starts. */
    static synchronized void holdAwake(Context c) {
        if (handoff == null) {
            handoff = ((PowerManager) c.getApplicationContext().getSystemService(Context.POWER_SERVICE))
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "encoreflash:signal");
            handoff.setReferenceCounted(false);
        }
        handoff.acquire(15_000);
    }

    static synchronized void releaseAwake() {
        if (handoff != null && handoff.isHeld()) handoff.release();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onReceive(Context c, Intent intent) {
        String state = intent.getStringExtra(TelephonyManager.EXTRA_STATE);
        boolean screenOn = ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isScreenOn();
        Journal.add(c, "Cuộc gọi: " + state + " (màn hình " + (screenOn ? "sáng" : "tắt") + ")");
        if (TelephonyManager.EXTRA_STATE_RINGING.equals(state)) {
            if (!Settings.call(c)) return;
            String blocked = Rules.blocked(c);
            if (blocked != null) {
                Journal.add(c, "Không nháy: " + blocked);
                return;
            }
            holdAwake(c);
            FlashService.blink(c, Settings.callMaxS(c) * 1000L, "cuộc gọi đến");
        } else {
            FlashService.stop(c, TelephonyManager.EXTRA_STATE_OFFHOOK.equals(state) ? "nghe máy" : "hết chuông");
        }
    }
}
