package com.liquidglass.launcher.graphics;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

/**
 * Low-pass filtered accelerometer listener driving subtle 3D parallax wallpaper depth
 * and live Liquid Glass icon specular reflections without draining battery.
 */
public final class TiltSensorManager implements SensorEventListener {

    public interface Listener {
        void onTilt(float normX, float normY); // -1..1
    }

    private final SensorManager sm;
    private final Sensor sensor;
    private Listener listener;
    private float smoothX = 0f;
    private float smoothY = 0f;
    private boolean registered = false;

    public TiltSensorManager(Context ctx) {
        sm = (SensorManager) ctx.getApplicationContext().getSystemService(Context.SENSOR_SERVICE);
        sensor = sm != null ? sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) : null;
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    public void start() {
        if (!registered && sm != null && sensor != null) {
            sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME);
            registered = true;
        }
    }

    public void stop() {
        if (registered && sm != null) {
            sm.unregisterListener(this);
            registered = false;
        }
    }

    public float getTiltX() { return smoothX; }
    public float getTiltY() { return smoothY; }

    @Override
    public void onSensorChanged(SensorEvent event) {
        float rawX = Math.max(-1f, Math.min(1f, -event.values[0] / 5.5f));
        float rawY = Math.max(-1f, Math.min(1f, (event.values[1] - 4.5f) / 6.5f));
        smoothX += (rawX - smoothX) * 0.12f;
        smoothY += (rawY - smoothY) * 0.12f;
        if (listener != null) {
            listener.onTilt(smoothX, smoothY);
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}
}
