package com.liquidglass.launcher.core;

import android.graphics.Color;

/**
 * Defines complete Liquid Glass UI themes and dynamic wallpaper-matched color tokens.
 */
public final class GlassTheme {

    public static final int THEME_CLEAR_CRYSTAL   = 0;
    public static final int THEME_FROSTED_ICE     = 1;
    public static final int THEME_SMOKED_OBSIDIAN = 2;
    public static final int THEME_AURORA_ROSE     = 3;
    public static final int THEME_OCEAN_SAPPHIRE  = 4;
    public static final int THEME_SUNSET_AMBER    = 5;
    public static final int THEME_EMERALD_MIST    = 6;
    public static final int THEME_NEON_PRISM      = 7;

    public final int id;
    public final String name;
    public final String subtitle;
    public final int surfaceTint;       // Base glass fill color (RGB)
    public final int surfaceAlpha;      // 0..255 base opacity
    public final int rimTopColor;       // Specular highlight top-left edge
    public final int rimBottomColor;    // Refraction rim bottom-right edge
    public final int accentColor;       // Primary interactive glow/accent
    public final int secondaryAccent;   // Secondary gradient accent
    public final int textPrimary;       // Main text color
    public final int textSecondary;     // Subdued text color
    public final int iconTint;          // Optional subtle tint on glass icons
    public final int iconTintStrength;  // 0..100
    public final int panelDimColor;     // Subtle translucent backdrop tint
    public final int defaultWallpaper;  // Recommended matching wallpaper ID
    public final int clockColorTop;     // Depth clock gradient top
    public final int clockColorBottom;  // Depth clock gradient bottom

    public GlassTheme(int id, String name, String subtitle,
                      int surfaceTint, int surfaceAlpha,
                      int rimTopColor, int rimBottomColor,
                      int accentColor, int secondaryAccent,
                      int textPrimary, int textSecondary,
                      int iconTint, int iconTintStrength,
                      int panelDimColor, int defaultWallpaper,
                      int clockColorTop, int clockColorBottom) {
        this.id = id;
        this.name = name;
        this.subtitle = subtitle;
        this.surfaceTint = surfaceTint;
        this.surfaceAlpha = surfaceAlpha;
        this.rimTopColor = rimTopColor;
        this.rimBottomColor = rimBottomColor;
        this.accentColor = accentColor;
        this.secondaryAccent = secondaryAccent;
        this.textPrimary = textPrimary;
        this.textSecondary = textSecondary;
        this.iconTint = iconTint;
        this.iconTintStrength = iconTintStrength;
        this.panelDimColor = panelDimColor;
        this.defaultWallpaper = defaultWallpaper;
        this.clockColorTop = clockColorTop;
        this.clockColorBottom = clockColorBottom;
    }

    public int surfaceFill(int alphaOverride) {
        int a = Math.max(0, Math.min(255, alphaOverride));
        return Color.argb(a, Color.red(surfaceTint), Color.green(surfaceTint), Color.blue(surfaceTint));
    }

    public int surfaceFillScaled(float multiplier) {
        int a = Math.max(8, Math.min(235, Math.round(surfaceAlpha * multiplier)));
        return Color.argb(a, Color.red(surfaceTint), Color.green(surfaceTint), Color.blue(surfaceTint));
    }

