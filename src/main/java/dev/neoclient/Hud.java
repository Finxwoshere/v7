package dev.neoclient;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.awt.Color;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Modular HUD: every element has a position/scale/visibility stored in the config and edited in the HUD editor. */
public final class Hud {
    public static final int[] TINTS = {0, 0xFF8800, 0x00AAFF, 0xFF2D95, 0x00FF66, 0x9933FF, 0xFFC83D, 0x9BE7FF, 0xC1121F};
    public static final String[] TINT_NAMES = {"Off", "Warm", "Cool", "Rose", "Mint", "Violet", "Gold", "Ice", "Blood"};

    public abstract static class Element {
        public final String id, title;
        protected Element(String id, String title) { this.id = id; this.title = title; }
        public abstract int w(MinecraftClient mc);
        public abstract int h(MinecraftClient mc);
        public abstract void draw(DrawContext g, MinecraftClient mc, boolean editing);
    }

    public static final List<Element> ELEMENTS = new ArrayList<>();
    /** Last drawn screen bounds per element id: {x, y, w, h}. */
    public static final Map<String, float[]> BOUNDS = new HashMap<>();
    private static int lastTint = 1;

    private Hud() {}

    public static void init() {
        ELEMENTS.add(new Info());
        ELEMENTS.add(new Keys());
        ELEMENTS.add(new Clock());
        ELEMENTS.add(new WpList());
        ELEMENTS.add(new Spotify());
        ELEMENTS.add(new Lyrics());
        ELEMENTS.add(new Donut());
        ELEMENTS.add(new AuctionEl());
        HudRenderCallback.EVENT.register(Hud::render);
    }

