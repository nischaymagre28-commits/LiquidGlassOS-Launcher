package com.liquidglass.launcher.ui;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup.LayoutParams;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.liquidglass.launcher.core.DeviceProfiler;
import com.liquidglass.launcher.core.GlassIconFactory;
import com.liquidglass.launcher.core.GlassTheme;
import com.liquidglass.launcher.core.PrefsManager;
import com.liquidglass.launcher.graphics.DepthClockView;
import com.liquidglass.launcher.graphics.GlassDrawable;
import com.liquidglass.launcher.graphics.LiveWallpaperView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Full-screen transparent Liquid Glass Settings & Themes Hub.
 * Live previews theme colors, wallpapers, depth clock styles, icon shapes, transitions,
 * water drop effects, lock screen sync, Pixel 10a / Realme C83 performance profiles, and system shortcuts.
 */
public final class SettingsActivity extends Activity {

    private static final int REQ_PICK_WALLPAPER = 404;

    private PrefsManager prefs;
    private DeviceProfiler profiler;
    private LiveWallpaperView bgWallpaper;
    private LinearLayout content;
    private DepthClockView previewClock;
    private float density;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;
        prefs = new PrefsManager(this);
        profiler = DeviceProfiler.create(this, prefs);

        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        w.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);

        FrameLayout root = new FrameLayout(this);
        bgWallpaper = new LiveWallpaperView(this);
        bgWallpaper.applyConfig(prefs, profiler.liveWallpaperFpsMs);
        root.addView(bgWallpaper, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        View veil = new View(this);
        veil.setBackgroundColor(0x52060B18);
        root.addView(veil, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(46), dp(16), dp(48));
        scroll.addView(content);
        root.addView(scroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        setContentView(root);
        rebuildUI();
    }

    private void rebuildUI() {
        GlassTheme theme = prefs.getTheme();
        profiler = DeviceProfiler.create(this, prefs);
        bgWallpaper.applyConfig(prefs, profiler.liveWallpaperFpsMs);
        content.removeAllViews();

        // Top Bar
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.addView(makeText("LiquidGlass Settings", 22f, theme.textPrimary, true));
        titleCol.addView(makeText(profiler.deviceLabel + "  •  " + profiler.activeProfileName, 11.5f, theme.accentColor, false));
        top.addView(titleCol, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        TextView done = makePillBtn("Done", theme, true, v -> finish());
        top.addView(done);
        content.addView(top, mb(dp(14)));

        // Live Depth Clock Preview Card
        LinearLayout previewCard = makeSectionCard(theme);
        previewClock = new DepthClockView(this);
        previewClock.setLockScreenMode(false);
        previewClock.applyConfig(prefs);
        previewCard.addView(previewClock, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(104)));
        TextView syncHint = makeText("Matching Clock synced for Home Screen & Lock Screen", 11f, theme.textSecondary, false);
        syncHint.setGravity(Gravity.CENTER);
        previewCard.addView(syncHint, mb(dp(10)));

        // Live Liquid Glass icon preview strip
        LinearLayout iconPreview = new LinearLayout(this);
        iconPreview.setOrientation(LinearLayout.HORIZONTAL);
        iconPreview.setGravity(Gravity.CENTER);
        com.liquidglass.launcher.core.GlassIconFactory factory = new com.liquidglass.launcher.core.GlassIconFactory(this);
        String[] sampleKeys = {
                com.liquidglass.launcher.core.AppInfo.BUILTIN_DIALER,
                com.liquidglass.launcher.core.AppInfo.BUILTIN_PANEL,
                com.liquidglass.launcher.core.AppInfo.BUILTIN_SETTINGS,
                com.liquidglass.launcher.core.AppInfo.BUILTIN_LOCK
        };
        String[] sampleNames = { "Dialer", "Panel", "Settings", "Lock" };
        int samplePx = dp(48);
        for (int i = 0; i < sampleKeys.length; i++) {
            com.liquidglass.launcher.core.AppInfo ai = new com.liquidglass.launcher.core.AppInfo(
                    sampleKeys[i], sampleNames[i], getPackageName(), sampleKeys[i], true, theme.accentColor);
            ai.glassIcon = factory.renderGlassIcon(null, sampleKeys[i], Math.round(samplePx * 1.3f),
                    theme, prefs.getIconShape(), prefs.getIconGlassMode(), prefs.getGlassOpacity());
            GlassIconView giv = new GlassIconView(this, ai, samplePx, prefs.getIconShape(),
                    theme, prefs.isShowLabels(), PrefsManager.ICON_ANIM_NONE);
            iconPreview.addView(giv, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        }
        previewCard.addView(iconPreview);
        content.addView(previewCard, mb(dp(14)));

        // QUICK ACTIONS
        LinearLayout quick = makeSectionCard(theme);
        quick.addView(makeSectionTitle("Quick Setup", theme));
        LinearLayout qRow1 = new LinearLayout(this);
        qRow1.addView(makePillBtn("Set Default Launcher", theme, true, v -> {
            try { startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); } catch (Throwable ignored) {}
        }), w1());
        qRow1.addView(makePillBtn("Apply System Wallpaper", theme, false, v -> applySystemLiveWallpaper()), w1());
        quick.addView(qRow1, mb(dp(8)));

        LinearLayout qRow2 = new LinearLayout(this);
        qRow2.addView(makePillBtn("Preview Lock Screen", theme, false, v -> startActivity(new Intent(this, LockScreenActivity.class))), w1());
        qRow2.addView(makePillBtn("Open Glass Dialer", theme, false, v -> startActivity(new Intent(this, DialerActivity.class))), w1());
        quick.addView(qRow2, mb(dp(8)));

        LinearLayout qRow3 = new LinearLayout(this);
        qRow3.addView(makePillBtn("Android System Settings", theme, false, v -> {
            try { startActivity(new Intent(Settings.ACTION_SETTINGS)); } catch (Throwable ignored) {}
        }), w1());
        qRow3.addView(makePillBtn("Screensaver (Dream)", theme, false, v -> {
            try { startActivity(new Intent(Settings.ACTION_DREAM_SETTINGS)); } catch (Throwable ignored) {}
        }), w1());
        quick.addView(qRow3);
        content.addView(quick, mb(dp(14)));

        // 1. LIQUID GLASS THEMES (8 Themes!)
        LinearLayout themeSec = makeSectionCard(theme);
        themeSec.addView(makeSectionTitle("Liquid Glass Themes (8)", theme));
        for (int i = 0; i < GlassTheme.all().length; i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.addView(makeThemeTile(GlassTheme.all()[i], theme), w1());
            if (i + 1 < GlassTheme.all().length) {
                row.addView(makeThemeTile(GlassTheme.all()[i + 1], theme), w1());
            }
            themeSec.addView(row, mb(dp(6)));
        }
        content.addView(themeSec, mb(dp(14)));

        // 2. LIVE WALLPAPER & DEPTH CLOCK
        LinearLayout wpSec = makeSectionCard(theme);
        wpSec.addView(makeSectionTitle("Live Wallpaper & Depth Clock", theme));
        for (int i = 0; i < PrefsManager.WALLPAPER_NAMES.length; i += 2) {
            LinearLayout row = new LinearLayout(this);
            final int id1 = i;
            row.addView(makePillBtn(PrefsManager.WALLPAPER_NAMES[id1], theme, prefs.getWallpaperId() == id1, v -> {
                prefs.setWallpaperId(id1);
                changed();
            }), w1());
            if (i + 1 < PrefsManager.WALLPAPER_NAMES.length) {
                final int id2 = i + 1;
                row.addView(makePillBtn(PrefsManager.WALLPAPER_NAMES[id2], theme, prefs.getWallpaperId() == id2, v -> {
                    prefs.setWallpaperId(id2);
                    changed();
                }), w1());
            }
            wpSec.addView(row, mb(dp(6)));
        }
        wpSec.addView(makePillBtn("📷  Pick Custom Photo (Auto-Match Clock Color)", theme,
                prefs.getWallpaperId() == PrefsManager.WALLPAPER_CUSTOM, v -> pickCustomWallpaper()), mb(dp(10)));

        wpSec.addView(makeText("Depth Clock Style", 12f, theme.textSecondary, true), mb(dp(6)));
        addChoiceWrap(wpSec, PrefsManager.CLOCK_STYLE_NAMES, prefs.getClockStyle(), theme, idx -> {
            prefs.setClockStyle(idx);
            changed();
        });
        addSwitch(wpSec, "24-Hour Clock Format", prefs.is24HourClock(), theme, v -> {
            prefs.set24HourClock(v);
            changed();
        });
        addSwitch(wpSec, "Use Phone's Current Wallpaper", prefs.isUseSystemWallpaper(), theme, v -> {
            prefs.setUseSystemWallpaper(v);
            changed();
        });
        content.addView(wpSec, mb(dp(14)));

        // 3. LIQUID GLASS ICONS & LAYOUT
        LinearLayout iconSec = makeSectionCard(theme);
        iconSec.addView(makeSectionTitle("Liquid Glass Icons & Home Grid", theme));
        iconSec.addView(makeText("Icon Shape", 12f, theme.textSecondary, true), mb(dp(6)));
        addChoiceWrap(iconSec, PrefsManager.SHAPE_NAMES, prefs.getIconShape(), theme, idx -> {
            prefs.setIconShape(idx);
            changed();
        });

        iconSec.addView(makeText("Icon Glass Finish", 12f, theme.textSecondary, true), mb(dp(6)));
        String[] modes = { "Full Liquid Glass", "Clear Frost", "Original + Glass Rim" };
        addChoiceWrap(iconSec, modes, prefs.getIconGlassMode(), theme, idx -> {
            prefs.setIconGlassMode(idx);
            changed();
        });

        iconSec.addView(makeText("Live Icon Animation", 12f, theme.textSecondary, true), mb(dp(6)));
        addChoiceWrap(iconSec, PrefsManager.ICON_ANIM_NAMES, prefs.getIconAnim(), theme, idx -> {
            prefs.setIconAnim(idx);
            changed();
        });

        addSlider(iconSec, "Glass Transparency", prefs.getGlassOpacity(), 10, 95, "%", theme, v -> {
            prefs.setGlassOpacity(v);
            prefs.bumpVersion();
        });
        addSlider(iconSec, "Icon Size", prefs.getIconSizeDp(), 44, 70, " dp", theme, v -> {
            prefs.setIconSizeDp(v);
            prefs.bumpVersion();
        });
        addSwitch(iconSec, "Show App Labels", prefs.isShowLabels(), theme, v -> {
            prefs.setShowLabels(v);
            changed();
        });
        addSwitch(iconSec, "Show Bottom Glass Dock", prefs.isShowDock(), theme, v -> {
            prefs.setShowDock(v);
            changed();
        });
        addSwitch(iconSec, "Show Search & Hub Pill", prefs.isShowSearchPill(), theme, v -> {
            prefs.setShowSearchPill(v);
            changed();
        });
        content.addView(iconSec, mb(dp(14)));

        // 4. TRANSITIONS & WATER DROP EFFECTS
        LinearLayout fxSec = makeSectionCard(theme);
        fxSec.addView(makeSectionTitle("Transitions & Water Drop Effects", theme));
        addChoiceWrap(fxSec, PrefsManager.TRANSITION_NAMES, prefs.getTransition(), theme, idx -> {
            prefs.setTransition(idx);
            changed();
        });
        addSwitch(fxSec, "Water Drop Touch Ripples", prefs.isWaterDropEnabled(), theme, v -> {
            prefs.setWaterDropEnabled(v);
            changed();
        });
        addSlider(fxSec, "Water Drop Intensity", prefs.getWaterDropIntensity(), 15, 100, "%", theme, v -> {
            prefs.setWaterDropIntensity(v);
            prefs.bumpVersion();
        });
        addSwitch(fxSec, "3D Depth Tilt Parallax", prefs.isDepthParallax(), theme, v -> {
            prefs.setDepthParallax(v);
            changed();
        });
        addSwitch(fxSec, "Double-Tap Wallpaper for Lock UI", prefs.isDoubleTapLock(), theme, v -> {
            prefs.setDoubleTapLock(v);
            changed();
        });
        addSwitch(fxSec, "Haptic Feedback", prefs.isHapticsEnabled(), theme, v -> {
            prefs.setHapticsEnabled(v);
            changed();
        });
        content.addView(fxSec, mb(dp(14)));

        // 5. PERFORMANCE / DEVICE PROFILE (Pixel 10a vs Realme C83)
        LinearLayout perfSec = makeSectionCard(theme);
        perfSec.addView(makeSectionTitle("Performance & Smooth Lag-Fix Mode", theme));
        addChoiceWrap(perfSec, PrefsManager.PERF_NAMES, prefs.getPerfProfile(), theme, idx -> {
            prefs.setPerfProfile(idx);
            changed();
        });
        perfSec.addView(makeText("Detected: " + profiler.manufacturer + " " + profiler.model
                + " • " + profiler.getRamString() + " • " + Math.round(profiler.maxRefreshHz) + " Hz",
                11f, theme.textSecondary, false));
        perfSec.addView(makeText("Note: Android restricts non-root apps from overwriting internal System Settings or stock OEM shade binaries. Use LiquidGlass Control Panel, Glass Dialer, Glass Settings, and Live Depth Wallpaper together for a unified look across Pixel 10a & Realme C83.",
                10.5f, GlassTheme.withAlpha(theme.textSecondary, 185), false));
        content.addView(perfSec, mb(dp(20)));
    }

    private void changed() {
        prefs.bumpVersion();
        rebuildUI();
    }

    private void applySystemLiveWallpaper() {
        try {
            Intent i = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);
            i.putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                    new ComponentName(this, GlassLiveWallpaperService.class));
            startActivity(i);
        } catch (Throwable e) {
            try {
                startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER));
            } catch (Throwable ex) {
                Toast.makeText(this, "Open phone Wallpaper settings and choose LiquidGlass Live Depth", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void pickCustomWallpaper() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("image/*");
            startActivityForResult(i, REQ_PICK_WALLPAPER);
        } catch (Throwable e) {
            Toast.makeText(this, "Unable to open photo picker", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_WALLPAPER && resultCode == RESULT_OK && data != null && data.getData() != null) {
            try {
                Uri uri = data.getData();
                InputStream in = getContentResolver().openInputStream(uri);
                if (in == null) return;
                File out = new File(getFilesDir(), "custom_wallpaper.jpg");
                FileOutputStream fos = new FileOutputStream(out);
                byte[] buf = new byte[8192];
                int len;
                while ((len = in.read(buf)) > 0) fos.write(buf, 0, len);
                fos.close();
                in.close();

                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = 4;
                Bitmap sample = BitmapFactory.decodeFile(out.getAbsolutePath(), opts);
                int[] pal = GlassIconFactory.extractWallpaperPalette(sample);
                prefs.setCustomPalette(pal[0], pal[1], pal[2]);
                prefs.setCustomWallpaperPath(out.getAbsolutePath());
                prefs.setWallpaperId(PrefsManager.WALLPAPER_CUSTOM);
                prefs.setUseSystemWallpaper(false);
                Toast.makeText(this, "Wallpaper set & Clock color auto-matched!", Toast.LENGTH_SHORT).show();
                changed();
            } catch (Throwable e) {
                Toast.makeText(this, "Failed to load selected image", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private View makeThemeTile(GlassTheme item, GlassTheme activeTheme) {
        boolean sel = prefs.getThemeId() == item.id;
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(dp(12), dp(10), dp(12), dp(10));
        tile.setBackground(new GlassDrawable(item, dp(16))
                .setOpacityScale(sel ? 1.7f : 1.0f)
                .setStrokeWidth(sel ? 3.5f : 1.8f)
                .setAccentOverride(sel ? item.accentColor : 0));
        tile.addView(makeText((sel ? "● " : "") + item.name, 12.5f, item.textPrimary, true));
        tile.addView(makeText(item.subtitle, 10f, GlassTheme.withAlpha(item.textSecondary, 210), false));
        tile.setOnClickListener(v -> {
            prefs.setThemeId(item.id);
            prefs.setWallpaperId(item.defaultWallpaper);
            changed();
        });
        return tile;
    }

    private void addChoiceWrap(LinearLayout parent, String[] options, int selected,
                               GlassTheme theme, IntConsumer onSelect) {
        for (int i = 0; i < options.length; i += 2) {
            LinearLayout row = new LinearLayout(this);
            final int i1 = i;
            row.addView(makePillBtn(options[i1], theme, selected == i1, v -> onSelect.accept(i1)), w1());
            if (i + 1 < options.length) {
                final int i2 = i + 1;
                row.addView(makePillBtn(options[i2], theme, selected == i2, v -> onSelect.accept(i2)), w1());
            }
            parent.addView(row, mb(dp(6)));
        }
    }

    private void addSwitch(LinearLayout parent, String title, boolean checked,
                           GlassTheme theme, BoolConsumer onToggle) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(4), dp(6), dp(4), dp(6));
        row.addView(makeText(title, 13f, theme.textPrimary, false),
                new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener((b, isChecked) -> onToggle.accept(isChecked));
        row.addView(sw);
        parent.addView(row);
    }

    private void addSlider(LinearLayout parent, String title, int val, int min, int max, String unit,
                           GlassTheme theme, IntConsumer onChange) {
        TextView lbl = makeText(title + ": " + val + unit, 12.5f, theme.textPrimary, true);
        lbl.setPadding(dp(4), dp(8), dp(4), dp(2));
        parent.addView(lbl);
        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(Math.max(0, val - min));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int actual = min + progress;
                lbl.setText(title + ": " + actual + unit);
                if (fromUser) onChange.accept(actual);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) { rebuildUI(); }
        });
        parent.addView(sb, mb(dp(6)));
    }

    private LinearLayout makeSectionCard(GlassTheme theme) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        card.setBackground(new GlassDrawable(theme, dp(24)).setOpacityScale(0.95f));
        return card;
    }

    private TextView makeSectionTitle(String t, GlassTheme theme) {
        TextView tv = makeText(t, 14.5f, theme.accentColor, true);
        tv.setPadding(dp(2), 0, dp(2), dp(10));
        return tv;
    }

    private TextView makePillBtn(String text, GlassTheme theme, boolean active, View.OnClickListener l) {
        TextView tv = makeText(text, 11.5f, active ? 0xFFFFFFFF : theme.textPrimary, true);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(12), dp(9), dp(12), dp(9));
        tv.setBackground(new GlassDrawable(theme, dp(16))
                .setOpacityScale(active ? 1.85f : 0.72f)
                .setAccentOverride(active ? theme.accentColor : 0));
        tv.setOnClickListener(l);
        return tv;
    }

    private TextView makeText(String s, float sp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        tv.setTypeface(Typeface.create("sans-serif-medium", bold ? Typeface.BOLD : Typeface.NORMAL));
        return tv;
    }

    private LinearLayout.LayoutParams mb(int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = bottom;
        return lp;
    }

    private LinearLayout.LayoutParams w1() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        return lp;
    }

    private int dp(int v) { return Math.round(v * density); }

    private interface IntConsumer { void accept(int v); }
    private interface BoolConsumer { void accept(boolean v); }
}
