package dev.neoclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Small drawing helpers + theme colors shared by the menu and the HUD. */
public final class Ui {
    public static final int[] ACCENTS = {0xFF4D9DFF, 0xFF1DB954, 0xFFA66BFF, 0xFFFF5C7A, 0xFFFFA733, 0xFF2EE6D6};
    public static final String[] ACCENT_NAMES = {"Blue", "Green", "Purple", "Rose", "Orange", "Cyan"};

    public static final int TEXT = 0xFFFFFFFF;
    public static final int MUTED = 0xFF8A93A3;
    public static final int GOOD = 0xFF4ADE80;
    public static final int BAD = 0xFFF87171;

    private Ui() {}

    public static int accent() {
        return ACCENTS[Math.floorMod(Config.I.accent, ACCENTS.length)];
    }

    public static int alpha(int argb, int a) {
        return (Math.max(0, Math.min(255, a)) << 24) | (argb & 0xFFFFFF);
    }

    public static void rrect(DrawContext g, int x, int y, int w, int h, int r, int color) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        if (r == 0) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = r - (int) Math.round(Math.sqrt(Math.max(0, r * r - dy * dy)));
            g.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            g.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
        g.fill(x, y + r, x + w, y + h - r, color);
    }

    /** Frosted-glass panel: translucent body over the blurred background, light border and a top sheen. */
    public static void glass(DrawContext g, int x, int y, int w, int h, int r, int alpha) {
        rrect(g, x - 1, y - 1, w + 2, h + 2, r + 1, 0x3CFFFFFF);
        rrect(g, x, y, w, h, r, (Math.max(0, Math.min(255, alpha)) << 24) | 0x0E1015);
        int hh = Math.min(26, h / 3);
        for (int i = 0; i < hh; i++) {
            int a = (int) (0x24 * (1.0 - (double) i / hh));
            g.fill(x + r, y + 1 + i, x + w - r, y + 2 + i, (a << 24) | 0xFFFFFF);
        }
    }

    /** Background for HUD panels: glass when enabled in the Glass UI module, flat dark otherwise. */
    public static void hudPanel(DrawContext g, int x, int y, int w, int h, int r, int alpha) {
        if (Config.I.glassEnabled && Config.I.glassHud) glass(g, x, y, w, h, r, alpha);
        else rrect(g, x, y, w, h, r, (Math.max(0, Math.min(255, alpha)) << 24));
    }

    /** Main window background: frosted glass, or a flat dark card when Glass UI is switched off. */
    public static void windowBg(DrawContext g, int x, int y, int w, int h, int r) {
        if (Config.I.glassEnabled) glass(g, x, y, w, h, r, Config.I.glassOpacity);
        else {
            rrect(g, x - 1, y - 1, w + 2, h + 2, r + 1, 0x40FFFFFF);
            rrect(g, x, y, w, h, r, 0xF2101319);
        }
    }

    public static int mulAlpha(int argb, float k) {
        int a = (int) (((argb >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, k)));
        return (a << 24) | (argb & 0xFFFFFF);
    }

    public static int lerp(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int out = 0;
        for (int sh = 24; sh >= 0; sh -= 8) {
            int ca = (a >>> sh) & 0xFF, cb = (b >>> sh) & 0xFF;
            out |= ((int) (ca + (cb - ca) * t) & 0xFF) << sh;
        }
        return out;
    }

    public static void button(DrawContext g, int x, int y, int w, int h, String label, boolean hover, boolean primary) {
        rrect(g, x - 1, y - 1, w + 2, h + 2, 7, primary ? alpha(accent(), 0x70) : 0x34FFFFFF);
        rrect(g, x, y, w, h, 6, 0xDD12141A);
        rrect(g, x, y, w, h, 6, primary ? alpha(accent(), hover ? 0xF0 : 0xC0) : (hover ? 0x40FFFFFF : 0x20FFFFFF));
        centered(g, label, x + w / 2, y + (h - 8) / 2, TEXT);
    }

    public static void field(DrawContext g, int x, int y, int w, int h, boolean focused) {
        rrect(g, x - 1, y - 1, w + 2, h + 2, 7, focused ? alpha(accent(), 0xC0) : 0x34FFFFFF);
        rrect(g, x, y, w, h, 6, 0xE60B0D11);
    }

    public static void text(DrawContext g, String s, int x, int y, int color) {
        g.drawText(MinecraftClient.getInstance().textRenderer, s, x, y, color, false);
    }

    public static void centered(DrawContext g, String s, int cx, int y, int color) {
        int w = MinecraftClient.getInstance().textRenderer.getWidth(s);
        text(g, s, cx - w / 2, y, color);
    }

    public static int width(String s) {
        return MinecraftClient.getInstance().textRenderer.getWidth(s);
    }

    public static String trim(String s, int w) {
        return MinecraftClient.getInstance().textRenderer.trimToWidth(s, w);
    }

    public static void pill(DrawContext g, int x, int y, int w, int h, boolean on) {
        rrect(g, x, y, w, h, h / 2, on ? accent() : 0xFF2A2F3A);
        int k = h - 4;
        rrect(g, on ? x + w - k - 2 : x + 2, y + 2, k, k, k / 2, 0xFFFFFFFF);
    }

    public static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public static String money(double v) {
        if (Double.isNaN(v)) return "--";
        double a = Math.abs(v);
        String sfx = "";
        double d = a;
        if (a >= 1e12) { d = a / 1e12; sfx = "T"; }
        else if (a >= 1e9) { d = a / 1e9; sfx = "B"; }
        else if (a >= 1e6) { d = a / 1e6; sfx = "M"; }
        else if (a >= 1e3) { d = a / 1e3; sfx = "K"; }
        String num = sfx.isEmpty() ? String.format(java.util.Locale.ROOT, "%.0f", d)
                : String.format(java.util.Locale.ROOT, "%.2f", d);
        if (num.contains(".")) num = num.replaceAll("0+$", "").replaceAll("\\.$", "");
        return (v < 0 ? "-" : "") + "$" + num + sfx;
    }

    public static String signedMoney(double v) {
        if (Double.isNaN(v)) return "--";
        return (v >= 0 ? "+" : "") + money(v);
    }
}
