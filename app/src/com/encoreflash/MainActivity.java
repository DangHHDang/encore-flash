package com.encoreflash;

import android.app.Activity;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Settings: calls, messages, when to flash, quiet hours. Every change applies at once. */
public final class MainActivity extends Activity {
    private static final int BG = 0xFF0E1014, SURFACE = 0xFF171A20, SURFACE2 = 0xFF22262E, PRESSED = 0xFF2B303A;
    private static final int TEXT = 0xFFF2F3F5, MUTED = 0xFF98A0AC, FAINT = 0xFF5E6672;
    // Electric yellow, matching the icon; GOLD_PRESSED is the same yellow a step darker.
    private static final int GOLD = 0xFFFFC21A, GOLD_PRESSED = 0xFFE0A400, ON_GOLD = 0xFF1A1400, TRACK = 0xFF333842;

    private SharedPreferences prefs;
    private LinearLayout column;
    private TextView status, soundState, quietHint, fromTime, toTime;
    private final TextView[] speedChips = new TextView[Settings.SPEEDS_MS.length];
    private final TextView[] maxChips = new TextView[Settings.CALL_MAX_S.length];
    private final TextView[] countChips = new TextView[Settings.SMS_COUNTS.length];
    private TextView alwaysChip, silentChip;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = Settings.prefs(this);
        getWindow().setBackgroundDrawable(new ColorDrawable(BG));
        ScrollView scroll = new ScrollView(this);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setVerticalScrollBarEnabled(false);
        column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(14), dp(14), dp(14), dp(24));
        scroll.addView(column);
        setContentView(scroll);

        header();
        callCard();
        smsCard();
        whenCard();
        quietCard();
        footer();

        HubWatcher.sync(this);
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    // ---- sections ----

    private void header() {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(2), 0, 0, dp(6));
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_launcher);
        r.addView(icon, new LinearLayout.LayoutParams(dp(46), dp(46)));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(12), 0, 0, 0);
        TextView name = label(texts, getString(R.string.app_name), 24, TEXT);
        name.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        status = label(texts, "", 13, MUTED);
        r.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        column.addView(r);
    }

    private void callCard() {
        LinearLayout card = card("Cuộc gọi đến", "Nháy đèn liên tục khi máy đổ chuông, dừng khi nghe máy.",
                Settings.K_CALL, Settings.call(this));
        sub(card, "Tốc độ nháy");
        LinearLayout r = chipRow(card);
        for (int i = 0; i < Settings.SPEEDS_MS.length; i++) {
            final int index = i;
            speedChips[i] = chip(r, Settings.SPEED_NAMES[i], v -> {
                prefs.edit().putInt(Settings.K_SPEED, index).apply();
                refresh();
            });
        }
        sub(card, "Nháy tối đa");
        r = chipRow(card);
        for (int i = 0; i < Settings.CALL_MAX_S.length; i++) {
            final int seconds = Settings.CALL_MAX_S[i];
            maxChips[i] = chip(r, seconds + " giây", v -> {
                prefs.edit().putInt(Settings.K_CALL_MAX, seconds).apply();
                refresh();
            });
        }
        test(card, "Thử nháy cuộc gọi", v -> FlashService.blink(this, 3000, "thử"));
    }

    private void smsCard() {
        LinearLayout card = card("Tin nhắn", "Nháy nhanh vài cái khi có tin nhắn mới, rồi tắt.",
                Settings.K_SMS, Settings.sms(this));
        sub(card, "Số lần nháy");
        LinearLayout r = chipRow(card);
        for (int i = 0; i < Settings.SMS_COUNTS.length; i++) {
            final int count = Settings.SMS_COUNTS[i];
            countChips[i] = chip(r, count + " lần", v -> {
                prefs.edit().putInt(Settings.K_SMS_COUNT, count).apply();
                refresh();
            });
        }
        test(card, "Thử nháy tin nhắn", v -> FlashService.pulse(this, "thử", true));
    }

    private void whenCard() {
        LinearLayout card = card("Khi nào nháy", null, null, false);
        LinearLayout r = chipRow(card);
        alwaysChip = chip(r, "Luôn luôn", v -> {
            prefs.edit().putBoolean(Settings.K_SILENT_ONLY, false).apply();
            refresh();
        });
        silentChip = chip(r, "Khi im lặng hoặc rung", v -> {
            prefs.edit().putBoolean(Settings.K_SILENT_ONLY, true).apply();
            refresh();
        });
        soundState = label(card, "", 12, MUTED);
        soundState.setPadding(0, dp(6), 0, 0);
    }

    private void quietCard() {
        LinearLayout card = card("Giờ yên lặng", "Không nháy trong khoảng giờ này, ví dụ ban đêm.",
                Settings.K_QUIET, Settings.quiet(this));
        fromTime = timeRow(card, "Từ", Settings.K_QUIET_FROM);
        toTime = timeRow(card, "Đến", Settings.K_QUIET_TO);
        quietHint = label(card, "", 12, MUTED);
        quietHint.setPadding(0, dp(6), 0, 0);
    }

    /** The Encore family page: it lists every app, so installed copies of this app see apps added later. */
    static final String FAMILY_URL = "https://danghhdang.github.io/";

    private void footer() {
        LinearLayout more = new LinearLayout(this);
        more.setPadding(0, dp(14), 0, 0);
        button(more, "Ứng dụng khác cùng họ Encore", false, v -> {
            try {
                startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse(FAMILY_URL)));
            } catch (RuntimeException e) {
                Journal.add(this, "Không mở được trình duyệt: " + e);
            }
        });
        column.addView(more);

        String version;
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            version = "?";
        }
        TextView v = label(column, getString(R.string.app_name) + " " + version + " · bấm giữ để xem nhật ký", 11, FAINT);
        v.setGravity(Gravity.CENTER);
        v.setPadding(0, dp(14), 0, 0);
        v.setOnLongClickListener(x -> {
            showJournal();
            return true;
        });
    }

    // ---- state ----

    private void refresh() {
        boolean call = Settings.call(this), sms = Settings.sms(this);
        StringBuilder s = new StringBuilder();
        if (!call && !sms) {
            s.append("Đang tắt");
        } else {
            s.append("Nháy khi có ").append(call && sms ? "cuộc gọi và tin nhắn" : call ? "cuộc gọi" : "tin nhắn");
            String blocked = Rules.blocked(this);
            if (blocked != null) s.append("\nLúc này không nháy: ").append(blocked);
        }
        status.setText(s);

        for (int i = 0; i < speedChips.length; i++) styleChip(speedChips[i], i == Settings.speedIndex(this));
        for (int i = 0; i < maxChips.length; i++) styleChip(maxChips[i], Settings.CALL_MAX_S[i] == Settings.callMaxS(this));
        for (int i = 0; i < countChips.length; i++) {
            styleChip(countChips[i], Settings.SMS_COUNTS[i] == Settings.smsCount(this));
        }
        boolean silentOnly = Settings.silentOnly(this);
        styleChip(alwaysChip, !silentOnly);
        styleChip(silentChip, silentOnly);
        Boolean sounds = Rules.phoneSounds();
        soundState.setText("Máy đang " + (sounds == null ? "ở chế độ không rõ" : sounds ? "để có chuông"
                : "im lặng hoặc rung") + ".");

        int from = Settings.quietFrom(this), to = Settings.quietTo(this);
        fromTime.setText(Settings.time(from));
        toTime.setText(Settings.time(to));
        quietHint.setText(from == to ? "Giờ bắt đầu và kết thúc trùng nhau: chưa có giờ yên lặng."
                : "Không nháy từ " + Settings.time(from) + " đến " + Settings.time(to)
                + (from > to ? " sáng hôm sau." : "."));
    }

    private void showJournal() {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(round(SURFACE, 18));
        box.setPadding(dp(16), dp(16), dp(16), dp(12));
        label(box, "Nhật ký", 18, TEXT);
        ScrollView sv = new ScrollView(this);
        TextView t = label(null, Journal.text(this).isEmpty() ? "(trống)" : Journal.text(this), 11, 0xFFB8C0CC);
        t.setTypeface(Typeface.MONOSPACE);
        t.setTextIsSelectable(true);
        sv.addView(t);
        box.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(260)));
        LinearLayout r = new LinearLayout(this);
        r.setPadding(0, dp(8), 0, 0);
        button(r, "Xóa", false, v -> {
            Journal.clear(this);
            d.dismiss();
        });
        button(r, "Đóng", true, v -> d.dismiss());
        box.addView(r);
        d.setContentView(box);
        d.show();
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            d.getWindow().setLayout(dp(320), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    // ---- building blocks ----

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable round(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private StateListDrawable press(int fill, int pressed, float radiusDp) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[] {android.R.attr.state_pressed}, round(pressed, radiusDp));
        GradientDrawable focused = round(pressed, radiusDp);
        focused.setStroke(dp(2), TEXT);
        s.addState(new int[] {android.R.attr.state_focused}, focused);
        s.addState(new int[0], round(fill, radiusDp));
        return s;
    }

    /** A text view; added to parent when there is one. */
    private TextView label(LinearLayout parent, String s, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.12f);
        if (parent != null) parent.addView(t);
        return t;
    }

    /** A card with a title, an optional description, and an on/off switch bound to key (none when key is null). */
    private LinearLayout card(String title, String about, final String key, boolean on) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(SURFACE, 18));
        card.setPadding(dp(16), dp(12), dp(16), dp(14));
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = label(null, title, 17, TEXT);
        top.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (key != null) {
            final Pill pill = new Pill(this, on, GOLD, TRACK);
            pill.setListener(v -> {
                prefs.edit().putBoolean(key, v).apply();
                if (Settings.K_SMS.equals(key)) HubWatcher.sync(this);
                Journal.add(this, title + ": " + (v ? "bật" : "tắt"));
                refresh();
            });
            t.setOnClickListener(v -> pill.toggle());
            top.addView(pill);
        }
        card.addView(top);
        if (about != null) {
            TextView a = label(card, about, 13, MUTED);
            a.setPadding(0, dp(2), 0, 0);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        column.addView(card, lp);
        return card;
    }

    private void sub(LinearLayout card, String s) {
        TextView t = label(card, s.toUpperCase(java.util.Locale.ROOT), 11, FAINT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(12), 0, dp(6));
    }

    private LinearLayout chipRow(LinearLayout card) {
        LinearLayout r = new LinearLayout(this);
        card.addView(r);
        return r;
    }

    private TextView chip(LinearLayout row, String text, View.OnClickListener l) {
        TextView c = label(null, text, 13, MUTED);
        c.setTypeface(Typeface.DEFAULT_BOLD);
        c.setGravity(Gravity.CENTER);
        c.setSingleLine(true);
        c.setMinHeight(dp(36));
        c.setPadding(dp(6), 0, dp(6), 0);
        c.setClickable(true);
        c.setFocusable(true);
        c.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(36), 1);
        lp.rightMargin = dp(6);
        row.addView(c, lp);
        styleChip(c, false);
        return c;
    }

    private void styleChip(TextView c, boolean on) {
        c.setBackground(on ? press(GOLD, GOLD_PRESSED, 18) : press(SURFACE2, PRESSED, 18));
        c.setTextColor(on ? ON_GOLD : MUTED);
    }

    private TextView button(LinearLayout row, String text, boolean primary, View.OnClickListener l) {
        TextView b = label(null, text, 14, primary ? ON_GOLD : TEXT);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(42));
        b.setClickable(true);
        b.setFocusable(true);
        b.setOnClickListener(l);
        b.setBackground(primary ? press(GOLD, GOLD_PRESSED, 14) : press(SURFACE2, PRESSED, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        lp.leftMargin = dp(3);
        lp.rightMargin = dp(3);
        row.addView(b, lp);
        return b;
    }

    private void test(LinearLayout card, String text, View.OnClickListener l) {
        LinearLayout r = new LinearLayout(this);
        r.setPadding(0, dp(12), 0, 0);
        button(r, text, false, l);
        card.addView(r);
    }

    /** "Từ  [−]  22:00  [+]": half-hour steps, round the clock. */
    private TextView timeRow(LinearLayout card, String name, final String key) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(8), 0, 0);
        TextView n = label(null, name, 14, MUTED);
        r.addView(n, new LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView minus = label(null, "−", 22, TEXT);
        final TextView time = label(null, "", 26, TEXT);
        TextView plus = label(null, "+", 22, TEXT);
        time.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        time.setGravity(Gravity.CENTER);
        for (final TextView b : new TextView[] {minus, plus}) {
            b.setGravity(Gravity.CENTER);
            b.setClickable(true);
            b.setFocusable(true);
            b.setBackground(press(SURFACE2, PRESSED, 12));
            final int dir = b == plus ? 1 : -1;
            b.setOnClickListener(v -> {
                int now = prefs.getInt(key, Settings.K_QUIET_FROM.equals(key) ? 22 * 60 : 7 * 60);
                int next = ((now / Settings.QUIET_STEP_MIN + dir) * Settings.QUIET_STEP_MIN + 24 * 60) % (24 * 60);
                prefs.edit().putInt(key, next).apply();
                refresh();
            });
        }
        r.addView(minus, new LinearLayout.LayoutParams(dp(48), dp(40)));
        r.addView(time, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        r.addView(plus, new LinearLayout.LayoutParams(dp(48), dp(40)));
        card.addView(r);
        return time;
    }
}
