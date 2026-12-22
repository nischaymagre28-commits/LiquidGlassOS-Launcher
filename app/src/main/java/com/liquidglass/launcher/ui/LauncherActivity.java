package com.liquidglass.launcher.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup.LayoutParams;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.liquidglass.launcher.core.AppInfo;
import com.liquidglass.launcher.core.AppRepository;
import com.liquidglass.launcher.core.DeviceProfiler;
import com.liquidglass.launcher.core.GlassTheme;
import com.liquidglass.launcher.core.PrefsManager;
import com.liquidglass.launcher.graphics.DepthClockView;
import com.liquidglass.launcher.graphics.GlassDrawable;
import com.liquidglass.launcher.graphics.LiveWallpaperView;
import com.liquidglass.launcher.graphics.TiltSensorManager;
import com.liquidglass.launcher.graphics.WaterDropOverlay;

import java.util.ArrayList;
import java.util.List;

/**
 * Main Home Screen Launcher Activity — HOME SCREEN ONLY (NO App Drawer).
 * All installed apps live directly on smooth Liquid Glass pages with live glass icons,
 * Depth Wallpaper + Depth Clock, Water Drop ripples, floating Glass Dock, Control Panel,
 * Quick Hub, Dial Pad, and Lock Screen companion.
 */
public final class LauncherActivity extends Activity {

    private PrefsManager prefs;
    private DeviceProfiler profiler;
    private AppRepository repo;
    private TiltSensorManager tiltSensor;

    private FrameLayout root;
    private LiveWallpaperView wallpaperView;
    private HomePagerView pager;
    private LinearLayout pageDots;
    private LinearLayout dockContainer;
    private WaterDropOverlay waterDrops;
    private ControlPanelOverlay controlPanel;
    private QuickHubOverlay quickHub;
    private DepthClockView homeClockView;

    private final List<GlassIconView> liveIcons = new ArrayList<>();
    private List<AppInfo> currentDock = new ArrayList<>();
    private List<AppInfo> currentGrid = new ArrayList<>();

    private float density;
    private int topInset = 0;
    private int bottomInset = 0;
    private long lastPrefsVersion = -1L;
    private long startTimeMs = System.currentTimeMillis();
    private boolean isResumed = false;

    private final Handler animHandler = new Handler(Looper.getMainLooper());
    private final Runnable liveIconTick = new Runnable() {
        @Override
        public void run() {
            if (!isResumed) return;
            float t = (System.currentTimeMillis() - startTimeMs) * 0.001f;
            float tx = tiltSensor != null ? tiltSensor.getTiltX() : 0f;
            float ty = tiltSensor != null ? tiltSensor.getTiltY() : 0f;
            if (profiler.allowIconShimmer && prefs.getIconAnim() != PrefsManager.ICON_ANIM_NONE) {
                for (int i = 0; i < liveIcons.size(); i++) {
                    liveIcons.get(i).updateLiveFrame(t, tx, ty);
                }
                animHandler.postDelayed(this, profiler.liveWallpaperFpsMs * 2L);
            }
        }
    };

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            reloadApps();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;
        prefs = new PrefsManager(this);
        profiler = DeviceProfiler.create(this, prefs);
        repo = new AppRepository(this);
        lastPrefsVersion = prefs.getPrefsVersion();

        enableEdgeToEdge();
        buildViewHierarchy();
        registerPackageReceiver();

        tiltSensor = new TiltSensorManager(this);
        tiltSensor.setListener((tx, ty) -> {
            if (wallpaperView != null) wallpaperView.setTilt(tx, ty);
            if (homeClockView != null) homeClockView.setTilt(tx, ty);
        });

