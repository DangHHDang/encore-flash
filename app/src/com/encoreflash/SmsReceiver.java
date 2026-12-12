package com.encoreflash;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Android's "SMS received" broadcast: a few quick flashes, if turned on and allowed now. */
public final class SmsReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        Journal.add(c, "Tín hiệu SMS của Android");
        onMessage(c, "SMS");
    }

    /** Shared with HubWatcher, the other route to a new message. */
    static void onMessage(Context c, String why) {
        if (!Settings.sms(c)) return;
        String blocked = Rules.blocked(c);
        if (blocked != null) {
            Journal.add(c, "Không nháy: " + blocked);
            return;
        }
        CallReceiver.holdAwake(c);
        FlashService.pulse(c, why, false);
    }
}
