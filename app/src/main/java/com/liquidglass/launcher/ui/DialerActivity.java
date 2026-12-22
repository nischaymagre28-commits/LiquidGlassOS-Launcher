package com.liquidglass.launcher.ui;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup.LayoutParams;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.liquidglass.launcher.core.DeviceProfiler;
import com.liquidglass.launcher.core.GlassTheme;
import com.liquidglass.launcher.core.PrefsManager;
import com.liquidglass.launcher.graphics.GlassDrawable;
import com.liquidglass.launcher.graphics.LiveWallpaperView;
import com.liquidglass.launcher.graphics.WaterDropOverlay;

/**
 * Full-screen transparent Liquid Glass Dial Pad synced with the active launcher theme & wallpaper.
 */
public final class DialerActivity extends Activity {

    private PrefsManager prefs;
    private DeviceProfiler profiler;
    private TextView numberView;
    private TextView contactHint;
    private WaterDropOverlay ripples;
    private final StringBuilder digits = new StringBuilder();
    private float density;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        enableEdgeToEdge();
        density = getResources().getDisplayMetrics().density;
        prefs = new PrefsManager(this);
        profiler = DeviceProfiler.create(this, prefs);

        Intent incoming = getIntent();
        if (incoming != null && incoming.getData() != null && "tel".equals(incoming.getData().getScheme())) {
            String s = incoming.getData().getSchemeSpecificPart();
            if (s != null) digits.append(s);
        }

        GlassTheme theme = prefs.getTheme();
        FrameLayout root = new FrameLayout(this);

