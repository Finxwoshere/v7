package dev.neoclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/** Data model behind the menu: modules (cards) and their settings. Only real, working settings are listed. */
public final class Modules {
    public static final String[] CATS = {"HUD", "Visuals", "Camera", "Music", "Tools", "Settings"};

    public abstract static class Setting {
        public final String name;
        Setting(String name) { this.name = name; }
    }

    public static final class Toggle extends Setting {
        public final BooleanSupplier get; public final Consumer<Boolean> set;
        Toggle(String n, BooleanSupplier g, Consumer<Boolean> s) { super(n); get = g; set = s; }
    }

    public static final class Slider extends Setting {
        public final double min, max, step; public final String fmt;
        public final DoubleSupplier get; public final DoubleConsumer set;
        Slider(String n, double min, double max, double step, String fmt, DoubleSupplier g, DoubleConsumer s) {
            super(n); this.min = min; this.max = max; this.step = step; this.fmt = fmt; get = g; set = s;
        }
    }

    public static final class Cycle extends Setting {
        public final String[] opts; public final IntSupplier get; public final IntConsumer set;
        Cycle(String n, String[] o, IntSupplier g, IntConsumer s) { super(n); opts = o; get = g; set = s; }
    }

    public static final class Action extends Setting {
        public final Consumer<Screen> run; public final String confirm;
        Action(String label, String confirm, Consumer<Screen> r) { super(label); this.run = r; this.confirm = confirm; }
    }

    public static final class Note extends Setting {
        public final Supplier<String> text;
        Note(Supplier<String> t) { super(""); text = t; }
    }

    public static final class Module {
        public final String cat, name, desc;
        public BooleanSupplier on;
        public Consumer<Boolean> setOn;
        public Runnable press;          // custom key action (default: toggle `on`)
        public boolean hold;            // key is "hold" style (zoom / freelook); read via ModuleKeys.down()
        public boolean clientIdField;
        public final List<Setting> settings = new ArrayList<>();

        Module(String cat, String name, String desc) { this.cat = cat; this.name = name; this.desc = desc; }

        public boolean bindable() { return on != null || press != null || hold; }

        Module enable(BooleanSupplier g, Consumer<Boolean> s) { on = g; setOn = s; return this; }
        Module hudEnable(String id) {
            return enable(() -> Config.I.hud(id).enabled, v -> Config.I.hud(id).enabled = v);
        }
        Module onPress(Runnable r) { press = r; return this; }
        Module holdKey() { hold = true; return this; }
        Module toggle(String n, BooleanSupplier g, Consumer<Boolean> s) { settings.add(new Toggle(n, g, s)); return this; }
        Module slider(String n, double min, double max, double step, String fmt, DoubleSupplier g, DoubleConsumer s) {
            settings.add(new Slider(n, min, max, step, fmt, g, s)); return this;
        }
        Module scale(String id) {
            return slider("Scale", 0.5, 3.0, 0.1, "%.1fx", () -> Config.I.hud(id).scale, v -> Config.I.hud(id).scale = (float) v);
        }
        Module cycle(String n, String[] o, IntSupplier g, IntConsumer s) { settings.add(new Cycle(n, o, g, s)); return this; }
        Module action(String label, Consumer<Screen> r) { settings.add(new Action(label, null, r)); return this; }
        Module confirmAction(String label, String confirm, Consumer<Screen> r) { settings.add(new Action(label, confirm, r)); return this; }
        Module note(Supplier<String> t) { settings.add(new Note(t)); return this; }
    }

    public static final List<Module> ALL = new ArrayList<>();
    private static final String[] PREVIEW_NAMES = {"Steve", "Alex", "Notch", "Herobrine"};

    private Modules() {}

    private static Module add(String cat, String name, String desc) {
        Module m = new Module(cat, name, desc);
        ALL.add(m);
        return m;
    }

    public static int count(String cat) {
        int n = 0;
        for (Module m : ALL) if (m.cat.equals(cat)) n++;
        return n;
    }