    private static void render(DrawContext g, RenderTickCounter tick) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Anim.frame();
        Sfx.pump();
        if (mc.player == null || mc.options.hudHidden) return;
        if (mc.currentScreen instanceof HudEditorScreen) return;
        drawAll(g, mc, false);
    }

    public static void drawAll(DrawContext g, MinecraftClient mc, boolean editing) {
        Config c = Config.I;
        int sw = g.getScaledWindowWidth(), sh = g.getScaledWindowHeight();

        if (!editing) {
            // screen tint (fades in/out)
            if (c.tint > 0) lastTint = c.tint;
            float tk = Anim.to("tint", c.tint > 0 ? 1f : 0f, 8f, 0f);
            if (tk > 0.01f) {
                int a = (int) (0x5A * (c.tintIntensity / 100f) * tk);
                g.fill(0, 0, sw, sh, (a << 24) | TINTS[Math.max(0, Math.min(TINTS.length - 1, lastTint))]);
            }
            // cinematic bars (slide in/out)
            float ck = Anim.to("cine", c.cinematic ? 1f : 0f, 6f, 0f);
            int bar = (int) (sh * (c.cinemaSize / 100f) * ck);
            if (bar > 0) {
                g.fill(0, 0, sw, bar, 0xFF000000);
                g.fill(0, sh - bar, sw, sh, 0xFF000000);
            }
            WaypointMarkers.render(g, mc, sw, sh);
            if (CameraControl.mode() != CameraControl.Mode.NONE) {
                String label = CameraControl.mode() == CameraControl.Mode.FREECAM
                        ? String.format(Locale.ROOT, "FREECAM  speed %.2f", c.freecamSpeed)
                        : String.format(Locale.ROOT, "FREELOOK  dist %.1f", CameraControl.lookDistance());
                g.drawCenteredTextWithShadow(mc.textRenderer, label, sw / 2, bar + 4, 0xFFFFFFFF);
            }
        }

        for (Element e : ELEMENTS) {
            Config.HudPos p = c.hud(e.id);
            if (!p.enabled && !editing) continue;
            int w = e.w(mc), h = e.h(mc);
            float s = p.scale;
            float x = p.ax * Math.max(0, sw - w * s);
            float y = p.ay * Math.max(0, sh - h * s);
            BOUNDS.put(e.id, new float[]{x, y, w * s, h * s});

            var m = g.getMatrices();
            m.pushMatrix();
            m.translate(x, y);
            m.scale(s, s);
            e.draw(g, mc, editing);
            m.popMatrix();
        }

        if (!editing) DonationScene.render(g, mc, sw, sh);
    }

    // ------------------------------------------------------------ shared helpers
    static int chroma(int i) {
        float h = ((System.currentTimeMillis() % 4000) / 4000f) * Config.I.chromaSpeed + i * 0.08f;
        return Color.HSBtoRGB(h, 0.6f, 1f) | 0xFF000000;
    }

    static String mmss(long ms) {
        long s = Math.max(0, ms / 1000);
        if (s >= 3600) return String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60);
        return (s / 60) + ":" + String.format(Locale.ROOT, "%02d", s % 60);
    }

    /** Scrolls text that is wider than `w` (a rotating window of characters). */
    static String scroll(TextRenderer tr, String s, int w) {
        if (!Config.I.spotMarquee || tr.getWidth(s) <= w) return tr.trimToWidth(s, w);
        String pad = s + "   \u2022   ";
        int off = (int) ((System.currentTimeMillis() / 230L) % pad.length());
        String rot = (pad + pad).substring(off, off + pad.length());
        return tr.trimToWidth(rot, w);
    }

    // ------------------------------------------------------------ elements
    static final class Info extends Element {
        Info() { super("info", "Info HUD"); }

        private List<String> lines(MinecraftClient mc) {
            Config c = Config.I;
            List<String> l = new ArrayList<>();
            if (c.showFps) l.add("FPS " + mc.getCurrentFps());
            if (c.showCoords && mc.player != null) l.add(String.format(Locale.ROOT, "XYZ %.1f %.1f %.1f",
                    mc.player.getX(), mc.player.getY(), mc.player.getZ()));
            if (c.showFacing && mc.player != null) l.add("Facing " + mc.player.getHorizontalFacing().asString());
            if (l.isEmpty()) l.add("Info HUD");
            return l;
        }

        public int w(MinecraftClient mc) {
            int w = 50;
            for (String s : lines(mc)) w = Math.max(w, mc.textRenderer.getWidth(s) + 8);
            return w;
        }

        public int h(MinecraftClient mc) { return lines(mc).size() * 10 + 6; }

        public void draw(DrawContext g, MinecraftClient mc, boolean editing) {
            List<String> l = lines(mc);
            if (Config.I.infoBg > 4) Ui.hudPanel(g, 0, 0, w(mc), h(mc), 3, Config.I.infoBg);
            for (int i = 0; i < l.size(); i++) {
                int col = Config.I.chroma ? chroma(i) : 0xFFFFFFFF;
                g.drawTextWithShadow(mc.textRenderer, l.get(i), 4, 4 + i * 10, col);
            }
        }
    }

    static final class Keys extends Element {
        Keys() { super("keys", "Keystrokes"); }
        public int w(MinecraftClient mc) { return 70; }
        public int h(MinecraftClient mc) {
            int y = 48;
            if (Config.I.keysSpace) y += 16;
            if (Config.I.keysMouse) y += 22;
            return y;
        }

        private void key(DrawContext g, MinecraftClient mc, int x, int y, int w, int h, String label, boolean down) {
            float a = Config.I.keysSmooth ? Anim.to("key:" + label, down ? 1f : 0f, 24f, 0f) : (down ? 1f : 0f);
            Ui.rrect(g, x, y, w, h, 3, Ui.lerp(0x80000000, Ui.alpha(Ui.accent(), 0xD0), a));
            g.drawCenteredTextWithShadow(mc.textRenderer, label, x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
        }

        public void draw(DrawContext g, MinecraftClient mc, boolean editing) {
            var o = mc.options;
            key(g, mc, 24, 0, 22, 22, "W", o.forwardKey.isPressed());
            key(g, mc, 0, 24, 22, 22, "A", o.leftKey.isPressed());
            key(g, mc, 24, 24, 22, 22, "S", o.backKey.isPressed());
            key(g, mc, 48, 24, 22, 22, "D", o.rightKey.isPressed());
            int y = 48;
            if (Config.I.keysSpace) { key(g, mc, 0, y, 70, 14, "SPACE", o.jumpKey.isPressed()); y += 16; }
            if (Config.I.keysMouse) {
                key(g, mc, 0, y, 34, 22, "LMB", o.attackKey.isPressed());
                key(g, mc, 36, y, 34, 22, "RMB", o.useKey.isPressed());
            }
        }
    }

    static final class Clock extends Element {
        Clock() { super("clock", "Clock & Session"); }

        private List<String> lines() {
            Config c = Config.I;
            List<String> l = new ArrayList<>();
            if (c.showClock) {
                String pat = c.clock24 ? (c.clockSeconds ? "HH:mm:ss" : "HH:mm") : (c.clockSeconds ? "hh:mm:ss a" : "hh:mm a");
                l.add(LocalTime.now().format(DateTimeFormatter.ofPattern(pat, Locale.ENGLISH)));
            }
            if (c.showSession) l.add("Session " + mmss(System.currentTimeMillis() - NeoClient.SESSION_START));
            if (l.isEmpty()) l.add("Clock");
            return l;
        }

        public int w(MinecraftClient mc) {
            int w = 50;
            for (String s : lines()) w = Math.max(w, mc.textRenderer.getWidth(s) + 8);
            return w;
        }

        public int h(MinecraftClient mc) { return lines().size() * 10 + 6; }

        public void draw(DrawContext g, MinecraftClient mc, boolean editing) {
            List<String> l = lines();
            Ui.hudPanel(g, 0, 0, w(mc), h(mc), 3, 0x90);
            for (int i = 0; i < l.size(); i++) g.drawTextWithShadow(mc.textRenderer, l.get(i), 4, 4 + i * 10, 0xFFFFFFFF);
        }
    }

    static final class WpList extends Element {
        WpList() { super("wplist", "Waypoint List"); }

        private List<String[]> rows(MinecraftClient mc) {
            List<String[]> out = new ArrayList<>();
            if (mc.player == null) return out;
            int pd = Waypoints.currentDim(mc);
            List<Waypoints.Waypoint> near = new ArrayList<>();
            for (Waypoints.Waypoint w : Waypoints.LIST) if (w.visible && w.dim == pd) near.add(w);
            double px = mc.player.getX(), py = mc.player.getY(), pz = mc.player.getZ();
            near.sort((a, b) -> Double.compare(Waypoints.sameDimDistance(a, px, py, pz, pd),
                    Waypoints.sameDimDistance(b, px, py, pz, pd)));
            for (int i = 0; i < Math.min(Config.I.wpListMax, near.size()); i++) {
                Waypoints.Waypoint w = near.get(i);
                double d = Waypoints.sameDimDistance(w, px, py, pz, pd);
                String s = String.format(Locale.ROOT, "%.0fm", d);
                if (pd == 0 && Config.I.wpNetherHint) s += String.format(Locale.ROOT, "  N %.0f", d / 8.0);
                out.add(new String[]{w.name, s, String.valueOf(w.color)});
            }
            return out;
        }

        public int w(MinecraftClient mc) { return 130; }
        public int h(MinecraftClient mc) { return Math.max(1, rows(mc).size()) * 11 + 6; }

        public void draw(DrawContext g, MinecraftClient mc, boolean editing) {
            List<String[]> r = rows(mc);
            Ui.hudPanel(g, 0, 0, w(mc), h(mc), 3, 0x90);
            if (r.isEmpty()) {
                g.drawTextWithShadow(mc.textRenderer, "No waypoints", 4, 4, 0xFF8A93A3);
                return;
            }
            for (int i = 0; i < r.size(); i++) {
                int col = Integer.parseInt(r.get(i)[2]) | 0xFF000000;
                g.fill(4, 5 + i * 11, 8, 9 + i * 11, col);
                g.drawTextWithShadow(mc.textRenderer, mc.textRenderer.trimToWidth(r.get(i)[0], 46), 12, 4 + i * 11, 0xFFFFFFFF);
                String d = r.get(i)[1];
                g.drawTextWithShadow(mc.textRenderer, d, w(mc) - 4 - mc.textRenderer.getWidth(d), 4 + i * 11, 0xFFB3B3B3);
            }
        }
    }

    static final class Spotify extends Element {
        static final int W = 230, PAD = 5, LH = 11;
        Spotify() { super("spotify", "Spotify"); }

        private int cover(boolean editing) {
            Config c = Config.I;
            if (!c.showCover) return 0;
            return (SpotifyClient.coverReady && SpotifyClient.hasTrack) || editing ? c.coverSize : 0;
        }

        private int rows() {
            Config c = Config.I;
            return (c.showTitle ? 1 : 0) + (c.showArtist ? 1 : 0) + (c.showAlbum ? 1 : 0) + (c.showProgress ? 1 : 0);
        }

        public int w(MinecraftClient mc) { return W; }

        public int h(MinecraftClient mc) {
            Config c = Config.I;
            int panelH = PAD * 2 + Math.max(cover(true), rows() * LH);
            int lyH = c.showLyrics ? 20 : 0;
            return panelH + (lyH > 0 ? 3 + lyH : 0);
        }

        public void draw(DrawContext g, MinecraftClient mc, boolean editing) {
            Config c = Config.I;
            TextRenderer tr = mc.textRenderer;
            boolean has = SpotifyClient.hasTrack;
            if (!has && !editing) {
                if (c.refreshToken.isEmpty()) g.drawTextWithShadow(tr, "Spotify: not connected (open the menu)", 0, 0, 0xFFB3B3B3);
                return;
            }
            String title = has ? SpotifyClient.title : "Song title";
            String artist = has ? SpotifyClient.artist : "Artist name";
            String album = has ? SpotifyClient.album : "Album";
            long el = has ? SpotifyClient.elapsedMs() : 83_000, dur = has ? SpotifyClient.durationMs : 215_000;

            int cover = cover(editing);
            int textX0 = PAD + (cover > 0 ? cover + PAD : 0);
            int textW = W - textX0 - PAD;
            int rows = rows();
            int panelH = PAD * 2 + Math.max(cover, rows * LH);

            Ui.hudPanel(g, 0, 0, W, panelH, 4, c.bgOpacity);
            Ui.rrect(g, 0, 0, 3, panelH, 1, Ui.accent());

            if (cover > 0) {
                if (has && SpotifyClient.coverReady) {
                    g.drawTexture(RenderPipelines.GUI_TEXTURED, SpotifyClient.COVER_ID,
                            PAD, PAD, 0f, 0f, cover, cover, 128, 128, 128, 128);
                } else {
                    Ui.rrect(g, PAD, PAD, cover, cover, 3, 0xFF2A2F3A);
                }
            }

            int tx = textX0;
            int ty = PAD + Math.max(0, (cover - rows * LH) / 2);
            boolean eq = c.spotEq && (has ? SpotifyClient.playing : editing);
            if (c.showTitle) {
                int tw = textW - 8 - (eq ? 24 : 0);
                g.drawTextWithShadow(tr, Text.literal(scroll(tr, title, tw)).formatted(Formatting.BOLD), tx, ty, 0xFFFFFFFF);
                if (eq) {
                    long t = System.currentTimeMillis();
                    for (int i = 0; i < 4; i++) {
                        int bh = 2 + (int) (7 * Math.abs(Math.sin(t / (170.0 + i * 43) + i * 1.9)));
                        g.fill(tx + textW - 20 + i * 5, ty + 8 - bh, tx + textW - 17 + i * 5, ty + 8, Ui.accent());
                    }
                }
                ty += LH;
            }
            if (c.showArtist) { g.drawTextWithShadow(tr, scroll(tr, artist, textW), tx, ty, 0xFFB3B3B3); ty += LH; }
            if (c.showAlbum) { g.drawTextWithShadow(tr, scroll(tr, album, textW), tx, ty, 0xFF808080); ty += LH; }
            if (c.showProgress) {
                String a = mmss(el), b = mmss(dur);
                int aw = tr.getWidth(a), bw = tr.getWidth(b);
                g.drawTextWithShadow(tr, a, tx, ty, 0xFFB3B3B3);
                g.drawTextWithShadow(tr, b, tx + textW - bw, ty, 0xFFB3B3B3);
                int bx1 = tx + aw + 4, bx2 = tx + textW - bw - 4, by = ty + 3;
                if (bx2 > bx1) {
                    g.fill(bx1, by, bx2, by + 3, 0x80FFFFFF);
                    if (dur > 0) {
                        int fw = (int) ((bx2 - bx1) * Math.min(1.0, (double) el / dur));
                        g.fill(bx1, by, bx1 + fw, by + 3, Ui.accent());
                        g.fill(bx1 + fw - 1, by - 1, bx1 + fw + 2, by + 4, 0xFFFFFFFF);
                    }
                }
            }

            if (c.showLyrics) {
                int ly0 = panelH + 3;
                Ui.hudPanel(g, 0, ly0, W, 20, 4, c.bgOpacity);
                List<SpotifyClient.Line> ly = SpotifyClient.lyrics;
                String s = ly.isEmpty() ? (SpotifyClient.lyricsLoading ? "Loading lyrics..." : "No synced lyrics found")
                        : lineText(ly, SpotifyClient.lineIndex(c.lyricOffsetMs));
                g.drawCenteredTextWithShadow(tr, tr.trimToWidth(s, W - 12), W / 2, ly0 + 6, ly.isEmpty() ? 0xFF808080 : 0xFFFFFFFF);
            }
        }
    }

    static String lineText(List<SpotifyClient.Line> ly, int idx) {
        if (idx < 0 || idx >= ly.size()) return "\u266A";
        String s = ly.get(idx).text();
        return s.isEmpty() ? "\u266A" : s;
    }

    /** Large, borderless lyrics that float over the game with several animation styles + karaoke highlight. */
    static final class Lyrics extends Element {
        private int lastIdx = -2;
        private long changedAt;

        Lyrics() { super("lyrics", "Floating Lyrics"); }

        public int w(MinecraftClient mc) { return 340; }
        public int h(MinecraftClient mc) { return Config.I.lyricLines == 3 ? 40 : 14; }

        private int baseColor(int i) {
            int mode = Config.I.lyricColor;
            if (mode == 1) return Ui.accent() & 0xFFFFFF;
            if (mode == 2) return chroma(i) & 0xFFFFFF;
            return 0xFFFFFF;
        }

        private void line(DrawContext g, TextRenderer tr, String s, int cx, int y, int rgb, int alpha, boolean cur, float frac, float sc) {
            Config c = Config.I;
            int wdt = tr.getWidth(s);
            var m = g.getMatrices();
            boolean scaled = Math.abs(sc - 1f) > 0.01f;
            int left = cx - wdt / 2;
            int dy = y;
            if (scaled) {
                m.pushMatrix();
                m.translate(cx, y + 4);
                m.scale(sc, sc);
                left = -wdt / 2;
                dy = -4;
            }
            if (cur && c.lyricGlow) {
                int gc = (Math.max(8, alpha / 6) << 24) | (Ui.accent() & 0xFFFFFF);
                g.drawText(tr, s, left - 1, dy, gc, false);
                g.drawText(tr, s, left + 1, dy, gc, false);
                g.drawText(tr, s, left, dy - 1, gc, false);
                g.drawText(tr, s, left, dy + 1, gc, false);
            }
            if (cur && c.lyricKaraoke && frac >= 0f) {
                g.drawTextWithShadow(tr, s, left, dy, (Math.max(8, (int) (alpha * 0.55f)) << 24) | rgb);
                String pre = tr.trimToWidth(s, (int) (wdt * frac));
                if (!pre.isEmpty()) g.drawTextWithShadow(tr, pre, left, dy, (Math.max(8, alpha) << 24) | rgb);
            } else {
                g.drawTextWithShadow(tr, s, left, dy, (Math.max(8, alpha) << 24) | rgb);
            }
            if (scaled) m.popMatrix();
        }

        public void draw(DrawContext g, MinecraftClient mc, boolean editing) {
            Config c = Config.I;
            TextRenderer tr = mc.textRenderer;
            List<SpotifyClient.Line> ly = SpotifyClient.lyrics;
            int cx = w(mc) / 2;
            if (!SpotifyClient.hasTrack || ly.isEmpty()) {
                if (editing) g.drawCenteredTextWithShadow(tr, "\u266A Floating lyrics appear here", cx, c.lyricLines == 3 ? 14 : 3, 0xFFFFFFFF);
                return;
            }

            int idx = SpotifyClient.lineIndex(c.lyricOffsetMs);
            long now = System.nanoTime();
            if (idx != lastIdx) { lastIdx = idx; changedAt = now; }
            float dur = c.lyricStyle == 3 ? 420_000_000f : 280_000_000f;
            float t = c.lyricAnim ? Math.min(1f, (now - changedAt) / dur) : 1f;
            float e = Anim.ease(t);

            int rows = c.lyricLines == 3 ? 3 : 1;
            int start = rows == 3 ? idx - 1 : idx;
            if (c.lyricPill) Ui.hudPanel(g, 2, -6, w(mc) - 4, h(mc) + 12, 9, 0x70);

            float slide = c.lyricStyle == 0 ? (1f - e) * 13f : 0f;
            for (int r = 0; r < rows; r++) {
                int i = start + r;
                boolean cur = rows == 1 || r == 1;
                if (!cur && (i < 0 || i >= ly.size())) continue;
                String s = (i < 0 || i >= ly.size()) ? "" : ly.get(i).text();
                if (s.isEmpty()) {
                    if (!cur) continue;
                    s = "\u266A";
                }
                s = tr.trimToWidth(s, w(mc) - 8);
                float a = cur ? 0.4f + 0.6f * e : (r == 0 ? 0.9f - 0.5f * e : 0.4f);
                float sc = 1f;
                if (cur && c.lyricStyle == 2) sc = 1f + 0.28f * (1f - e);
                if (cur && c.lyricStyle == 3) s = s.substring(0, Math.max(1, (int) Math.ceil(s.length() * e)));

                float frac = -1f;
                if (cur && idx >= 0 && idx < ly.size()) {
                    long st = ly.get(idx).timeMs();
                    long en = idx + 1 < ly.size() ? ly.get(idx + 1).timeMs() : st + 4000;
                    long nowMs = SpotifyClient.elapsedMs() + c.lyricOffsetMs;
                    frac = Math.max(0f, Math.min(1f, (nowMs - st) / (float) Math.max(1, en - st)));
                }
                line(g, tr, s, cx, Math.round(r * 13 + slide), baseColor(r), Math.max(8, Math.min(255, (int) (a * 255))), cur, frac, sc);
            }
        }
    }

    static final class Donut extends Element {
        Donut() { super("donut", "Donut Tracker"); }

        public int w(MinecraftClient mc) { return 150; }
        public int h(MinecraftClient mc) { return 45; }

        public void draw(DrawContext g, MinecraftClient mc, boolean editing) {
            TextRenderer tr = mc.textRenderer;
            Ui.hudPanel(g, 0, 0, w(mc), h(mc), 4, 0xB0);
            Ui.rrect(g, 0, 0, 3, h(mc), 1, Ui.accent());
            g.drawTextWithShadow(tr, "Donut Tracker", 8, 5, 0xFFFFFFFF);

            double bal = DonutTracker.balance();
            if (Double.isNaN(bal)) {
                String msg = editing ? "Balance appears here" : "Waiting for balance...";
                g.drawTextWithShadow(tr, msg, 8, 19, 0xFF8A93A3);
                g.drawTextWithShadow(tr, tr.trimToWidth(DonutTracker.status(), w(mc) - 14), 8, 30, 0xFF6B7280);
                return;
            }
            double earned = DonutTracker.earned();
            row(g, tr, 18, "Balance", Ui.money(bal), 0xFFFFFFFF);
            row(g, tr, 29, "Earned " + DonutTracker.periodName(), Ui.signedMoney(earned), earned >= 0 ? Ui.GOOD : Ui.BAD);
        }

        private void row(DrawContext g, TextRenderer tr, int y, String label, String value, int color) {
            g.drawTextWithShadow(tr, tr.trimToWidth(label, 70), 8, y, 0xFF8A93A3);
            g.drawTextWithShadow(tr, value, 150 - 8 - tr.getWidth(value), y, color);
        }
    }

    /** Live auction card: item, countdown, top bid + bidder, recent payments. */
    static final class AuctionEl extends Element {
        private static final Map<String, ItemStack> STACKS = new HashMap<>();

        AuctionEl() { super("auction", "Auction"); }

        private static ItemStack stack(String id) {
            return STACKS.computeIfAbsent(id, k -> {
                try { return new ItemStack(Registries.ITEM.get(Identifier.of(k))); }
                catch (Exception e) { return ItemStack.EMPTY; }
            });
        }

        public int w(MinecraftClient mc) { return 210; }

        public int h(MinecraftClient mc) {
            int bids = Math.min(2, Auction.S.bids.size());
            return 74 + bids * 10 + (Auction.S.ended ? 10 : 0);
        }

        public void draw(DrawContext g, MinecraftClient mc, boolean editing) {
            TextRenderer tr = mc.textRenderer;
            Auction.State s = Auction.S;
            boolean preview = !Auction.exists();
            if (preview && !editing) return;

            int W = w(mc), H = h(mc);
            float flash = Math.max(0f, 1f - (System.nanoTime() - Auction.lastBidNs) / 750_000_000f);
            int gold = 0xFFFFC83D;

            if (flash > 0.01f) Ui.rrect(g, -2, -2, W + 4, H + 4, 8, Ui.alpha(Ui.accent(), (int) (170 * flash)));
            Ui.hudPanel(g, 0, 0, W, H, 6, 0xD0);
            Ui.rrect(g, 0, 0, 3, H, 1, s.ended && !s.winner.isEmpty() ? gold : Ui.accent());

            ItemStack st = preview ? new ItemStack(Registries.ITEM.get(Identifier.of("minecraft:diamond_sword"))) : stack(s.itemId);
            var m = g.getMatrices();
            m.pushMatrix();
            m.translate(10, 10);
            m.scale(2f, 2f);
            g.drawItem(st, 0, 0);
            m.popMatrix();

            String name = preview ? "Diamond Sword" : s.itemName;
            g.drawTextWithShadow(tr, Text.literal(tr.trimToWidth(name, W - 60)).formatted(Formatting.BOLD), 48, 8, 0xFFFFFFFF);

            if (preview) {
                g.drawTextWithShadow(tr, "Top bid  $0", 48, 20, Ui.GOOD);
                g.drawTextWithShadow(tr, "Auction preview", 48, 31, 0xFF8A93A3);
                return;
            }

            String[] top = Auction.top();
            double topAmt = top == null ? 0 : Double.parseDouble(top[1]);
            boolean valid = Auction.leaderValid();

            if (s.active) {
                long rem = Auction.remainingMs();
                boolean urgent = rem < 30_000;
                int tc = urgent ? (((System.currentTimeMillis() / 300) % 2 == 0) ? Ui.BAD : 0xFFFFFFFF) : 0xFFFFFFFF;
                g.drawTextWithShadow(tr, "Time left", 48, 20, 0xFF8A93A3);
                String t = Hud.mmss(rem);
                g.drawTextWithShadow(tr, t, W - 8 - tr.getWidth(t), 20, tc);
            } else {
                g.drawTextWithShadow(tr, s.winner.isEmpty() ? "ENDED - no winner" : "SOLD!", 48, 20, s.winner.isEmpty() ? Ui.BAD : gold);
            }

            // top bid
            String topLine = top == null ? "No bids yet (min " + Ui.money(s.startPrice) + ")"
                    : "Top bid " + Ui.money(topAmt) + (valid ? "" : "  (below min)");
            g.drawTextWithShadow(tr, tr.trimToWidth(topLine, W - 56), 48, 31, top == null ? 0xFF8A93A3 : valid ? Ui.GOOD : 0xFFFFA733);
            if (top != null) g.drawTextWithShadow(tr, tr.trimToWidth("by " + top[0], W - 56), 48, 42, 0xFFE5E7EB);

            // countdown bar
            int by = 55;
            Ui.rrect(g, 8, by, W - 16, 4, 2, 0x30FFFFFF);
            if (s.active) {
                float f = Math.max(0f, Math.min(1f, Auction.remainingMs() / (float) Math.max(1, s.endAt - s.startedAt)));
                Ui.rrect(g, 8, by, Math.max(3, (int) ((W - 16) * f)), 4, 2, Ui.accent());
            }

            String stats = s.bids.size() + " bids  \u00B7  " + Ui.money(Auction.totalReceived()) + " received";
            g.drawTextWithShadow(tr, tr.trimToWidth(stats, W - 16), 8, 62, 0xFF9CA3AF);

            int y = 74;
            if (s.ended && !s.winner.isEmpty()) {
                g.drawTextWithShadow(tr, tr.trimToWidth(s.winner + " won for " + Ui.money(s.winAmount), W - 16), 8, y, gold);
                y += 10;
            }
            for (int i = 0; i < Math.min(2, s.bids.size()); i++) {
                Auction.Bid b = s.bids.get(s.bids.size() - 1 - i);
                String amt = Ui.money(b.amount);
                g.drawTextWithShadow(tr, tr.trimToWidth(b.name, W - 24 - tr.getWidth(amt)), 8, y, 0xFFB3B3B3);
                g.drawTextWithShadow(tr, amt, W - 8 - tr.getWidth(amt), y, Ui.GOOD);
                y += 10;
            }
        }
    }
}