        LiveWallpaperView wp = new LiveWallpaperView(this);
        wp.applyConfig(prefs, profiler.liveWallpaperFpsMs);
        root.addView(wp, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Translucent glass veil
        View dim = new View(this);
        dim.setBackgroundColor(GlassTheme.withAlpha(theme.panelDimColor, Math.min(130, Color.alpha(theme.panelDimColor) + 35)));
        root.addView(dim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        ripples = new WaterDropOverlay(this);
        ripples.configure(prefs.isWaterDropEnabled(), prefs.getWaterDropIntensity(), profiler.maxWaterParticles, theme.accentColor);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(44), dp(20), dp(28));
        col.setGravity(Gravity.CENTER_HORIZONTAL);

        // Top bar
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label("Glass Dialer", 18f, theme.textPrimary, true);
        top.addView(title, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        TextView backBtn = label("✕", 16f, theme.textPrimary, true);
        backBtn.setGravity(Gravity.CENTER);
        backBtn.setBackground(new GlassDrawable(theme, dp(18)).setOpacityScale(0.9f));
        backBtn.setOnClickListener(v -> finish());
        top.addView(backBtn, new LinearLayout.LayoutParams(dp(38), dp(38)));
        col.addView(top, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // Number display glass card
        LinearLayout displayCard = new LinearLayout(this);
        displayCard.setOrientation(LinearLayout.VERTICAL);
        displayCard.setGravity(Gravity.CENTER);
        displayCard.setPadding(dp(16), dp(22), dp(16), dp(18));
        displayCard.setBackground(new GlassDrawable(theme, dp(26)).setOpacityScale(0.9f));

        numberView = label(digits.length() > 0 ? digits.toString() : " ", 34f, theme.textPrimary, false);
        numberView.setGravity(Gravity.CENTER);
        numberView.setSingleLine(true);
        numberView.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        displayCard.addView(numberView, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(52)));

        contactHint = label("Liquid Glass Keypad • Tap digits to dial", 12f, theme.accentColor, false);
        contactHint.setGravity(Gravity.CENTER);
        displayCard.addView(contactHint);

        LinearLayout.LayoutParams dpLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        dpLp.topMargin = dp(20);
        dpLp.bottomMargin = dp(18);
        col.addView(displayCard, dpLp);

        // Quick action pills
        LinearLayout chips = new LinearLayout(this);
        chips.setGravity(Gravity.CENTER);
        chips.addView(makeChip("SMS", theme, v -> openSms()), chipLp());
        chips.addView(makeChip("Save", theme, v -> saveContact()), chipLp());
        chips.addView(makeChip("Contacts", theme, v -> openContacts()), chipLp());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = dp(18);
        col.addView(chips, clp);

        // Glass circular keypad
        String[][] keys = {
                {"1", ""}, {"2", "ABC"}, {"3", "DEF"},
                {"4", "GHI"}, {"5", "JKL"}, {"6", "MNO"},
                {"7", "PQRS"}, {"8", "TUV"}, {"9", "WXYZ"},
                {"*", "+"}, {"0", "+"}, {"#", ""}
        };
        GridLayout pad = new GridLayout(this);
        pad.setColumnCount(3);
        pad.setRowCount(4);
        int btnSize = dp(74);
        for (String[] k : keys) {
            LinearLayout keyBtn = new LinearLayout(this);
            keyBtn.setOrientation(LinearLayout.VERTICAL);
            keyBtn.setGravity(Gravity.CENTER);
            keyBtn.setBackground(new GlassDrawable(theme, btnSize / 2f).setOpacityScale(1.05f));

            TextView main = label(k[0], 26f, theme.textPrimary, false);
            main.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            keyBtn.addView(main);
            if (!k[1].isEmpty()) {
                TextView sub = label(k[1], 9f, theme.textSecondary, true);
                keyBtn.addView(sub);
            }

            final String digit = k[0];
            keyBtn.setOnClickListener(v -> {
                if (prefs.isHapticsEnabled()) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                int[] loc = new int[2];
                v.getLocationOnScreen(loc);
                ripples.spawnDrop(loc[0] + v.getWidth() * 0.5f, loc[1] + v.getHeight() * 0.5f, false);
                v.animate().scaleX(0.88f).scaleY(0.88f).setDuration(80)
                        .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(140).start()).start();
                if (digits.length() < 18) {
                    digits.append(digit);
                    refreshDisplay();
                }
            });
            if (k[0].equals("0")) {
                keyBtn.setOnLongClickListener(v -> {
                    digits.append("+");
                    refreshDisplay();
                    return true;
                });
            }

            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = btnSize;
            glp.height = btnSize;
            glp.setMargins(dp(12), dp(8), dp(12), dp(8));
            pad.addView(keyBtn, glp);
        }
        col.addView(pad, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        // Bottom Call + Backspace row
        LinearLayout bottom = new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER);
        bottom.setPadding(0, dp(18), 0, 0);

        View spacer = new View(this);
        bottom.addView(spacer, new LinearLayout.LayoutParams(dp(74), dp(74)));

        TextView callBtn = label("☎", 30f, 0xFFFFFFFF, true);
        callBtn.setGravity(Gravity.CENTER);
        callBtn.setBackground(new GlassDrawable(theme, dp(37))
                .setOpacityScale(2.2f)
                .setAccentOverride(0xFF2FE88A)
                .setShadow(true));
        callBtn.setOnClickListener(v -> placeCall());
        LinearLayout.LayoutParams callLp = new LinearLayout.LayoutParams(dp(74), dp(74));
        callLp.setMargins(dp(24), 0, dp(24), 0);
        bottom.addView(callBtn, callLp);

        TextView backSpace = label("⌫", 22f, theme.textPrimary, false);
        backSpace.setGravity(Gravity.CENTER);
        backSpace.setBackground(new GlassDrawable(theme, dp(28)).setOpacityScale(0.75f));
        backSpace.setOnClickListener(v -> {
            if (digits.length() > 0) {
                digits.deleteCharAt(digits.length() - 1);
                refreshDisplay();
            }
        });
        backSpace.setOnLongClickListener(v -> {
            digits.setLength(0);
            refreshDisplay();
            return true;
        });
        bottom.addView(backSpace, new LinearLayout.LayoutParams(dp(56), dp(56)));
        col.addView(bottom);

        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(col, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(ripples, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
    }

    private void refreshDisplay() {
        numberView.setText(digits.length() > 0 ? digits.toString() : " ");
        String num = digits.toString();
        if (num.length() >= 3 && Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            String found = lookupContactName(num);
            if (found != null) {
                contactHint.setText("Matched: " + found);
                return;
            }
        }
        contactHint.setText(num.isEmpty() ? "Liquid Glass Keypad • Tap digits to dial" : "Ready to call");
    }

    private String lookupContactName(String query) {
        Cursor c = null;
        try {
            c = getContentResolver().query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    new String[] { ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER },
                    ContactsContract.CommonDataKinds.Phone.NUMBER + " LIKE ?",
                    new String[] { "%" + query + "%" }, null);
            if (c != null && c.moveToFirst()) {
                return c.getString(0);
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) c.close();
        }
        return null;
    }

    private void placeCall() {
        String num = digits.toString().trim();
        if (num.isEmpty()) {
            Toast.makeText(this, "Enter a phone number first", Toast.LENGTH_SHORT).show();
            return;
        }
        Uri uri = Uri.parse("tel:" + Uri.encode(num));
        try {
            boolean hasCallPerm = Build.VERSION.SDK_INT < 23
                    || checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED;
            Intent intent = new Intent(hasCallPerm ? Intent.ACTION_CALL : Intent.ACTION_DIAL, uri);
            startActivity(intent);
        } catch (Throwable e) {
            try {
                startActivity(new Intent(Intent.ACTION_DIAL, uri));
            } catch (Throwable ignored) {}
        }
    }

    private void openSms() {
        String num = digits.toString().trim();
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("sms:" + Uri.encode(num)));
            startActivity(i);
        } catch (Throwable ignored) {}
    }

    private void saveContact() {
        String num = digits.toString().trim();
        try {
            Intent i = new Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI);
            if (!num.isEmpty()) i.putExtra(ContactsContract.Intents.Insert.PHONE, num);
            startActivity(i);
        } catch (Throwable ignored) {}
    }

    private void openContacts() {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI);
            startActivity(i);
        } catch (Throwable ignored) {}
    }

    private TextView makeChip(String text, GlassTheme theme, View.OnClickListener l) {
        TextView tv = label(text, 12f, theme.textPrimary, true);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(16), dp(8), dp(16), dp(8));
        tv.setBackground(new GlassDrawable(theme, dp(16)).setOpacityScale(0.82f));
        tv.setOnClickListener(l);
        return tv;
    }

    private LinearLayout.LayoutParams chipLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(6), 0, dp(6), 0);
        return lp;
    }

    private TextView label(String s, float sp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        tv.setTypeface(Typeface.create("sans-serif-medium", bold ? Typeface.BOLD : Typeface.NORMAL));
        return tv;
    }

    private void enableEdgeToEdge() {
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        w.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    private int dp(int v) { return Math.round(v * density); }
}