    public static int withAlpha(int color, int alpha) {
        int a = Math.max(0, Math.min(255, alpha));
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color));
    }

    public static int blend(int c1, int c2, float ratio) {
        float r = Math.max(0f, Math.min(1f, ratio));
        float ir = 1f - r;
        return Color.argb(
                Math.round(Color.alpha(c1) * ir + Color.alpha(c2) * r),
                Math.round(Color.red(c1) * ir + Color.red(c2) * r),
                Math.round(Color.green(c1) * ir + Color.green(c2) * r),
                Math.round(Color.blue(c1) * ir + Color.blue(c2) * r)
        );
    }

    private static final GlassTheme[] THEMES = new GlassTheme[] {
        new GlassTheme(
            THEME_CLEAR_CRYSTAL,
            "Clear Crystal",
            "Ultra-pure transparent vision glass",
            0xFFFFFFFF, 36,
            0xD9FFFFFF, 0x55A8F0FF,
            0xFF66EEFF, 0xFFA688FF,
            0xFFFFFFFF, 0xCCF0F8FF,
            0xFFE8F8FF, 16,
            0x30050B18, 0,
            0xFFFFFFFF, 0xAA9EF4FF
        ),
        new GlassTheme(
            THEME_FROSTED_ICE,
            "Frosted Ice",
            "Milky arctic frost & crisp silver rims",
            0xFFEAF6FF, 58,
            0xEEFFFFFF, 0x66B0DCFF,
            0xFF7CD8FF, 0xFF70A1FF,
            0xFFFFFFFF, 0xD8E2F2FF,
            0xFFD8F0FF, 28,
            0x380A1828, 1,
            0xFFFFFFFF, 0xBBBAE6FF
        ),
        new GlassTheme(
            THEME_SMOKED_OBSIDIAN,
            "Smoked Obsidian",
            "Dark stealth glass with titanium sheen",
            0xFF101624, 92,
            0xAAFFFFFF, 0x448099C8,
            0xFF72C6FF, 0xFF9E8CFF,
            0xFFF5F8FF, 0xB8C6D6EC,
            0xFFB8C9E8, 22,
            0x5504060C, 3,
            0xFFF8FAFF, 0xAA88A8E0
        ),
        new GlassTheme(
            THEME_AURORA_ROSE,
            "Aurora Rose",
            "Iridescent pink glass & violet bloom",
            0xFFFFE4F2, 42,
            0xEBFFFFFF, 0x77FF9DD2,
            0xFFFF78C4, 0xFFB07EFF,
            0xFFFFFFFF, 0xD8FFE6F4,
            0xFFFFD6EC, 24,
            0x381A0618, 0,
            0xFFFFFFFF, 0xBBFF9EE0
        ),
        new GlassTheme(
            THEME_OCEAN_SAPPHIRE,
            "Ocean Sapphire",
            "Deep aqua water glass & caustic edges",
            0xFF9EE8FF, 40,
            0xE0E6FBFF, 0x7740BFFF,
            0xFF3CE6FF, 0xFF288CFF,
            0xFFFFFFFF, 0xD6DAF8FF,
            0xFF9EE8FF, 26,
            0x3A041626, 1,
            0xFFF0FDFF, 0xBB48DFFF
        ),
        new GlassTheme(
            THEME_SUNSET_AMBER,
            "Sunset Amber",
            "Warm honey-gold prism glass",
            0xFFFFE4BF, 40,
            0xEEFFF7E6, 0x77FFAC5E,
            0xFFFFB25C, 0xFFFF6D8A,
            0xFFFFFFFF, 0xDCFFF0D8,
            0xFFFFDFB0, 22,
            0x381C0E08, 5,
            0xFFFFF8EC, 0xBBFFB067
        ),
        new GlassTheme(
            THEME_EMERALD_MIST,
            "Emerald Mist",
            "Jade forest glass & serene teal glow",
            0xFFB8FFE2, 38,
            0xE4E8FFF5, 0x7058E8B8,
            0xFF4CF0B8, 0xFF32C5E9,
            0xFFFFFFFF, 0xD8DCFFF0,
            0xFFA8F7D8, 22,
            0x38051C16, 4,
            0xFFF2FFF8, 0xBB60F2C2
        ),
        new GlassTheme(
            THEME_NEON_PRISM,
            "Neon Prism",
            "Electric cyber crystal refraction",
            0xFF241646, 78,
            0xEE8CF5FF, 0x88FF66DA,
            0xFF4DFFF3, 0xFFFF59E0,
            0xFFFFFFFF, 0xDCE8DEFF,
            0xFFC4B0FF, 30,
            0x4408041A, 3,
            0xFFFFFFFF, 0xCC5EF6FF
        )
    };

    public static GlassTheme[] all() {
        return THEMES;
    }

    public static GlassTheme byId(int id) {
        if (id < 0 || id >= THEMES.length) return THEMES[0];
        return THEMES[id];
    }

    /**
     * Returns wallpaper-matched clock colors so Home Screen and Lock Screen always stay harmonious.
     */
    public static int[] clockColorsForWallpaper(int wallpaperId, GlassTheme theme, int customTop, int customBot) {
        if (wallpaperId == PrefsManager.WALLPAPER_CUSTOM && customTop != 0 && customBot != 0) {
            return new int[] { customTop, customBot };
        }
        switch (wallpaperId) {
            case 0: // Liquid Aurora Orbs
                return new int[] { 0xFFFFFFFF, 0xCC7FF4FF };
            case 1: // Ocean Glass Ripples
                return new int[] { 0xFFF2FDFF, 0xCC48DCFF };
            case 2: // Raindrops on Glass
                return new int[] { 0xFFF5F8FF, 0xCCAEC8EC };
            case 3: // Cosmic Prism Nebula
                return new int[] { 0xFFFFFFFF, 0xCCD09EFF };
            case 4: // Emerald Depth Peaks
                return new int[] { 0xFFF2FFF8, 0xCC6EF5C4 };
            case 5: // Sunset Crystal Dunes
                return new int[] { 0xFFFFF8EC, 0xCCFFAE66 };
            default:
                return new int[] { theme.clockColorTop, theme.clockColorBottom };
        }
    }

    public static int accentForWallpaper(int wallpaperId, GlassTheme theme, int customAccent) {
        if (wallpaperId == PrefsManager.WALLPAPER_CUSTOM && customAccent != 0) {
            return customAccent;
        }
        switch (wallpaperId) {
            case 0: return 0xFF66EEFF;
            case 1: return 0xFF3CE2FF;
            case 2: return 0xFF9AC8FF;
            case 3: return 0xFFC58CFF;
            case 4: return 0xFF52F2B8;
            case 5: return 0xFFFFAE5C;
            default: return theme.accentColor;
        }
    }
}
