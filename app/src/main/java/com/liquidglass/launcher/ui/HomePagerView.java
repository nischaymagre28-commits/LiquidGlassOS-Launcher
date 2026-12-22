package com.liquidglass.launcher.ui;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.Scroller;
import android.view.animation.DecelerateInterpolator;

import com.liquidglass.launcher.core.PrefsManager;

/**
 * Ultra-smooth horizontal home screen pager with ZERO App Drawer.
 * Features 8 liquid glass page transition effects:
 * Water Drop Wave, Liquid Morph, Glass Parallax, Depth Zoom, Crystal Cube, Frosted Cylinder, Soft Fade, Card Flip.
 */
public final class HomePagerView extends ViewGroup {

    public interface PageListener {
        void onPageScrolled(float continuousPage);
        void onPageSelected(int pageIndex);
        void onSwipeDown();
        void onSwipeUp();
        void onBackgroundTap(float x, float y);
        void onBackgroundDoubleTap(float x, float y);
        void onBackgroundLongPress(float x, float y);
        void onTouchMoveRipple(float x, float y);
    }

    private final Scroller scroller;
    private final int touchSlop;
    private final int minFlingVelocity;
    private VelocityTracker velocityTracker;
    private PageListener listener;

    private int transitionMode = PrefsManager.TRANS_WATER_DROP;
    private int currentPage = 0;
    private float downX, downY, lastX, lastY;
    private boolean dragging = false;
    private boolean verticalHandled = false;
    private long lastTapTime = 0L;
    private float lastTapX = 0f, lastTapY = 0f;
    private boolean movedSignificantly = false;
    private boolean longPressFired = false;

    private final Runnable longPressRunnable = () -> {
        if (!dragging && !verticalHandled && !movedSignificantly && listener != null) {
            longPressFired = true;
            listener.onBackgroundLongPress(downX, downY);
        }
    };

    public HomePagerView(Context context) {
        super(context);
        scroller = new Scroller(context, new DecelerateInterpolator(1.65f));
        ViewConfiguration vc = ViewConfiguration.get(context);
        touchSlop = vc.getScaledTouchSlop();
        minFlingVelocity = vc.getScaledMinimumFlingVelocity();
        setClipChildren(false);
        setClipToPadding(false);
    }

    public void setPageListener(PageListener listener) {
        this.listener = listener;
    }

    public void setTransitionMode(int mode) {
        this.transitionMode = mode;
        applyTransitions();
    }

    public int getCurrentPage() {
        return currentPage;
    }

    public int getPageCount() {
        return getChildCount();
    }

