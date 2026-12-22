package com.liquidglass.launcher.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.os.Build;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.liquidglass.launcher.core.AppInfo;
import com.liquidglass.launcher.core.DeviceProfiler;
import com.liquidglass.launcher.core.GlassTheme;
import com.liquidglass.launcher.core.PrefsManager;
import com.liquidglass.launcher.graphics.GlassDrawable;

import java.util.ArrayList;
import java.util.List;

/**
 * Transparent Liquid Glass Quick Hub (opened via Search Pill or Swipe-Up — NOT an app drawer!).
 * Contains instant search, quick Glass Notes, transparent Calculator, and live Device Stats card.
 */
public final class QuickHubOverlay extends FrameLayout {

    public interface Callback {
        void onLaunchApp(AppInfo app);
        void onDismiss();
    }

    private final PrefsManager prefs;
    private final DeviceProfiler profiler;
    private final Callback callback;
    private final float density;
    private final LinearLayout content;
    private List<AppInfo> allApps = new ArrayList<>();
    private GridLayout resultsGrid;

    public QuickHubOverlay(Context context, PrefsManager prefs, DeviceProfiler profiler, Callback callback) {
        super(context);
        this.prefs = prefs;
        this.profiler = profiler;
        this.callback = callback;
        this.density = context.getResources().getDisplayMetrics().density;

        setClickable(true);
        setFocusable(true);
        setOnClickListener(v -> hide());

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(false);
        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(48), dp(16), dp(36));
        scroll.addView(content, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        setVisibility(GONE);
    }

    public void setApps(List<AppInfo> dock, List<AppInfo> grid) {
        allApps = new ArrayList<>();
        allApps.addAll(dock);
        allApps.addAll(grid);
    }

    public void show() {
        rebuild();
        setVisibility(VISIBLE);
        setAlpha(0f);
        content.setTranslationY(dp(40));
        animate().alpha(1f).setDuration(200).start();
        content.animate().translationY(0f).setDuration(260).start();
    }

    public void hide() {
        if (getVisibility() != VISIBLE) return;
        animate().alpha(0f).setDuration(180).withEndAction(() -> {
            setVisibility(GONE);
            if (callback != null) callback.onDismiss();
        }).start();
    }

    private void rebuild() {
        GlassTheme theme = prefs.getTheme();
        setBackgroundColor(GlassTheme.withAlpha(theme.panelDimColor, Math.min(185, Color.alpha(theme.panelDimColor) + 85)));
        content.removeAllViews();

        // Header
        LinearLayout header = new LinearLayout(getContext());
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text("Glass Search & Hub", 19f, theme.textPrimary, true);
        header.addView(title, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        TextView close = text("Close  ✕", 13f, theme.accentColor, true);
        close.setPadding(dp(12), dp(6), dp(12), dp(6));
        close.setBackground(new GlassDrawable(theme, dp(14)).setOpacityScale(0.9f));
        close.setOnClickListener(v -> hide());
        header.addView(close);
        content.addView(header, lpBottom(dp(12)));

        // Glass search input
        EditText search = new EditText(getContext());
        search.setHint("Search any app on this phone…");
        search.setHintTextColor(GlassTheme.withAlpha(theme.textSecondary, 165));
        search.setTextColor(theme.textPrimary);
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        search.setSingleLine(true);
        search.setPadding(dp(18), dp(13), dp(18), dp(13));
        search.setBackground(new GlassDrawable(theme, dp(22)).setOpacityScale(1.1f));
        content.addView(search, lpBottom(dp(12)));

        resultsGrid = new GridLayout(getContext());
        resultsGrid.setColumnCount(4);
        content.addView(resultsGrid, lpBottom(dp(16)));
        populateResults("", theme);

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                populateResults(s.toString().trim().toLowerCase(), theme);
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        // Device Specs Glass Card
        LinearLayout devCard = new LinearLayout(getContext());
        devCard.setOrientation(LinearLayout.VERTICAL);
        devCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        devCard.setBackground(new GlassDrawable(theme, dp(22)).setOpacityScale(0.92f));
        devCard.addView(text("Device Status • " + profiler.deviceLabel, 13f, theme.accentColor, true));
        BatteryManager bm = (BatteryManager) getContext().getSystemService(Context.BATTERY_SERVICE);
        int bat = bm != null ? bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) : 100;
        devCard.addView(text("Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")  •  "
                + profiler.getRamString() + "  •  " + Math.round(profiler.maxRefreshHz) + " Hz", 11.5f, theme.textPrimary, false));
        devCard.addView(text("Battery: " + bat + "%  •  Profile: " + profiler.activeProfileName, 11.5f, theme.textSecondary, false));
        content.addView(devCard, lpBottom(dp(14)));

        // Glass Quick Notes
        LinearLayout noteCard = new LinearLayout(getContext());
        noteCard.setOrientation(LinearLayout.VERTICAL);
        noteCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        noteCard.setBackground(new GlassDrawable(theme, dp(22)).setOpacityScale(0.9f));
        noteCard.addView(text("Quick Glass Note", 13f, theme.textPrimary, true));
        EditText noteInput = new EditText(getContext());
        noteInput.setHint("Write a quick note… (auto-saved)");
        noteInput.setText(prefs.getQuickNote());
        noteInput.setHintTextColor(GlassTheme.withAlpha(theme.textSecondary, 140));
        noteInput.setTextColor(theme.textPrimary);
        noteInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        noteInput.setBackgroundColor(Color.TRANSPARENT);
        noteInput.setMinLines(2);
        noteInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                prefs.setQuickNote(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        noteCard.addView(noteInput);
        content.addView(noteCard, lpBottom(dp(14)));

        // Embedded Glass Calculator
        content.addView(text("Liquid Glass Calculator", 13f, theme.textPrimary, true), lpBottom(dp(6)));
        content.addView(new GlassCalculatorView(getContext(), theme), lpBottom(dp(16)));
    }

    private void populateResults(String query, GlassTheme theme) {
        resultsGrid.removeAllViews();
        int shown = 0;
        for (AppInfo app : allApps) {
            if (!query.isEmpty() && !app.label.toLowerCase().contains(query)) continue;
            if (query.isEmpty() && shown >= 8) break;
            if (shown >= 12) break;
            GlassIconView iv = new GlassIconView(getContext(), app, dp(48),
                    prefs.getIconShape(), theme, true, PrefsManager.ICON_ANIM_NONE);
            iv.setOnClickListener(v -> {
                hide();
                callback.onLaunchApp(app);
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.height = LayoutParams.WRAP_CONTENT;
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            lp.setMargins(dp(2), dp(4), dp(2), dp(4));
            resultsGrid.addView(iv, lp);
            shown++;
        }
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView tv = new TextView(getContext());
        tv.setText(s);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        tv.setTypeface(Typeface.create("sans-serif-medium", bold ? Typeface.BOLD : Typeface.NORMAL));
        return tv;
    }

    private LinearLayout.LayoutParams lpBottom(int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = b;
        return lp;
    }

    private int dp(int v) { return Math.round(v * density); }
}