    public static void init() {
        if (!ALL.isEmpty()) return;
        MinecraftClient mc = MinecraftClient.getInstance();

        // ================================================================ HUD
        add("HUD", "Info HUD", "FPS, coordinates and facing direction in a compact panel.").hudEnable("info")
                .toggle("Show FPS", () -> Config.I.showFps, v -> Config.I.showFps = v)
                .toggle("Show coordinates", () -> Config.I.showCoords, v -> Config.I.showCoords = v)
                .toggle("Show facing", () -> Config.I.showFacing, v -> Config.I.showFacing = v)
                .toggle("Rainbow text", () -> Config.I.chroma, v -> Config.I.chroma = v)
                .slider("Rainbow speed", 0.2, 4.0, 0.1, "%.1fx", () -> Config.I.chromaSpeed, v -> Config.I.chromaSpeed = (float) v)
                .slider("Background", 0, 255, 5, "%.0f", () -> Config.I.infoBg, v -> Config.I.infoBg = (int) v)
                .scale("info")
                .action("Edit HUD layout", s -> mc.setScreen(new HudEditorScreen(s)));

        add("HUD", "Keystrokes", "WASD, space and mouse buttons that light up as you press.").hudEnable("keys")
                .toggle("Show mouse buttons", () -> Config.I.keysMouse, v -> Config.I.keysMouse = v)
                .toggle("Show space bar", () -> Config.I.keysSpace, v -> Config.I.keysSpace = v)
                .toggle("Smooth press fade", () -> Config.I.keysSmooth, v -> Config.I.keysSmooth = v)
                .scale("keys")
                .action("Edit HUD layout", s -> mc.setScreen(new HudEditorScreen(s)));

        add("HUD", "Clock & Session", "Real-world time and how long you've been playing.").hudEnable("clock")
                .toggle("Show clock", () -> Config.I.showClock, v -> Config.I.showClock = v)
                .toggle("24-hour clock", () -> Config.I.clock24, v -> Config.I.clock24 = v)
                .toggle("Show seconds", () -> Config.I.clockSeconds, v -> Config.I.clockSeconds = v)
                .toggle("Show session timer", () -> Config.I.showSession, v -> Config.I.showSession = v)
                .scale("clock")
                .action("Edit HUD layout", s -> mc.setScreen(new HudEditorScreen(s)));

        add("HUD", "Waypoint List", "Your nearest waypoints and their distance, on screen.").hudEnable("wplist")
                .slider("Max entries", 1, 8, 1, "%.0f", () -> Config.I.wpListMax, v -> Config.I.wpListMax = (int) v)
                .scale("wplist")
                .action("Edit HUD layout", s -> mc.setScreen(new HudEditorScreen(s)));

        // ================================================================ Visuals
        add("Visuals", "Glass UI", "Frosted-glass menu and HUD panels over a blurred background.")
                .enable(() -> Config.I.glassEnabled, v -> Config.I.glassEnabled = v)
                .toggle("Blur behind menu", () -> Config.I.glassBlur, v -> Config.I.glassBlur = v)
                .toggle("Glass HUD panels", () -> Config.I.glassHud, v -> Config.I.glassHud = v)
                .slider("Glass opacity", 60, 240, 5, "%.0f", () -> Config.I.glassOpacity, v -> Config.I.glassOpacity = (int) v)
                .note(() -> "Blur strength: Video Settings");

        add("Visuals", "Zoom", "Smooth hold-to-zoom with scroll wheel fine-tuning.")
                .enable(() -> Config.I.zoomEnabled, v -> Config.I.zoomEnabled = v).holdKey()
                .slider("Zoom FOV", 10, 90, 1, "%.0f", () -> Config.I.zoomFov, v -> Config.I.zoomFov = (int) v)
                .slider("Smoothness", 3, 30, 1, "%.0f", () -> Config.I.zoomSpeed, v -> Config.I.zoomSpeed = (int) v)
                .slider("Mouse sensitivity", 10, 100, 5, "%.0f%%", () -> Config.I.zoomSens, v -> Config.I.zoomSens = (int) v)
                .toggle("Scroll adjusts zoom", () -> Config.I.zoomScroll, v -> Config.I.zoomScroll = v)
                .note(() -> "Default key C - hold to zoom");

        add("Visuals", "Fullbright", "Client-side night vision so caves and nights stay bright.")
                .enable(() -> Config.I.fullbright, v -> Config.I.fullbright = v)
                .note(() -> "Some servers disallow this");

        add("Visuals", "Clear Weather", "Hides rain and thunder on your screen.")
                .enable(() -> Config.I.clearWeather, v -> Config.I.clearWeather = v);

        add("Visuals", "Cinematic Bars", "Letterbox bars that slide in for clips and screenshots.")
                .enable(() -> Config.I.cinematic, v -> Config.I.cinematic = v)
                .slider("Bar size", 4, 25, 1, "%.0f%%", () -> Config.I.cinemaSize, v -> Config.I.cinemaSize = (int) v);

        add("Visuals", "Screen Tint", "A soft color overlay across the whole screen.")
                .enable(() -> Config.I.tint > 0, v -> Config.I.tint = v ? Math.max(1, Config.I.tint) : 0)
                .cycle("Color", Hud.TINT_NAMES, () -> Config.I.tint, v -> Config.I.tint = v)
                .slider("Intensity", 5, 100, 5, "%.0f%%", () -> Config.I.tintIntensity, v -> Config.I.tintIntensity = (int) v);

        // ================================================================ Camera
        add("Camera", "Freecam", "Fly a detached camera while your body stays put. Default key F6.")
                .enable(() -> Config.I.freecamEnabled, v -> Config.I.freecamEnabled = v)
                .onPress(() -> CameraControl.toggleFreecam(mc))
                .toggle("Smooth movement", () -> Config.I.freecamSmoothMove, v -> Config.I.freecamSmoothMove = v)
                .slider("Acceleration", 3, 40, 1, "%.0f", () -> Config.I.freecamAccel, v -> Config.I.freecamAccel = (int) v)
                .toggle("Smooth mouse", () -> Config.I.freecamSmoothMouse, v -> Config.I.freecamSmoothMouse = v)
                .slider("Mouse smoothing", 4, 40, 1, "%.0f", () -> Config.I.freecamMouseSmooth, v -> Config.I.freecamMouseSmooth = (int) v)
                .slider("Speed", 0.1, 5.0, 0.05, "%.2f", () -> Config.I.freecamSpeed, v -> Config.I.freecamSpeed = (float) v)
                .slider("Sprint boost", 1, 8, 1, "%.0fx", () -> Config.I.freecamBoost, v -> Config.I.freecamBoost = (int) v)
                .slider("Sensitivity", 0.25, 2.0, 0.05, "%.2f", () -> Config.I.freecamSens, v -> Config.I.freecamSens = (float) v)
                .toggle("Scroll changes speed", () -> Config.I.freecamScroll, v -> Config.I.freecamScroll = v)
                .toggle("Invert Y", () -> Config.I.freecamInvertY, v -> Config.I.freecamInvertY = v)
                .note(() -> "WASD, Space/Shift, Sprint = boost")
                .note(() -> "Your body stays put and can be hit!");

        add("Camera", "Freelook", "Orbit the camera around yourself, 360 degrees. Default key Left Alt.")
                .enable(() -> Config.I.freelookEnabled, v -> Config.I.freelookEnabled = v).holdKey()
                .cycle("360 movement", new String[]{"Off", "Smooth turn", "Instant turn"}, () -> Config.I.freelookTurn, v -> Config.I.freelookTurn = v)
                .slider("Distance", 2, 8, 0.5, "%.1f", () -> Config.I.freelookDistance, v -> Config.I.freelookDistance = (float) v)
                .slider("Sensitivity", 0.25, 2.0, 0.05, "%.2f", () -> Config.I.freelookSens, v -> Config.I.freelookSens = (float) v)
                .toggle("Smooth mouse", () -> Config.I.freelookSmoothMouse, v -> Config.I.freelookSmoothMouse = v)
                .slider("Mouse smoothing", 4, 40, 1, "%.0f", () -> Config.I.freelookMouseSmooth, v -> Config.I.freelookMouseSmooth = (int) v)
                .cycle("Key mode", new String[]{"Hold", "Toggle"}, () -> Config.I.freelookToggle ? 1 : 0, v -> Config.I.freelookToggle = v == 1)
                .cycle("View", new String[]{"Behind", "In front"}, () -> Config.I.freelookFront ? 1 : 0, v -> Config.I.freelookFront = v == 1)
                .toggle("Invert Y", () -> Config.I.freelookInvertY, v -> Config.I.freelookInvertY = v)
                .note(() -> "Scroll while active = distance");

        // ================================================================ Music
        Module sp = add("Music", "Spotify", "Now-playing card with cover art, artist and progress.").hudEnable("spotify")
                .toggle("Album cover", () -> Config.I.showCover, v -> Config.I.showCover = v)
                .toggle("Song title", () -> Config.I.showTitle, v -> Config.I.showTitle = v)
                .toggle("Artist name", () -> Config.I.showArtist, v -> Config.I.showArtist = v)
                .toggle("Album name", () -> Config.I.showAlbum, v -> Config.I.showAlbum = v)
                .toggle("Progress bar", () -> Config.I.showProgress, v -> Config.I.showProgress = v)
                .toggle("Scrolling long text", () -> Config.I.spotMarquee, v -> Config.I.spotMarquee = v)
                .toggle("Equalizer bars", () -> Config.I.spotEq, v -> Config.I.spotEq = v)
                .toggle("Lyrics in card", () -> Config.I.showLyrics, v -> Config.I.showLyrics = v)
                .cycle("Cover size", new String[]{"32", "48", "64"},
                        () -> Config.I.coverSize <= 32 ? 0 : Config.I.coverSize <= 48 ? 1 : 2,
                        v -> Config.I.coverSize = new int[]{32, 48, 64}[v])
                .slider("Background", 0, 255, 5, "%.0f", () -> Config.I.bgOpacity, v -> Config.I.bgOpacity = (int) v)
                .note(() -> "Status: " + SpotifyClient.status)
                .action("Connect / Disconnect", s -> {
                    if (Config.I.refreshToken.isEmpty()) SpotifyClient.connect(); else SpotifyClient.disconnect();
                    Config.save();
                })
                .note(() -> "Redirect: 127.0.0.1:8888/callback");
        sp.clientIdField = true;

        add("Music", "Floating Lyrics", "Big synced lyrics that float over the game and animate.").hudEnable("lyrics")
                .cycle("Style", new String[]{"Slide", "Fade", "Pop", "Typewriter"}, () -> Config.I.lyricStyle, v -> Config.I.lyricStyle = v)
                .toggle("Karaoke highlight", () -> Config.I.lyricKaraoke, v -> Config.I.lyricKaraoke = v)
                .toggle("Glow", () -> Config.I.lyricGlow, v -> Config.I.lyricGlow = v)
                .toggle("Glass pill behind", () -> Config.I.lyricPill, v -> Config.I.lyricPill = v)
                .cycle("Lines", new String[]{"1", "3"}, () -> Config.I.lyricLines == 1 ? 0 : 1, v -> Config.I.lyricLines = v == 0 ? 1 : 3)
                .toggle("Animation", () -> Config.I.lyricAnim, v -> Config.I.lyricAnim = v)
                .cycle("Color", new String[]{"White", "Accent", "Rainbow"}, () -> Config.I.lyricColor, v -> Config.I.lyricColor = v)
                .slider("Timing offset", -1500, 1500, 50, "%.0f ms", () -> Config.I.lyricOffsetMs, v -> Config.I.lyricOffsetMs = (int) v)
                .scale("lyrics")
                .note(() -> "Needs Spotify connected")
                .action("Edit HUD layout", s -> mc.setScreen(new HudEditorScreen(s)));

        // ================================================================ Tools
        add("Tools", "Waypoints", "Saved coordinates with on-screen markers and Nether distance.")
                .enable(() -> Config.I.wpMarkers, v -> Config.I.wpMarkers = v)
                .cycle("Marker style", new String[]{"Square", "Diamond", "Ring"}, () -> Config.I.wpStyle, v -> Config.I.wpStyle = v)
                .toggle("Pulse animation", () -> Config.I.wpPulse, v -> Config.I.wpPulse = v)
                .toggle("Show names", () -> Config.I.wpLabels, v -> Config.I.wpLabels = v)
                .toggle("Show distance", () -> Config.I.wpShowDistance, v -> Config.I.wpShowDistance = v)
                .toggle("Nether distance hint", () -> Config.I.wpNetherHint, v -> Config.I.wpNetherHint = v)
                .slider("Max range", 0, 5000, 100, "%.0f", () -> Config.I.wpMaxRange, v -> Config.I.wpMaxRange = (int) v)
                .action("Open waypoint manager", s -> mc.setScreen(new WaypointScreen(s)))
                .note(() -> "Quick open key: B (0 range = any)");

        add("Tools", "Donut Tracker", "Tracks how much money you earn over a chosen period.").hudEnable("donut")
                .cycle("Period", DonutTracker.PERIOD_NAMES, () -> Config.I.donutPeriodIdx, v -> Config.I.donutPeriodIdx = v)
                .cycle("Balance line", DonutTracker.KEYWORDS, () -> Config.I.donutKeyword, v -> Config.I.donutKeyword = v)
                .scale("donut")
                .note(DonutTracker::status)
                .confirmAction("Reset tracker", "Click again to confirm", s -> DonutTracker.reset());

        add("Tools", "Donation Alerts", "A big animated scene when someone pays you.")
                .enable(() -> Config.I.donationEnabled, v -> Config.I.donationEnabled = v)
                .cycle("Minimum amount", DonationScene.MIN_NAMES, () -> Config.I.donationMin, v -> Config.I.donationMin = v)
                .slider("Duration", 3, 15, 1, "%.0f s", () -> Config.I.donationSeconds, v -> Config.I.donationSeconds = (int) v)
                .slider("Particles", 0, 200, 10, "%.0f%%", () -> Config.I.donationParticles, v -> Config.I.donationParticles = (int) v)
                .slider("Scene size", 0.6, 2.0, 0.1, "%.1fx", () -> Config.I.donationScale, v -> Config.I.donationScale = (float) v)
                .toggle("Screen flash", () -> Config.I.donationFlash, v -> Config.I.donationFlash = v)
                .toggle("Screen shake (10M+)", () -> Config.I.donationShake, v -> Config.I.donationShake = v)
                .action("Preview $100K", s -> DonationScene.push(PREVIEW_NAMES[0], 100_000, null))
                .action("Preview $1M", s -> DonationScene.push(PREVIEW_NAMES[1], 1_000_000, null))
                .action("Preview $10M", s -> DonationScene.push(PREVIEW_NAMES[2], 10_000_000, null))
                .action("Preview $100M", s -> DonationScene.push(PREVIEW_NAMES[3], 100_000_000, null))
                .note(() -> "Last: " + DonationScene.lastDonation())
                .note(() -> "Matched: " + (Payments.lastMatch.isEmpty() ? "nothing yet" : Payments.lastMatch))
                .note(() -> "Last $ chat line: " + (Payments.lastDollarLine.isEmpty() ? "none" : Payments.lastDollarLine));

        add("Tools", "Auction", "Auction any item. Every payment you receive counts as a bid.").hudEnable("auction")
                .onPress(() -> mc.setScreen(new AuctionScreen(null)))
                .cycle("Bid counting", Auction.MODE_NAMES, () -> Config.I.auctionBidMode, v -> Config.I.auctionBidMode = v)
                .action("Open auction setup", s -> mc.setScreen(new AuctionScreen(s)))
                .action("End auction now", s -> Auction.endNow())
                .confirmAction("Clear auction", "Click again to confirm", s -> Auction.clear())
                .scale("auction")
                .note(() -> Auction.S.active ? "Running: " + Auction.S.itemName : Auction.S.ended ? "Ended: " + Auction.S.itemName : "No auction yet");

        // ================================================================ Settings
        add("Settings", "Sounds", "Sound effects for toggles, menus and payments.")
                .enable(() -> Config.I.sfxEnabled, v -> Config.I.sfxEnabled = v)
                .slider("Volume", 0, 100, 5, "%.0f%%", () -> Config.I.sfxVolume, v -> Config.I.sfxVolume = (int) v)
                .toggle("Module on/off sounds", () -> Config.I.sfxToggle, v -> Config.I.sfxToggle = v)
                .toggle("Menu click sounds", () -> Config.I.sfxMenu, v -> Config.I.sfxMenu = v)
                .toggle("Payment & auction sounds", () -> Config.I.sfxPay, v -> Config.I.sfxPay = v)
                .action("Test: module ON", s -> Sfx.toggle(true))
                .action("Test: module OFF", s -> Sfx.toggle(false))
                .action("Test: payment jingle ($1M)", s -> Sfx.payment(2));

        add("Settings", "Theme", "Accent color and animation settings.")
                .cycle("Accent", Ui.ACCENT_NAMES, () -> Config.I.accent, v -> Config.I.accent = v)
                .toggle("Animations", () -> Config.I.animations, v -> Config.I.animations = v)
                .slider("Animation speed", 0.4, 2.5, 0.1, "%.1fx", () -> Config.I.animSpeed, v -> Config.I.animSpeed = (float) v);

        add("Settings", "HUD Editor", "Drag, scale and hide every HUD element.")
                .onPress(() -> mc.setScreen(new HudEditorScreen(null)))
                .action("Open HUD editor", s -> mc.setScreen(new HudEditorScreen(s)));

        add("Settings", "Reset", "Restore all defaults (keeps your Spotify login).")
                .confirmAction("Reset all settings", "Click again to confirm", s -> Config.resetAll());
    }
}