    public void snapToPage(int page, boolean animate) {
        if (getChildCount() == 0) return;
        page = Math.max(0, Math.min(getChildCount() - 1, page));
        int w = getWidth();
        if (w <= 0) {
            currentPage = page;
            return;
        }
        int targetX = page * w;
        int dx = targetX - getScrollX();
        currentPage = page;
        if (animate && Math.abs(dx) > 0) {
            scroller.startScroll(getScrollX(), 0, dx, 0, Math.min(480, Math.max(240, Math.abs(dx) / 2 + 180)));
            invalidate();
        } else {
            scroller.forceFinished(true);
            scrollTo(targetX, 0);
            applyTransitions();
        }
        if (listener != null) {
            listener.onPageSelected(currentPage);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);
        setMeasuredDimension(w, h);
        int childW = MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY);
        int childH = MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY);
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).measure(childW, childH);
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l;
        int h = b - t;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            child.layout(i * w, 0, (i + 1) * w, h);
        }
        if (getChildCount() > 0 && currentPage >= getChildCount()) {
            currentPage = getChildCount() - 1;
        }
        scrollTo(currentPage * w, 0);
        applyTransitions();
    }

    @Override
    public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(scroller.getCurrX(), 0);
            applyTransitions();
            postInvalidateOnAnimation();
        }
    }

    private void applyTransitions() {
        int w = getWidth();
        int count = getChildCount();
        if (w <= 0 || count == 0) return;
        float scrollX = getScrollX();
        float continuous = scrollX / w;

        if (listener != null) {
            listener.onPageScrolled(continuous);
        }

        float density = getResources().getDisplayMetrics().density;
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            float offset = i - continuous; // 0 = center, -1 = left, +1 = right
            float abs = Math.abs(offset);

            child.setCameraDistance(1600f * density);
            child.setPivotX(w * 0.5f);
            child.setPivotY(getHeight() * 0.5f);
            child.setRotation(0f);
            child.setRotationX(0f);
            child.setRotationY(0f);
            child.setScaleX(1f);
            child.setScaleY(1f);
            child.setTranslationX(0f);
            child.setTranslationY(0f);
            child.setAlpha(1f);

            if (abs > 1.3f) {
                child.setAlpha(0f);
                continue;
            }

            switch (transitionMode) {
                case PrefsManager.TRANS_WATER_DROP: {
                    float scale = 1f - abs * 0.14f;
                    child.setScaleX(scale);
                    child.setScaleY(scale - (float) Math.sin(abs * Math.PI) * 0.04f);
                    child.setTranslationY((float) Math.sin(offset * Math.PI) * 16f * density);
                    child.setAlpha(Math.max(0f, 1f - abs * 0.42f));
                    break;
                }
                case PrefsManager.TRANS_LIQUID: {
                    float squish = 1f - (float) Math.sin(abs * Math.PI) * 0.10f;
                    child.setScaleX(squish + abs * 0.06f);
                    child.setScaleY(1f - abs * 0.18f);
                    child.setRotationY(-offset * 16f);
                    child.setAlpha(Math.max(0f, 1f - abs * 0.35f));
                    break;
                }
                case PrefsManager.TRANS_PARALLAX: {
                    child.setTranslationX(-offset * w * 0.18f);
                    child.setScaleX(1f - abs * 0.06f);
                    child.setScaleY(1f - abs * 0.06f);
                    child.setAlpha(Math.max(0f, 1f - abs * 0.22f));
                    break;
                }
                case PrefsManager.TRANS_DEPTH_ZOOM: {
                    float z = 1f - abs * 0.26f;
                    child.setScaleX(z);
                    child.setScaleY(z);
                    child.setTranslationX(-offset * w * 0.32f);
                    child.setAlpha(Math.max(0f, 1f - abs * 0.72f));
                    break;
                }
                case PrefsManager.TRANS_CUBE: {
                    child.setPivotX(offset < 0 ? w : 0f);
                    child.setRotationY(offset * 52f);
                    child.setAlpha(Math.max(0f, 1f - abs * 0.28f));
                    break;
                }
                case PrefsManager.TRANS_CYLINDER: {
                    child.setPivotX(w * 0.5f);
                    child.setRotationY(-offset * 38f);
                    child.setScaleX(1f - abs * 0.10f);
                    child.setScaleY(1f - abs * 0.10f);
                    child.setAlpha(Math.max(0f, 1f - abs * 0.36f));
                    break;
                }
                case PrefsManager.TRANS_FADE_BLUR: {
                    child.setTranslationX(-offset * w * 0.45f);
                    child.setScaleX(1f + abs * 0.08f);
                    child.setScaleY(1f + abs * 0.08f);
                    child.setAlpha(Math.max(0f, 1f - abs * 1.15f));
                    break;
                }
                case PrefsManager.TRANS_FLIP: {
                    child.setRotationY(-offset * 68f);
                    child.setScaleX(1f - abs * 0.15f);
                    child.setScaleY(1f - abs * 0.15f);
                    child.setAlpha(abs > 0.8f ? 0f : 1f - abs * 0.4f);
                    break;
                }
            }
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_MOVE && (dragging || verticalHandled)) {
            return true;
        }
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = ev.getX();
                downY = lastY = ev.getY();
                dragging = false;
                verticalHandled = false;
                movedSignificantly = false;
                longPressFired = false;
                if (!scroller.isFinished()) {
                    scroller.abortAnimation();
                }
                initTracker(ev);
                break;
            case MotionEvent.ACTION_MOVE: {
                float dx = Math.abs(ev.getX() - downX);
                float dy = Math.abs(ev.getY() - downY);
                if (dx > touchSlop && dx > dy * 1.1f) {
                    dragging = true;
                    movedSignificantly = true;
                    removeCallbacks(longPressRunnable);
                    return true;
                } else if (dy > touchSlop * 1.8f && dy > dx * 1.4f) {
                    verticalHandled = true;
                    movedSignificantly = true;
                    removeCallbacks(longPressRunnable);
                    return true;
                }
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPressRunnable);
                recycleTracker();
                break;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        initTracker(ev);
        velocityTracker.addMovement(ev);

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = ev.getX();
                downY = lastY = ev.getY();
                dragging = false;
                verticalHandled = false;
                movedSignificantly = false;
                longPressFired = false;
                postDelayed(longPressRunnable, ViewConfiguration.getLongPressTimeout());
                return true;

            case MotionEvent.ACTION_MOVE: {
                float x = ev.getX();
                float y = ev.getY();
                float dxTotal = x - downX;
                float dyTotal = y - downY;

                if (listener != null && Math.hypot(x - lastX, y - lastY) > 28f) {
                    listener.onTouchMoveRipple(x, y);
                }

                if (!dragging && !verticalHandled) {
                    if (Math.abs(dxTotal) > touchSlop && Math.abs(dxTotal) > Math.abs(dyTotal) * 1.05f) {
                        dragging = true;
                        movedSignificantly = true;
                        removeCallbacks(longPressRunnable);
                    } else if (Math.abs(dyTotal) > touchSlop * 2.1f && Math.abs(dyTotal) > Math.abs(dxTotal) * 1.4f) {
                        verticalHandled = true;
                        movedSignificantly = true;
                        removeCallbacks(longPressRunnable);
                    }
                }

                if (dragging) {
                    int w = getWidth();
                    int maxScroll = Math.max(0, (getChildCount() - 1) * w);
                    float nextX = getScrollX() + (lastX - x);
                    // Elastic rubber-band overscroll
                    if (nextX < 0) nextX = getScrollX() + (lastX - x) * 0.32f;
                    else if (nextX > maxScroll) nextX = getScrollX() + (lastX - x) * 0.32f;
                    scrollTo(Math.round(nextX), 0);
                    applyTransitions();
                } else if (verticalHandled) {
                    if (dyTotal > touchSlop * 4.2f && listener != null) {
                        verticalHandled = false;
                        listener.onSwipeDown();
                        return true;
                    } else if (dyTotal < -touchSlop * 4.5f && listener != null) {
                        verticalHandled = false;
                        listener.onSwipeUp();
                        return true;
                    }
                }
                lastX = x;
                lastY = y;
                return true;
            }

            case MotionEvent.ACTION_UP:
                removeCallbacks(longPressRunnable);
                if (dragging) {
                    velocityTracker.computeCurrentVelocity(1000);
                    float vx = velocityTracker.getXVelocity();
                    int w = Math.max(1, getWidth());
                    int target = currentPage;
                    if (vx < -minFlingVelocity * 3 && currentPage < getChildCount() - 1) {
                        target = currentPage + 1;
                    } else if (vx > minFlingVelocity * 3 && currentPage > 0) {
                        target = currentPage - 1;
                    } else {
                        target = Math.round((float) getScrollX() / w);
                    }
                    snapToPage(target, true);
                } else if (!longPressFired && !movedSignificantly) {
                    long now = System.currentTimeMillis();
                    if (now - lastTapTime < 310 && Math.hypot(ev.getX() - lastTapX, ev.getY() - lastTapY) < 90f) {
                        lastTapTime = 0L;
                        if (listener != null) listener.onBackgroundDoubleTap(ev.getX(), ev.getY());
                    } else {
                        lastTapTime = now;
                        lastTapX = ev.getX();
                        lastTapY = ev.getY();
                        if (listener != null) listener.onBackgroundTap(ev.getX(), ev.getY());
                    }
                }
                dragging = false;
                verticalHandled = false;
                recycleTracker();
                return true;

            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPressRunnable);
                if (dragging) snapToPage(currentPage, true);
                dragging = false;
                verticalHandled = false;
                recycleTracker();
                return true;
        }
        return super.onTouchEvent(ev);
    }

    private void initTracker(MotionEvent ev) {
        if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
        velocityTracker.addMovement(ev);
    }

    private void recycleTracker() {
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
    }
}
