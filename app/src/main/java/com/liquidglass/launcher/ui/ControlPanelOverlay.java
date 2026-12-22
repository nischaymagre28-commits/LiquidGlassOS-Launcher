package com.liquidglass.launcher.ui;

import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Build;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.liquidglass.launcher.core.DeviceProfiler;
import com.liquidglass.launcher.core.GlassTheme;
import com.liquidglass.launcher.core.PrefsManager;
import com.liquidglass.launcher.graphics.GlassDrawable;

/**
 * Full-screen Liquid Glass Control Panel (swipe down from Home Screen or tap Control Panel icon).
 * Works cleanly on both Google Pixel 10a and Realme C83 with real Brightness, Volume, Torch, Media,
 * and quick system settings toggles.
 */
public final class ControlPanelOverlay extends FrameLayout {

    public interface HostActions {
        void onDismissPanel();
        void onOpenDialer();
        void onOpenSettings();
        void onOpenLockScreen();
        void onOpenQuickHub();
    }

    private final PrefsManager prefs;
    private final DeviceProfiler profiler;
    private final HostActions actions;
    private final float density;
    private final LinearLayout card;
    private boolean torchOn = false;
    private TextView torchTile;
    private TextView batteryLabel;
    private TextView wifiTile;
    private TextView btTile;
    private TextView rotateTile;
    private TextView profileTile;

    public ControlPanelOverlay(Context context, PrefsManager prefs, DeviceProfiler profiler, HostActions actions) {
        super(context);
        this.prefs = prefs;
        this.profiler = profiler;
        this.actions = actions;
        this.density = context.getResources().getDisplayMetrics().density;

        setClickable(true);
        setFocusable(true);
        setOnClickListener(v -> hide());

        card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(18));
        card.setClickable(true);

        LayoutParams cp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        cp.gravity = Gravity.TOP;
        cp.setMargins(dp(14), dp(46), dp(14), dp(14));
        addView(card, cp);