        reloadApps();
    }

    private void enableEdgeToEdge() {
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            w.setAttributes(lp);
        }
        w.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    private void buildViewHierarchy() {
        GlassTheme theme = prefs.getTheme();
        root = new FrameLayout(this);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getSystemWindowInsetTop();
            int bot = insets.getSystemWindowInsetBottom();
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets sys = insets.getInsets(WindowInsets.Type.systemBars());
                top = sys.top;
                bot = sys.bottom;
            }
            if (top != topInset || bot != bottomInset) {
                topInset = top;
                bottomInset = bot;
                applyInsets();
            }
            return insets;
        });

        // 1. Live Depth Wallpaper (or transparent to let system wallpaper show)
        wallpaperView = new LiveWallpaperView(this);
        wallpaperView.applyConfig(prefs, profiler.liveWallpaperFpsMs);
        wallpaperView.setVisibility(prefs.isUseSystemWallpaper() ? View.GONE : View.VISIBLE);
        root.addView(wallpaperView, fullMatch());

        // 2. Paged Home Screen (NO App Drawer!)
        pager = new HomePagerView(this);
        pager.setTransitionMode(prefs.getTransition());
        pager.setPageListener(new HomePagerView.PageListener() {
            @Override
            public void onPageScrolled(float continuousPage) {
                int count = Math.max(1, pager.getPageCount() - 1);
                wallpaperView.setScrollOffset(Math.max(0f, Math.min(1f, continuousPage / count)));
            }

            @Override
            public void onPageSelected(int pageIndex) {
                updatePageDots(pageIndex);
                if (prefs.isWaterDropEnabled()) {
                    waterDrops.spawnPageWave(root.getWidth() * 0.5f, root.getHeight() * 0.48f);
                }
            }

            @Override
            public void onSwipeDown() {
                haptic();
                controlPanel.show();
            }

            @Override
            public void onSwipeUp() {
                haptic();
                waterDrops.spawnDrop(root.getWidth() * 0.5f, root.getHeight() * 0.85f, true);
                quickHub.show();
            }

            @Override
            public void onBackgroundTap(float x, float y) {
                waterDrops.spawnDrop(x, y, false);
            }

            @Override
            public void onBackgroundDoubleTap(float x, float y) {
                waterDrops.spawnDrop(x, y, true);
                if (prefs.isDoubleTapLock()) {
                    haptic();
                    startActivity(new Intent(LauncherActivity.this, LockScreenActivity.class));
                }
            }

            @Override
            public void onBackgroundLongPress(float x, float y) {
                haptic();
                waterDrops.spawnDrop(x, y, true);
                showCustomizeMenu();
            }

            @Override
            public void onTouchMoveRipple(float x, float y) {
                waterDrops.spawnDrop(x, y, false);
            }
        });
        root.addView(pager, fullMatch());

        // 3. Bottom Chrome: Glass Page Indicator Pill + Liquid Glass Dock
        LinearLayout bottomWrap = new LinearLayout(this);
        bottomWrap.setOrientation(LinearLayout.VERTICAL);
        bottomWrap.setGravity(Gravity.CENTER_HORIZONTAL);
        bottomWrap.setTag("bottom_wrap");

        pageDots = new LinearLayout(this);
        pageDots.setOrientation(LinearLayout.HORIZONTAL);
        pageDots.setGravity(Gravity.CENTER);
        pageDots.setPadding(dp(12), dp(6), dp(12), dp(6));
        pageDots.setBackground(new GlassDrawable(theme, dp(12)).setOpacityScale(0.65f));
        LinearLayout.LayoutParams dotsLp = new LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        dotsLp.bottomMargin = dp(10);
        bottomWrap.addView(pageDots, dotsLp);

        dockContainer = new LinearLayout(this);
        dockContainer.setOrientation(LinearLayout.HORIZONTAL);
        dockContainer.setGravity(Gravity.CENTER);
        dockContainer.setPadding(dp(10), dp(8), dp(10), dp(8));
        dockContainer.setBackground(new GlassDrawable(theme, dp(30))
                .setOpacityScale(Math.max(0.55f, prefs.getGlassOpacity() / 42f))
                .setShadow(true));
        if (Build.VERSION.SDK_INT >= 31 && profiler.useRenderEffectBlur) {
            dockContainer.setRenderEffect(null);
        }
        LinearLayout.LayoutParams dockLp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        dockLp.setMargins(dp(14), 0, dp(14), dp(10));
        bottomWrap.addView(dockContainer, dockLp);

        FrameLayout.LayoutParams bWrapLp = new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        bWrapLp.gravity = Gravity.BOTTOM;
        root.addView(bottomWrap, bWrapLp);

        // 4. Water Drop Ripple Touch Feedback Layer
        waterDrops = new WaterDropOverlay(this);
        int wpAccent = GlassTheme.accentForWallpaper(prefs.getWallpaperId(), theme, prefs.getCustomAccent());
        waterDrops.configure(prefs.isWaterDropEnabled(), prefs.getWaterDropIntensity(), profiler.maxWaterParticles, wpAccent);
        root.addView(waterDrops, fullMatch());

        // 5. Liquid Glass Control Panel Overlay
        controlPanel = new ControlPanelOverlay(this, prefs, profiler, new ControlPanelOverlay.HostActions() {
            @Override public void onDismissPanel() {}
            @Override public void onOpenDialer() { startActivity(new Intent(LauncherActivity.this, DialerActivity.class)); }
            @Override public void onOpenSettings() { startActivity(new Intent(LauncherActivity.this, SettingsActivity.class)); }
            @Override public void onOpenLockScreen() { startActivity(new Intent(LauncherActivity.this, LockScreenActivity.class)); }
            @Override public void onOpenQuickHub() { quickHub.show(); }
        });
        root.addView(controlPanel, fullMatch());

        // 6. Quick Hub Overlay (Search + Calculator + Notes + Device Specs)
        quickHub = new QuickHubOverlay(this, prefs, profiler, new QuickHubOverlay.Callback() {
            @Override public void onLaunchApp(AppInfo app) { launchApp(app); }
            @Override public void onDismiss() {}
        });
        root.addView(quickHub, fullMatch());

        setContentView(root);
        applyInsets();
    }

    private void applyInsets() {
        View bw = root.findViewWithTag("bottom_wrap");
        if (bw != null) {
            bw.setPadding(0, 0, 0, Math.max(dp(10), bottomInset + dp(4)));
        }
        rebuildHomePages();
    }

    private void reloadApps() {
        int iconPx = Math.round(prefs.getIconSizeDp() * density * 1.35f);
        repo.loadApps(prefs, iconPx, (dock, grid) -> {
            currentDock = dock;
            currentGrid = grid;
            if (quickHub != null) quickHub.setApps(dock, grid);
            rebuildDock();
            rebuildHomePages();
        });
    }

    private void rebuildDock() {
        GlassTheme theme = prefs.getTheme();
        dockContainer.setVisibility(prefs.isShowDock() ? View.VISIBLE : View.GONE);
        dockContainer.setBackground(new GlassDrawable(theme, dp(30))
                .setOpacityScale(Math.max(0.55f, prefs.getGlassOpacity() / 42f))
                .setShadow(true));
        dockContainer.removeAllViews();

        int iconSize = dp(Math.min(60, prefs.getIconSizeDp()));
        for (AppInfo app : currentDock) {
            GlassIconView iv = new GlassIconView(this, app, iconSize,
                    prefs.getIconShape(), theme, false, prefs.getIconAnim());
            iv.setOnClickListener(v -> {
                spawnRippleFromView(v, false);
                launchApp(app);
            });
            iv.setOnLongClickListener(v -> {
                haptic();
                showAppOptions(app, true);
                return true;
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            dockContainer.addView(iv, lp);
            liveIcons.add(iv);
        }
    }

    private void rebuildHomePages() {
        if (pager == null) return;
        GlassTheme theme = prefs.getTheme();
        int wpAccent = GlassTheme.accentForWallpaper(prefs.getWallpaperId(), theme, prefs.getCustomAccent());
        int cols = prefs.getGridColumns();
        int rows = prefs.getGridRows();
        int iconSize = dp(prefs.getIconSizeDp());
        int shape = prefs.getIconShape();
        int animMode = prefs.getIconAnim();
        boolean showLabels = prefs.isShowLabels();

        int prevPage = pager.getCurrentPage();
        pager.removeAllViews();
        // Keep dock icons registered in liveIcons
        List<GlassIconView> dockIcons = new ArrayList<>();
        for (int i = 0; i < dockContainer.getChildCount(); i++) {
            View c = dockContainer.getChildAt(i);
            if (c instanceof GlassIconView) dockIcons.add((GlassIconView) c);
        }
        liveIcons.clear();
        liveIcons.addAll(dockIcons);

        int topPad = Math.max(dp(36), topInset + dp(12));
        int botPad = Math.max(dp(118), bottomInset + (prefs.isShowDock() ? dp(126) : dp(46)));

        int idx = 0;
        // Page 1: Depth Clock + Liquid Glass Search/Control Pill + First 8–12 apps!
        LinearLayout page1 = new LinearLayout(this);
        page1.setOrientation(LinearLayout.VERTICAL);
        page1.setPadding(dp(14), topPad, dp(14), botPad);

        homeClockView = new DepthClockView(this);
        homeClockView.setLockScreenMode(false);
        homeClockView.applyConfig(prefs);
        homeClockView.setOnClickListener(v -> startActivity(new Intent(this, LockScreenActivity.class)));
        page1.addView(homeClockView, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // Glass Search / Quick Status Pill
        if (prefs.isShowSearchPill()) {
            LinearLayout pill = new LinearLayout(this);
            pill.setOrientation(LinearLayout.HORIZONTAL);
            pill.setGravity(Gravity.CENTER_VERTICAL);
            pill.setPadding(dp(14), dp(9), dp(14), dp(9));
            pill.setBackground(new GlassDrawable(theme, dp(22))
                    .setOpacityScale(Math.max(0.55f, prefs.getGlassOpacity() / 46f))
                    .setAccentOverride(wpAccent));

            TextView searchLbl = new TextView(this);
            searchLbl.setText("⌕  Search • Notes • Calc");
            searchLbl.setTextColor(theme.textPrimary);
            searchLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            searchLbl.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            pill.addView(searchLbl, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

            TextView bat = new TextView(this);
            bat.setText(getBatteryShort() + "  •  Panel");
            bat.setTextColor(wpAccent);
            bat.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            bat.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            bat.setOnClickListener(v -> {
                haptic();
                controlPanel.show();
            });
            pill.addView(bat);
            pill.setOnClickListener(v -> {
                spawnRippleFromView(v, false);
                quickHub.show();
            });

            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            pp.setMargins(dp(4), dp(6), dp(4), dp(12));
            page1.addView(pill, pp);
        }

        // First page app grid (leaves generous sky space for the Depth Clock!)
        int page1Rows = Math.max(2, rows - 2);
        int page1Cap = cols * page1Rows;
        GridLayout g1 = createAppGrid(cols, page1Rows);
        int added = 0;
        while (idx < currentGrid.size() && added < page1Cap) {
            addIconToGrid(g1, currentGrid.get(idx++), iconSize, shape, theme, showLabels, animMode);
            added++;
        }
        page1.addView(g1, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        pager.addView(page1);

        // Remaining Home Screen Pages (all installed apps placed cleanly — NO App Drawer!)
        int perPage = cols * rows;
        while (idx < currentGrid.size()) {
            LinearLayout page = new LinearLayout(this);
            page.setOrientation(LinearLayout.VERTICAL);
            page.setPadding(dp(14), topPad + dp(8), dp(14), botPad);
            GridLayout grid = createAppGrid(cols, rows);
            int c = 0;
            while (idx < currentGrid.size() && c < perPage) {
                addIconToGrid(grid, currentGrid.get(idx++), iconSize, shape, theme, showLabels, animMode);
                c++;
            }
            page.addView(grid, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
            pager.addView(page);
        }

        int targetPage = Math.max(0, Math.min(pager.getPageCount() - 1, prevPage));
        pager.snapToPage(targetPage, false);
        updatePageDots(targetPage);
    }

    private GridLayout createAppGrid(int cols, int rows) {
        GridLayout g = new GridLayout(this);
        g.setColumnCount(cols);
        g.setRowCount(rows);
        return g;
    }

    private void addIconToGrid(GridLayout grid, AppInfo app, int iconSize, int shape,
                               GlassTheme theme, boolean showLabels, int animMode) {
        GlassIconView iv = new GlassIconView(this, app, iconSize, shape, theme, showLabels, animMode);
        iv.setOnClickListener(v -> {
            spawnRippleFromView(v, false);
            launchApp(app);
        });
        iv.setOnLongClickListener(v -> {
            haptic();
            showAppOptions(app, false);
            return true;
        });
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = 0;
        lp.height = LayoutParams.WRAP_CONTENT;
        lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        lp.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        lp.topMargin = dp(6);
        lp.bottomMargin = dp(8);
        grid.addView(iv, lp);
        liveIcons.add(iv);
    }

    private void updatePageDots(int active) {
        if (pageDots == null) return;
        int count = pager.getPageCount();
        pageDots.setVisibility(count <= 1 ? View.INVISIBLE : View.VISIBLE);
        GlassTheme theme = prefs.getTheme();
        int wpAccent = GlassTheme.accentForWallpaper(prefs.getWallpaperId(), theme, prefs.getCustomAccent());
        pageDots.removeAllViews();
        for (int i = 0; i < count; i++) {
            View dot = new View(this);
            boolean sel = i == active;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(sel ? 20 : 7), dp(7));
            lp.setMargins(dp(4), 0, dp(4), 0);
            dot.setBackground(new GlassDrawable(theme, dp(4))
                    .setOpacityScale(sel ? 2.5f : 0.7f)
                    .setAccentOverride(sel ? wpAccent : 0xFFFFFFFF));
            final int target = i;
            dot.setOnClickListener(v -> pager.snapToPage(target, true));
            pageDots.addView(dot, lp);
        }
    }

    private void launchApp(AppInfo app) {
        if (app == null) return;
        try {
            if (app.isBuiltin) {
                switch (app.key) {
                    case AppInfo.BUILTIN_DIALER:
                        startActivity(new Intent(this, DialerActivity.class));
                        return;
                    case AppInfo.BUILTIN_SETTINGS:
                        startActivity(new Intent(this, SettingsActivity.class));
                        return;
                    case AppInfo.BUILTIN_LOCK:
                        startActivity(new Intent(this, LockScreenActivity.class));
                        return;
                    case AppInfo.BUILTIN_PANEL:
                        controlPanel.show();
                        return;
                }
            }
            if (app.component != null) {
                Intent intent = new Intent(Intent.ACTION_MAIN);
                intent.addCategory(Intent.CATEGORY_LAUNCHER);
                intent.setComponent(app.component);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                startActivity(intent);
            }
        } catch (Throwable e) {
            Toast.makeText(this, "Could not open " + app.label, Toast.LENGTH_SHORT).show();
        }
    }

    private void showCustomizeMenu() {
        String[] items = {
                "🎨  Themes & Liquid Glass Style",
                "🌌  Wallpaper & Matching Depth Clock",
                "💧  Page Transitions & Water Drops",
                "🎛  Open Control Panel",
                "☎  Open Glass Dial Pad",
                "🔒  Preview Lock Screen",
                "⌕  Search • Notes • Calculator",
                "🏠  Set as Default Home Launcher",
                "⚙  All LiquidGlass Settings"
        };
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Customize LiquidGlass OS")
                .setItems(items, (d, which) -> {
                    switch (which) {
                        case 0:
                        case 1:
                        case 2:
                        case 8:
                            startActivity(new Intent(this, SettingsActivity.class));
                            break;
                        case 3:
                            controlPanel.show();
                            break;
                        case 4:
                            startActivity(new Intent(this, DialerActivity.class));
                            break;
                        case 5:
                            startActivity(new Intent(this, LockScreenActivity.class));
                            break;
                        case 6:
                            quickHub.show();
                            break;
                        case 7:
                            openHomeRoleSettings();
                            break;
                    }
                }).show();
    }

    private void showAppOptions(AppInfo app, boolean inDock) {
        List<String> opts = new ArrayList<>();
        opts.add("Open " + app.label);
        opts.add(inDock ? "Remove from Glass Dock" : "Pin to Glass Dock");
        if (!inDock) {
            opts.add("Move Earlier (Left)");
            opts.add("Move Later (Right)");
        }
        if (!app.isBuiltin) {
            opts.add("App Info");
            opts.add("Hide from Home Screen");
            opts.add("Uninstall");
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(app.label)
                .setItems(opts.toArray(new String[0]), (d, which) -> {
                    String sel = opts.get(which);
                    if (sel.startsWith("Open ")) {
                        launchApp(app);
                    } else if (sel.equals("Pin to Glass Dock")) {
                        List<String> dockKeys = extractKeys(currentDock);
                        if (!dockKeys.contains(app.key)) {
                            if (dockKeys.size() >= 4) dockKeys.remove(dockKeys.size() - 1);
                            dockKeys.add(app.key);
                            prefs.setDockApps(dockKeys);
                            reloadApps();
                        }
                    } else if (sel.equals("Remove from Glass Dock")) {
                        List<String> dockKeys = extractKeys(currentDock);
                        dockKeys.remove(app.key);
                        prefs.setDockApps(dockKeys);
                        reloadApps();
                    } else if (sel.startsWith("Move Earlier")) {
                        moveAppInOrder(app, -1);
                    } else if (sel.startsWith("Move Later")) {
                        moveAppInOrder(app, 1);
                    } else if (sel.equals("App Info")) {
                        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + app.packageName));
                        startActivity(i);
                    } else if (sel.startsWith("Hide ")) {
                        prefs.setHiddenApp(app.packageName, true);
                        reloadApps();
                    } else if (sel.equals("Uninstall")) {
                        Intent i = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + app.packageName));
                        startActivity(i);
                    }
                }).show();
    }

    private void moveAppInOrder(AppInfo app, int delta) {
        List<AppInfo> all = new ArrayList<>();
        all.addAll(currentDock);
        all.addAll(currentGrid);
        int i = -1;
        for (int k = 0; k < all.size(); k++) {
            if (all.get(k).key.equals(app.key)) { i = k; break; }
        }
        int j = i + delta;
        if (i >= 0 && j >= 0 && j < all.size()) {
            AppInfo tmp = all.get(i);
            all.set(i, all.get(j));
            all.set(j, tmp);
            prefs.setAppOrder(extractKeys(all));
            reloadApps();
        }
    }

    private List<String> extractKeys(List<AppInfo> list) {
        List<String> keys = new ArrayList<>();
        for (AppInfo a : list) keys.add(a.key);
        return keys;
    }

    private void openHomeRoleSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (Throwable e) {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_HOME);
            i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        }
    }

    private void spawnRippleFromView(View v, boolean big) {
        if (waterDrops == null) return;
        int[] loc = new int[2];
        v.getLocationOnScreen(loc);
        waterDrops.spawnDrop(loc[0] + v.getWidth() * 0.5f, loc[1] + v.getHeight() * 0.5f, big);
    }

    private void haptic() {
        if (prefs.isHapticsEnabled() && root != null) {
            root.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        }
    }

    private String getBatteryShort() {
        try {
            BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
            int pct = bm != null ? bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) : 100;
            return pct + "%";
        } catch (Throwable e) {
            return "100%";
        }
    }

    private void refreshThemeAndConfig() {
        profiler = DeviceProfiler.create(this, prefs);
        GlassTheme theme = prefs.getTheme();
        int wpAccent = GlassTheme.accentForWallpaper(prefs.getWallpaperId(), theme, prefs.getCustomAccent());
        wallpaperView.applyConfig(prefs, profiler.liveWallpaperFpsMs);
        wallpaperView.setVisibility(prefs.isUseSystemWallpaper() ? View.GONE : View.VISIBLE);
        pager.setTransitionMode(prefs.getTransition());
        waterDrops.configure(prefs.isWaterDropEnabled(), prefs.getWaterDropIntensity(), profiler.maxWaterParticles, wpAccent);
        reloadApps();
    }

    @Override
    protected void onResume() {
        super.onResume();
        isResumed = true;
        if (prefs.getPrefsVersion() != lastPrefsVersion) {
            lastPrefsVersion = prefs.getPrefsVersion();
            refreshThemeAndConfig();
        }
        if (wallpaperView != null) wallpaperView.setAnimating(!prefs.isUseSystemWallpaper());
        if (profiler.allowGyroTilt && tiltSensor != null) tiltSensor.start();
        animHandler.removeCallbacks(liveIconTick);
        animHandler.post(liveIconTick);
    }

    @Override
    protected void onPause() {
        isResumed = false;
        animHandler.removeCallbacks(liveIconTick);
        if (tiltSensor != null) tiltSensor.stop();
        if (wallpaperView != null) wallpaperView.setAnimating(false);
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (controlPanel != null && controlPanel.getVisibility() == View.VISIBLE) {
            controlPanel.hide();
        } else if (quickHub != null && quickHub.getVisibility() == View.VISIBLE) {
            quickHub.hide();
        } else if (pager != null && pager.getCurrentPage() != 0) {
            pager.snapToPage(0, true);
        }
        // Home Launcher stays alive on back press!
    }

    @Override
    protected void onDestroy() {
        try { unregisterReceiver(packageReceiver); } catch (Throwable ignored) {}
        repo.shutdown();
        super.onDestroy();
    }

    private void registerPackageReceiver() {
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(packageReceiver, f, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(packageReceiver, f);
        }
    }

    private FrameLayout.LayoutParams fullMatch() {
        return new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
    }

    private int dp(int v) { return Math.round(v * density); }
}
