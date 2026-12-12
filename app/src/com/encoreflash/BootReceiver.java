package com.encoreflash;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Starts watching the Hub again after the phone restarts, if message flashes are on. */
public final class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        HubWatcher.sync(c);
    }
}