        rebuildContent();
        setVisibility(GONE);
    }

    public void rebuildContent() {
        GlassTheme theme = prefs.getTheme();
        float op = Math.max(0.55f, prefs.getGlassOpacity() / 42f);
        setBackgroundColor(GlassTheme.withAlpha(theme.panelDimColor, Math.min(180, Color.alpha(theme.panelDimColor) + 75)));
        card.setBackground(new GlassDrawable(theme, dp(28)).setOpacityScale(op * 1.15f).setShadow(true));
        card.removeAllViews();

        // Top handle + device info
        LinearLayout header = new LinearLayout(getContext());
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(4), 0, dp(4), dp(12));

        TextView title = makeText("Control Panel", 17f, theme.textPrimary, true);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        header.addView(title, tp);

        batteryLabel = makeText(getBatteryText(), 12f, theme.accentColor, true);
        batteryLabel.setPadding(dp(10), dp(4), dp(10), dp(4));
        batteryLabel.setBackground(new GlassDrawable(theme, dp(12)).setOpacityScale(0.7f));
        header.addView(batteryLabel);

        TextView closeBtn = makeText("  ✕", 16f, theme.textSecondary, true);
        closeBtn.setOnClickListener(v -> hide());
        header.addView(closeBtn);
        card.addView(header);

        TextView sub = makeText(profiler.deviceLabel + "  •  " + profiler.activeProfileName, 11f, theme.textSecondary, false);
        sub.setPadding(dp(4), 0, dp(4), dp(12));
        card.addView(sub);

        // Connectivity + Hardware Grid (2x3)
        GridLayout grid = new GridLayout(getContext());
        grid.setColumnCount(3);
        grid.setRowCount(2);

        wifiTile = makeToggleTile("Wi-Fi", "📶", isWifiEnabled(), theme, v -> openSafe(Settings.ACTION_WIFI_SETTINGS));
        btTile = makeToggleTile("Bluetooth", "ᛒ", isBluetoothEnabled(), theme, v -> openSafe(Settings.ACTION_BLUETOOTH_SETTINGS));
        torchTile = makeToggleTile("Flashlight", "🔦", torchOn, theme, v -> toggleFlashlight(theme));
        rotateTile = makeToggleTile("Rotate", "↻", isAutoRotate(), theme, v -> openSafe(Settings.ACTION_DISPLAY_SETTINGS));
        TextView dataTile = makeToggleTile("Data", "⇅", true, theme, v -> openSafe(Settings.ACTION_WIRELESS_SETTINGS));
        TextView dndTile = makeToggleTile("Sound", "🔔", true, theme, v -> openSafe(Settings.ACTION_SOUND_SETTINGS));

        addGridTile(grid, wifiTile);
        addGridTile(grid, btTile);
        addGridTile(grid, torchTile);
        addGridTile(grid, rotateTile);
        addGridTile(grid, dataTile);
        addGridTile(grid, dndTile);
        card.addView(grid, matchWrap(0, dp(12)));

        // Brightness slider card
        LinearLayout brightCard = makeGlassBox(theme, dp(18), dp(12), dp(10));
        brightCard.setOrientation(LinearLayout.VERTICAL);
        brightCard.addView(makeText("☀  Display Brightness", 12f, theme.textPrimary, true));
        SeekBar brightBar = new SeekBar(getContext());
        brightBar.setMax(255);
        brightBar.setProgress(getBrightness());
        brightBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int prog, boolean fromUser) {
                if (fromUser) setBrightness(Math.max(12, prog));
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        brightCard.addView(brightBar, matchWrap(dp(4), 0));
        card.addView(brightCard, matchWrap(0, dp(10)));

        // Volume slider card
        AudioManager am = (AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE);
        int maxVol = am != null ? am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) : 15;
        int curVol = am != null ? am.getStreamVolume(AudioManager.STREAM_MUSIC) : 8;
        LinearLayout volCard = makeGlassBox(theme, dp(18), dp(12), dp(10));
        volCard.setOrientation(LinearLayout.VERTICAL);
        volCard.addView(makeText("♪  Media Volume", 12f, theme.textPrimary, true));
        SeekBar volBar = new SeekBar(getContext());
        volBar.setMax(maxVol);
        volBar.setProgress(curVol);
        volBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int prog, boolean fromUser) {
                if (fromUser && am != null) {
                    try { am.setStreamVolume(AudioManager.STREAM_MUSIC, prog, 0); } catch (Throwable ignored) {}
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        volCard.addView(volBar, matchWrap(dp(4), 0));
        card.addView(volCard, matchWrap(0, dp(10)));

        // Media Playback Glass Row
        LinearLayout mediaRow = makeGlassBox(theme, dp(18), dp(12), dp(8));
        mediaRow.setOrientation(LinearLayout.HORIZONTAL);
        mediaRow.setGravity(Gravity.CENTER_VERTICAL);
        mediaRow.addView(makeText("♫  Media Controls", 12.5f, theme.textPrimary, true), new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        mediaRow.addView(makeMediaBtn("⏮", theme, () -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)));
        mediaRow.addView(makeMediaBtn("⏯", theme, () -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)));
        mediaRow.addView(makeMediaBtn("⏭", theme, () -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)));
        card.addView(mediaRow, matchWrap(0, dp(12)));

        // Quick Companion Shortcuts (Dialer, Camera, Lock Screen, Settings)
        LinearLayout quickRow = new LinearLayout(getContext());
        quickRow.setOrientation(LinearLayout.HORIZONTAL);
        quickRow.addView(makeQuickBtn("Dialer", "☎", theme, () -> { hide(); actions.onOpenDialer(); }), weight1());
        quickRow.addView(makeQuickBtn("Camera", "◉", theme, () -> { hide(); openCamera(); }), weight1());
        quickRow.addView(makeQuickBtn("Lock UI", "🔒", theme, () -> { hide(); actions.onOpenLockScreen(); }), weight1());
        quickRow.addView(makeQuickBtn("Settings", "⚙", theme, () -> { hide(); actions.onOpenSettings(); }), weight1());
        card.addView(quickRow, matchWrap(0, dp(10)));

        // Bottom Device Mode Switcher pill
        LinearLayout bottomRow = new LinearLayout(getContext());
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        profileTile = makeQuickBtn("Mode: " + PrefsManager.PERF_NAMES[prefs.getPerfProfile()], "⚡", theme, () -> {
            int next = (prefs.getPerfProfile() + 1) % PrefsManager.PERF_NAMES.length;
            prefs.setPerfProfile(next);
            prefs.bumpVersion();
            profileTile.setText("⚡  Mode: " + PrefsManager.PERF_NAMES[next]);
            Toast.makeText(getContext(), "Switched to " + PrefsManager.PERF_NAMES[next], Toast.LENGTH_SHORT).show();
        });
        bottomRow.addView(profileTile, new LinearLayout.LayoutParams(0, dp(42), 1.4f));

        View spacer = new View(getContext());
        bottomRow.addView(spacer, new LinearLayout.LayoutParams(dp(8), 1));

        TextView sysBtn = makeQuickBtn("System Settings", "↗", theme, () -> {
            hide();
            openSafe(Settings.ACTION_SETTINGS);
        });
        bottomRow.addView(sysBtn, new LinearLayout.LayoutParams(0, dp(42), 1f));
        card.addView(bottomRow, matchWrap(0, 0));
    }

    public void show() {
        rebuildContent();
        setVisibility(VISIBLE);
        setAlpha(0f);
        card.setTranslationY(-dp(80));
        animate().alpha(1f).setDuration(210).start();
        card.animate().translationY(0f).setDuration(280).start();
    }

    public void hide() {
        if (getVisibility() != VISIBLE) return;
        animate().alpha(0f).setDuration(180).start();
        card.animate().translationY(-dp(60)).setDuration(190).withEndAction(() -> {
            setVisibility(GONE);
            if (actions != null) actions.onDismissPanel();
        }).start();
    }

    private void addGridTile(GridLayout grid, TextView tile) {
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = 0;
        lp.height = dp(62);
        lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        grid.addView(tile, lp);
    }

    private TextView makeToggleTile(String label, String glyph, boolean active, GlassTheme theme, OnClickListener click) {
        TextView tv = makeText(glyph + "\n" + label, 11.5f, active ? 0xFFFFFFFF : theme.textSecondary, true);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(new GlassDrawable(theme, dp(18))
                .setOpacityScale(active ? 1.55f : 0.72f)
                .setAccentOverride(active ? theme.accentColor : 0));
        tv.setOnClickListener(click);
        return tv;
    }

    private TextView makeMediaBtn(String glyph, GlassTheme theme, Runnable run) {
        TextView tv = makeText(glyph, 16f, theme.textPrimary, true);
        tv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(38), dp(34));
        lp.leftMargin = dp(6);
        tv.setLayoutParams(lp);
        tv.setBackground(new GlassDrawable(theme, dp(12)).setOpacityScale(0.9f));
        tv.setOnClickListener(v -> run.run());
        return tv;
    }

    private TextView makeQuickBtn(String label, String glyph, GlassTheme theme, Runnable run) {
        TextView tv = makeText(glyph + "  " + label, 11f, theme.textPrimary, true);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(new GlassDrawable(theme, dp(14)).setOpacityScale(0.88f));
        tv.setPadding(dp(6), dp(8), dp(6), dp(8));
        tv.setOnClickListener(v -> run.run());
        return tv;
    }

    private LinearLayout makeGlassBox(GlassTheme theme, int radius, int padH, int padV) {
        LinearLayout box = new LinearLayout(getContext());
        box.setPadding(padH, padV, padH, padV);
        box.setBackground(new GlassDrawable(theme, radius).setOpacityScale(0.8f));
        return box;
    }

    private TextView makeText(String s, float sp, int color, boolean bold) {
        TextView tv = new TextView(getContext());
        tv.setText(s);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        tv.setTypeface(Typeface.create("sans-serif-medium", bold ? Typeface.BOLD : Typeface.NORMAL));
        return tv;
    }

    private void toggleFlashlight(GlassTheme theme) {
        try {
            CameraManager cm = (CameraManager) getContext().getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return;
            for (String id : cm.getCameraIdList()) {
                Boolean hasFlash = cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (Boolean.TRUE.equals(hasFlash)) {
                    torchOn = !torchOn;
                    cm.setTorchMode(id, torchOn);
                    torchTile.setBackground(new GlassDrawable(theme, dp(18))
                            .setOpacityScale(torchOn ? 1.8f : 0.72f)
                            .setAccentOverride(torchOn ? 0xFFFFD666 : 0));
                    return;
                }
            }
        } catch (Throwable e) {
            Toast.makeText(getContext(), "Flashlight unavailable", Toast.LENGTH_SHORT).show();
        }
    }

    private void sendMediaKey(int code) {
        try {
            AudioManager am = (AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
            am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
        } catch (Throwable ignored) {}
    }

    private void openCamera() {
        try {
            Intent i = new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
        } catch (Throwable ignored) {}
    }

    private void openSafe(String action) {
        try {
            Intent i = new Intent(action);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
        } catch (Throwable e) {
            Toast.makeText(getContext(), "Opening system setting failed", Toast.LENGTH_SHORT).show();
        }
    }

    private int getBrightness() {
        try {
            return Settings.System.getInt(getContext().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS);
        } catch (Throwable e) {
            return 140;
        }
    }

    private void setBrightness(int value) {
        try {
            if (Build.VERSION.SDK_INT >= 23 && !Settings.System.canWrite(getContext())) {
                Intent i = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:" + getContext().getPackageName()));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(i);
                Toast.makeText(getContext(), "Allow 'Modify system settings' for live brightness control", Toast.LENGTH_SHORT).show();
                return;
            }
            Settings.System.putInt(getContext().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, value);
        } catch (Throwable ignored) {}
    }

    private boolean isWifiEnabled() {
        try {
            WifiManager wm = (WifiManager) getContext().getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            return wm != null && wm.isWifiEnabled();
        } catch (Throwable e) { return true; }
    }

    private boolean isBluetoothEnabled() {
        try {
            BluetoothAdapter ba = BluetoothAdapter.getDefaultAdapter();
            return ba != null && ba.isEnabled();
        } catch (Throwable e) { return false; }
    }

    private boolean isAutoRotate() {
        try {
            return Settings.System.getInt(getContext().getContentResolver(), Settings.System.ACCELEROMETER_ROTATION) == 1;
        } catch (Throwable e) { return false; }
    }

    private String getBatteryText() {
        try {
            BatteryManager bm = (BatteryManager) getContext().getSystemService(Context.BATTERY_SERVICE);
            int pct = bm != null ? bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) : 100;
            return pct + "% ⚡";
        } catch (Throwable e) { return "--%"; }
    }

    private LinearLayout.LayoutParams matchWrap(int top, int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = top;
        lp.bottomMargin = bottom;
        return lp;
    }

    private LinearLayout.LayoutParams weight1() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(42), 1f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        return lp;
    }

    private int dp(int v) { return Math.round(v * density); }
}
