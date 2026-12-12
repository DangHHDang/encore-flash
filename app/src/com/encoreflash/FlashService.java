package com.encoreflash;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;

/**
 * Runs the torch on its own thread: blinking for a call, or a few quick flashes for a message. Started by the
 * receivers and the test buttons; stops on demand, when done, or at the first failed switch.
 */
public final class FlashService extends Service {
    private static final String A_BLINK = "blink", A_PULSE = "pulse", A_STOP = "stop";
    /** One message flash: on, then off before the next. */
    private static final long PULSE_ON_MS = 120, PULSE_OFF_MS = 150;
    /** The SMS broadcast and the Hub watcher may both report one message: only the first flashes. */
    private static final long PULSE_DEDUPE_MS = 5000;
    /** Tries to open the camera this many times, OPEN_RETRY_MS apart: just after the phone wakes it may refuse. */
    private static final int OPEN_TRIES = 12;
    private static final long OPEN_RETRY_MS = 250;

    private static long lastPulseAt = -PULSE_DEDUPE_MS;

    private HandlerThread thread;
    private Handler worker;
    private Torch torch;
    private PowerManager.WakeLock wake;
    /** True while blinking for a call, so a message does not cut it short. Worker thread only. */
    private boolean blinking;
    private long until;
    private int period;
    /** When the signal arrived (elapsedRealtime), to log how long the first flash took. */
    private long signalAt;

    static void blink(Context c, long ms, String why) {
        c.startService(new Intent(c, FlashService.class).setAction(A_BLINK).putExtra("ms", ms).putExtra("why", why)
                .putExtra("at", SystemClock.elapsedRealtime()));
    }

    /**
     * The message flashes, unless another report of the same message came in the last few seconds. A test from
     * the app (force) always runs.
     */
    static void pulse(Context c, String why, boolean force) {
        synchronized (FlashService.class) {
            long now = SystemClock.elapsedRealtime();
            if (!force && now - lastPulseAt < PULSE_DEDUPE_MS) {
                Journal.add(c, "Bỏ qua (" + why + "): vừa nháy cho tin này");
                CallReceiver.releaseAwake();
                return;
            }
            lastPulseAt = now;
        }
        c.startService(new Intent(c, FlashService.class).setAction(A_PULSE).putExtra("why", why)
                .putExtra("at", SystemClock.elapsedRealtime()));
    }

    static void stop(Context c, String why) {
        c.startService(new Intent(c, FlashService.class).setAction(A_STOP).putExtra("why", why));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        thread = new HandlerThread("flash");
        thread.start();
        worker = new Handler(thread.getLooper());
        torch = new Torch(this);
        wake = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,
                "encoreflash:flash");
        wake.setReferenceCounted(false);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String a = intent == null ? A_STOP : intent.getAction();
        final String why = intent == null ? "hệ thống" : intent.getStringExtra("why");
        final long at = intent == null ? 0 : intent.getLongExtra("at", 0);
        if (A_BLINK.equals(a)) {
            final long ms = intent.getLongExtra("ms", 10_000);
            holdCpu(ms + 10_000);
            worker.removeCallbacksAndMessages(null);
            Journal.add(this, "Nháy (" + why + "), tối đa " + ms / 1000 + " giây, chu kỳ " + Settings.speedMs(this)
                    + " ms");
            worker.post(() -> {
                signalAt = at;
                whenOpen(() -> startBlink(ms), 1);
            });
        } else if (A_PULSE.equals(a)) {
            holdCpu(10_000);
            worker.post(() -> {
                if (blinking) {
                    Journal.add(this, "Bỏ qua (" + why + "): đang nháy cho cuộc gọi");
                    return;
                }
                final int count = Settings.smsCount(this);
                Journal.add(this, "Nháy " + count + " lần (" + why + ")");
                signalAt = at;
                whenOpen(() -> flash(count), 1);
            });
        } else {
            worker.removeCallbacksAndMessages(null);
            worker.post(() -> finish(why));
        }
        return START_NOT_STICKY;
    }

    /** Keeps the CPU up for ms; the lock the receiver took to get here can go now. */
    private void holdCpu(long ms) {
        wake.acquire(ms);
        CallReceiver.releaseAwake();
    }

    /** Runs then once the camera is open (which lights the LED), retrying a few times first. */
    private void whenOpen(final Runnable then, final int attempt) {
        if (torch.open(true)) {
            if (attempt > 1) Journal.add(this, "Mở được camera ở lần thứ " + attempt);
            if (signalAt > 0 && torch.isLit()) {
                Journal.add(this, "Đèn sáng sau " + (SystemClock.elapsedRealtime() - signalAt) + " ms");
                signalAt = 0;
            }
            then.run();
        } else if (attempt < OPEN_TRIES) {
            worker.postDelayed(() -> whenOpen(then, attempt + 1), OPEN_RETRY_MS);
        } else {
            finish("không mở được camera");
        }
    }

    private void startBlink(long ms) {
        blinking = true;
        until = System.currentTimeMillis() + ms;
        period = Settings.speedMs(this);
        // Opening already lit the LED: keep it on for one period before the first switch.
        if (torch.isLit()) worker.postDelayed(step, period);
        else worker.post(step);
    }

    private final Runnable step = new Runnable() {
        @Override
        public void run() {
            if (System.currentTimeMillis() >= until) {
                finish("hết thời gian");
                return;
            }
            if (!torch.set(!torch.isLit())) {
                finish("bật/tắt đèn bị lỗi");
                return;
            }
            worker.postDelayed(this, Math.max(10, period - torch.lastSwitchMs));
        }
    };

    /** count flashes: on, off, on, off… each step scheduled after the last, so slow switches do not merge them. */
    private void flash(final int count) {
        if (!torch.isLit() && !torch.set(true)) {
            finish("bật đèn bị lỗi");
            return;
        }
        worker.postDelayed(() -> {
            torch.set(false);
            if (count <= 1) {
                finish("đã nháy");
                return;
            }
            worker.postDelayed(() -> {
                if (torch.set(true)) flash(count - 1);
                else finish("bật đèn bị lỗi");
            }, PULSE_OFF_MS);
        }, PULSE_ON_MS);
    }

    private void finish(String why) {
        worker.removeCallbacks(step);
        torch.close();
        blinking = false;
        if (wake.isHeld()) wake.release();
        Journal.add(this, "Dừng (" + why + ")");
        stopSelf();
    }

    @Override
    public void onDestroy() {
        worker.removeCallbacksAndMessages(null);
        // A lambda, not torch::close: a bound method reference makes javac call Objects.requireNonNull,
        // which Android 4.3 lacks.
        worker.post(() -> torch.close());
        thread.quitSafely();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
