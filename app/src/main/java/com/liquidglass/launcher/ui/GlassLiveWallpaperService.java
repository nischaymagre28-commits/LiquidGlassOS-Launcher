package com.liquidglass.launcher.ui;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

import com.liquidglass.launcher.core.PrefsManager;
import com.liquidglass.launcher.graphics.LiveWallpaperView;

import java.io.File;

/**
 * Official Android Live Wallpaper Service.
 * When applied from Settings, the REAL Android Lock Screen & Home Screen both display
 * the exact same animated Liquid Glass Depth wallpaper!
 */
public final class GlassLiveWallpaperService extends WallpaperService {

    @Override
    public Engine onCreateEngine() {
        return new LiquidEngine();
    }

    private final class LiquidEngine extends Engine {
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rect = new RectF();
        private final PrefsManager prefs = new PrefsManager(GlassLiveWallpaperService.this);
        private final long startMs = System.currentTimeMillis();

        private boolean visible = false;
        private float xOffset = 0.5f;
        private String loadedPath = "";
        private Bitmap customBmp = null;

        private final Runnable drawTask = new Runnable() {
            @Override
            public void run() {
                drawFrame();
                if (visible) {
                    handler.postDelayed(this, 24);
                }
            }
        };

        @Override
        public void onVisibilityChanged(boolean visible) {
            this.visible = visible;
            handler.removeCallbacks(drawTask);
            if (visible) {
                refreshCustomBitmap();
                handler.post(drawTask);
            }
        }

        @Override
        public void onOffsetsChanged(float xOffset, float yOffset, float xOffsetStep, float yOffsetStep, int xPixelOffset, int yPixelOffset) {
            this.xOffset = xOffset;
        }

        @Override
        public void onSurfaceDestroyed(SurfaceHolder holder) {
            visible = false;
            handler.removeCallbacks(drawTask);
            super.onSurfaceDestroyed(holder);
        }

        private void refreshCustomBitmap() {
            String p = prefs.getCustomWallpaperPath();
            if (prefs.getWallpaperId() == PrefsManager.WALLPAPER_CUSTOM && p != null && !p.equals(loadedPath)) {
                loadedPath = p;
                customBmp = null;
                File f = new File(p);
                if (f.exists()) {
                    try {
                        BitmapFactory.Options opts = new BitmapFactory.Options();
                        opts.inSampleSize = 2;
                        customBmp = BitmapFactory.decodeFile(p, opts);
                    } catch (Throwable ignored) {}
                }
            }
        }

        private void drawFrame() {
            SurfaceHolder holder = getSurfaceHolder();
            Canvas c = null;
            try {
                c = holder.lockCanvas();
                if (c != null) {
                    float t = (System.currentTimeMillis() - startMs) * 0.001f;
                    LiveWallpaperView.drawScene(c, c.getWidth(), c.getHeight(), t,
                            xOffset, 0f, 0f, prefs.getWallpaperId(), customBmp, true,
                            paint, rimPaint, path, rect);
                }
            } catch (Throwable ignored) {
            } finally {
                if (c != null) {
                    try { holder.unlockCanvasAndPost(c); } catch (Throwable ignored) {}
                }
            }
        }
    }
}
