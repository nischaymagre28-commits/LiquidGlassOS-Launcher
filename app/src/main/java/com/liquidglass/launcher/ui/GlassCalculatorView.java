package com.liquidglass.launcher.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.liquidglass.launcher.core.GlassTheme;
import com.liquidglass.launcher.graphics.GlassDrawable;

/**
 * Functional transparent Liquid Glass Calculator embedded inside the Quick Hub.
 */
public final class GlassCalculatorView extends LinearLayout {

    private final TextView display;
    private final float density;
    private double stored = 0;
    private String pendingOp = "";
    private boolean resetNext = true;

    public GlassCalculatorView(Context context, GlassTheme theme) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setPadding(dp(12), dp(12), dp(12), dp(12));
        setBackground(new GlassDrawable(theme, dp(22)).setOpacityScale(0.9f));

        display = new TextView(context);
        display.setText("0");
        display.setTextColor(theme.textPrimary);
        display.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f);
        display.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        display.setPadding(dp(12), dp(8), dp(12), dp(10));
        display.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        addView(display, new LayoutParams(LayoutParams.MATCH_PARENT, dp(52)));

        String[] keys = {
                "C", "⌫", "%", "÷",
                "7", "8", "9", "×",
                "4", "5", "6", "−",
                "1", "2", "3", "+",
                "0", ".", "±", "="
        };

        GridLayout grid = new GridLayout(context);
        grid.setColumnCount(4);
        grid.setRowCount(5);
        for (String k : keys) {
            boolean isOp = k.equals("÷") || k.equals("×") || k.equals("−") || k.equals("+") || k.equals("=");
            TextView btn = new TextView(context);
            btn.setText(k);
            btn.setTextColor(isOp ? 0xFFFFFFFF : theme.textPrimary);
            btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
            btn.setGravity(Gravity.CENTER);
            btn.setTypeface(Typeface.create("sans-serif-medium", isOp ? Typeface.BOLD : Typeface.NORMAL));
            btn.setBackground(new GlassDrawable(theme, dp(14))
                    .setOpacityScale(isOp ? 1.45f : 0.72f)
                    .setAccentOverride(k.equals("=") ? theme.accentColor : 0));
            btn.setOnClickListener(v -> onKey(k));
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.height = dp(42);
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            grid.addView(btn, lp);
        }
        addView(grid, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    private void onKey(String k) {
        String cur = display.getText().toString();
        if (k.equals("C")) {
            display.setText("0");
            stored = 0;
            pendingOp = "";
            resetNext = true;
            return;
        }
        if (k.equals("⌫")) {
            if (cur.length() > 1) display.setText(cur.substring(0, cur.length() - 1));
            else { display.setText("0"); resetNext = true; }
            return;
        }
        if (k.equals("±")) {
            double v = parse(cur);
            display.setText(fmt(-v));
            return;
        }
        if (k.equals("%")) {
            display.setText(fmt(parse(cur) / 100.0));
            resetNext = true;
            return;
        }
        if (k.equals("÷") || k.equals("×") || k.equals("−") || k.equals("+")) {
            if (!pendingOp.isEmpty() && !resetNext) {
                stored = eval(stored, parse(cur), pendingOp);
                display.setText(fmt(stored));
            } else {
                stored = parse(cur);
            }
            pendingOp = k;
            resetNext = true;
            return;
        }
        if (k.equals("=")) {
            if (!pendingOp.isEmpty()) {
                double res = eval(stored, parse(cur), pendingOp);
                display.setText(fmt(res));
                stored = res;
                pendingOp = "";
                resetNext = true;
            }
            return;
        }
        if (k.equals(".")) {
            if (resetNext) { display.setText("0."); resetNext = false; }
            else if (!cur.contains(".")) display.setText(cur + ".");
            return;
        }
        if (resetNext || cur.equals("0")) {
            display.setText(k);
            resetNext = false;
        } else if (cur.length() < 12) {
            display.setText(cur + k);
        }
    }

    private double parse(String s) {
        try { return Double.parseDouble(s); } catch (Throwable e) { return 0; }
    }

    private double eval(double a, double b, String op) {
        switch (op) {
            case "+": return a + b;
            case "−": return a - b;
            case "×": return a * b;
            case "÷": return b == 0 ? 0 : a / b;
            default: return b;
        }
    }

    private String fmt(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "0";
        if (v == Math.rint(v) && Math.abs(v) < 1e12) return String.valueOf((long) v);
        return String.format("%.6f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    private int dp(int v) { return Math.round(v * density); }
}
