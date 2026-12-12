package com.encoreflash;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.hardware.Camera;

import java.util.List;

/**
 * The camera flash as a torch, the Android 4.x way: open the camera, run a preview into an unseen texture (some
 * devices only light the LED while previewing), then switch the flash mode between torch and off. Used from one
 * thread only (FlashService's worker). Every step is written to the journal, since what the BB10 runtime does
 * here is the open question.
 */
final class Torch {
    private final Context context;
    private Camera camera;
    private Camera.Parameters params;
    private SurfaceTexture texture;
    private boolean lit;
    /** How long the last on or off took, in ms: it bounds how fast the LED can blink. */
    long lastSwitchMs;

    Torch(Context c) {
        context = c.getApplicationContext();
    }

    boolean isOpen() {
        return camera != null;
    }

    boolean open() {
        return open(false);
    }

    /**
     * Opens the back camera and starts the hidden preview. With lightNow the torch goes on straight after opening,
     * before the preview: a device that does not need the preview lights at the earliest moment, and one that does
     * lights as soon as the preview runs. False, with the reason in the journal, if it fails.
     */
    boolean open(boolean lightNow) {
        if (camera != null) return true;
        long t0 = System.currentTimeMillis();
        try {
            camera = Camera.open();
            if (camera == null) {
                Journal.add(context, "Camera.open() trả về null: máy không có camera sau");
                return false;
            }
            long opened = System.currentTimeMillis() - t0;
            params = camera.getParameters();
            if (lightNow) {
                try {
                    params.setFlashMode(Camera.Parameters.FLASH_MODE_TORCH);
                    camera.setParameters(params);
                    lit = true;
                } catch (Exception e) {
                    Journal.add(context, "Bật đèn trước preview bị từ chối, sẽ bật sau: " + e.getMessage());
                }
            }
            long litAt = System.currentTimeMillis() - t0;
            texture = new SurfaceTexture(0);
            camera.setPreviewTexture(texture);
            camera.startPreview();
            if (lightNow && !lit) {
                params.setFlashMode(Camera.Parameters.FLASH_MODE_TORCH);
                camera.setParameters(params);
                lit = true;
                litAt = System.currentTimeMillis() - t0;
            }
            List<String> modes = params.getSupportedFlashModes();
            Journal.add(context, "Mở camera " + opened + " ms" + (lightNow ? ", đèn sáng ở " + litAt + " ms" : "")
                    + ", preview xong " + (System.currentTimeMillis() - t0) + " ms. Chế độ đèn: "
                    + (modes == null ? "không có" : modes));
            return true;
        } catch (Exception e) {
            Journal.add(context, "LỖI mở camera: " + e);
            close();
            return false;
        }
    }

    /** Lights or darkens the LED. False if the camera refused the setting. */
    boolean set(boolean on) {
        if (camera == null && !open()) return false;
        long t0 = System.currentTimeMillis();
        try {
            params.setFlashMode(on ? Camera.Parameters.FLASH_MODE_TORCH : Camera.Parameters.FLASH_MODE_OFF);
            camera.setParameters(params);
            lit = on;
            lastSwitchMs = System.currentTimeMillis() - t0;
            return true;
        } catch (Exception e) {
            Journal.add(context, "LỖI " + (on ? "bật" : "tắt") + " đèn: " + e);
            return false;
        }
    }

    boolean isLit() {
        return lit;
    }

    void close() {
        if (camera != null) {
            try {
                if (lit) {
                    params.setFlashMode(Camera.Parameters.FLASH_MODE_OFF);
                    camera.setParameters(params);
                }
            } catch (Exception ignored) {
                // releasing below turns it off anyway
            }
            try {
                camera.stopPreview();
            } catch (Exception ignored) {
                // not previewing
            }
            camera.release();
            camera = null;
            params = null;
        }
        if (texture != null) {
            texture.release();
            texture = null;
        }
        lit = false;
    }
}
