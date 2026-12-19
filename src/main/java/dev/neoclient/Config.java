package dev.neoclient;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("neoclient.json");
    public static Config I = new Config();

    /** Position/scale/visibility of one HUD element. ax/ay are 0..1 fractions of the free screen space. */
    public static class HudPos {
        public float ax, ay, scale = 1f;
        public boolean enabled;
        public HudPos() {}
        public HudPos(float ax, float ay, float scale, boolean enabled) {
            this.ax = ax; this.ay = ay; this.scale = scale; this.enabled = enabled;
        }
    }

    public Map<String, HudPos> hud = new LinkedHashMap<>();
    /** Module name -> GLFW key code (absent/0 = unbound). */
    public Map<String, Integer> binds = new LinkedHashMap<>();

    public HudPos hud(String id) {
        HudPos p = hud.get(id);
        if (p == null) { p = new HudPos(); hud.put(id, p); }
        return p;
    }

    // ---- general / animations ----
    public int accent = 0;
    public boolean animations = true;
    public float animSpeed = 1f;

    // ---- sounds ----
    public boolean sfxEnabled = true, sfxToggle = true, sfxMenu = true, sfxPay = true;
    public int sfxVolume = 80;

    // ---- glass UI ----
    public boolean glassEnabled = true;
    public boolean glassBlur = true;
    public boolean glassHud = true;
    public int glassOpacity = 170;

    // ---- HUD elements ----
    public boolean showFps = true, showCoords = true, showFacing = true, chroma = true;
    public int infoBg = 144;
    public float chromaSpeed = 1f;
    public boolean keysMouse = true, keysSpace = true, keysSmooth = true;
    public boolean showClock = true, showSession = true, clock24 = true, clockSeconds = true;
    public int wpListMax = 4;

    // ---- visuals ----
    public boolean zoomEnabled = true;
    public int zoomFov = 30;
    public int zoomSpeed = 12;
    public boolean zoomScroll = true;
    public int zoomSens = 40;               // mouse sensitivity percent while zooming
    public boolean fullbright = false, clearWeather = false, cinematic = false;
    public int cinemaSize = 11;             // bar height, percent of screen
    public int tint = 0;
    public int tintIntensity = 50;          // percent

    // ---- freecam ----
    public boolean freecamEnabled = true;
    public float freecamSpeed = 1.0f;
    public float freecamSens = 1.0f;
    public int freecamBoost = 3;
    public boolean freecamScroll = true;
    public boolean freecamInvertY = false;
    public boolean freecamSmoothMove = true;    // false = instant start/stop
    public int freecamAccel = 14;
    public boolean freecamSmoothMouse = false;  // false = raw mouse
    public int freecamMouseSmooth = 18;

    // ---- freelook ----
    public boolean freelookEnabled = true;
    public float freelookSens = 1.0f;
    public float freelookDistance = 4.0f;
    public int freelookTurn = 1;                // 0 off, 1 smooth, 2 instant (player turns toward movement)
    public boolean freelookToggle = false;
    public boolean freelookFront = false;
    public boolean freelookInvertY = false;
    public boolean freelookSmoothMouse = false;
    public int freelookMouseSmooth = 18;

    // ---- Spotify ----
    public boolean showCover = true, showTitle = true, showArtist = true, showAlbum = false, showProgress = true;
    public boolean showLyrics = false;
    public boolean spotMarquee = true, spotEq = true;
    public int coverSize = 48;
    public int bgOpacity = 140;
    public int lyricOffsetMs = 0;
    public String spotifyClientId = "";
    public String refreshToken = "";

    // ---- floating lyrics ----
    public int lyricLines = 3;
    public boolean lyricAnim = true;
    public int lyricStyle = 0;                  // 0 slide, 1 fade, 2 pop, 3 typewriter
    public boolean lyricKaraoke = true, lyricGlow = true, lyricPill = false;
    public int lyricColor = 0;

    // ---- waypoints ----
    public boolean wpMarkers = true, wpShowDistance = true, wpNetherHint = true, wpPulse = true, wpLabels = true;
    public int wpStyle = 0;                     // 0 square, 1 diamond, 2 ring
    public int wpMaxRange = 0;

    // ---- donut tracker ----
    public int donutPeriodIdx = 4;
    public int donutKeyword = 0;

    // ---- donation alerts ----
    public boolean donationEnabled = true;
    public int donationMin = 1;                 // index into DonationScene.MIN
    public int donationSeconds = 6;
    public int donationParticles = 100;         // percent
    public boolean donationFlash = true, donationShake = true;
    public float donationScale = 1.0f;

    // ---- auction ----
    public int auctionBidMode = 0;              // 0 cumulative per player, 1 highest single payment

    public static void load() {
        try {
            if (Files.exists(FILE)) {
                Config c = GSON.fromJson(Files.readString(FILE), Config.class);
                if (c != null) I = c;
            }
        } catch (Exception e) {
            NeoClient.LOG.warn("Could not read config, using defaults", e);
        }
        I.fix();
        save();
    }

    public static void save() {
        try {
            Files.writeString(FILE, GSON.toJson(I));
        } catch (Exception e) {
            NeoClient.LOG.warn("Could not save config", e);
        }
    }

    /** Reset everything except the Spotify login. */
    public static void resetAll() {
        Config n = new Config();
        n.spotifyClientId = I.spotifyClientId;
        n.refreshToken = I.refreshToken;
        I = n;
        I.fix();
        save();
    }

    private void def(String id, float ax, float ay, float scale, boolean on) {
        if (!hud.containsKey(id)) hud.put(id, new HudPos(ax, ay, scale, on));
    }

    private static float cl(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }
    private static int cl(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    void fix() {
        if (hud == null) hud = new LinkedHashMap<>();
        if (binds == null) binds = new LinkedHashMap<>();
        def("info", 0f, 0f, 1f, true);
        def("keys", 0f, 0.55f, 1f, false);
        def("clock", 0f, 0.3f, 1f, false);
        def("wplist", 1f, 0.55f, 1f, false);
        def("spotify", 1f, 0f, 1f, true);
        def("lyrics", 0.5f, 0.8f, 1.5f, true);
        def("donut", 1f, 0.3f, 1f, false);
        def("auction", 0.5f, 0.02f, 1f, true);
        for (HudPos p : hud.values()) {
            p.ax = cl(p.ax, 0f, 1f); p.ay = cl(p.ay, 0f, 1f); p.scale = cl(p.scale, 0.4f, 4f);
        }
        accent = cl(accent, 0, Ui.ACCENTS.length - 1);
        animSpeed = cl(animSpeed, 0.4f, 2.5f);
        sfxVolume = cl(sfxVolume, 0, 100);
        zoomFov = cl(zoomFov, 10, 110);
        zoomSpeed = cl(zoomSpeed, 3, 40);
        zoomSens = cl(zoomSens, 10, 100);
        cinemaSize = cl(cinemaSize, 4, 25);
        tint = cl(tint, 0, Hud.TINTS.length - 1);
        tintIntensity = cl(tintIntensity, 5, 100);
        freecamSpeed = cl(freecamSpeed, 0.05f, 12f);
        freecamSens = cl(freecamSens, 0.1f, 3f);
        freelookSens = cl(freelookSens, 0.1f, 3f);
        freelookDistance = cl(freelookDistance, 1.5f, 10f);
        freecamBoost = cl(freecamBoost, 1, 8);
        freecamAccel = cl(freecamAccel, 3, 40);
        freecamMouseSmooth = cl(freecamMouseSmooth, 4, 40);
        freelookMouseSmooth = cl(freelookMouseSmooth, 4, 40);
        freelookTurn = cl(freelookTurn, 0, 2);
        coverSize = cl(coverSize, 16, 96);
        bgOpacity = cl(bgOpacity, 0, 255);
        infoBg = cl(infoBg, 0, 255);
        chromaSpeed = cl(chromaSpeed, 0.2f, 4f);
        glassOpacity = cl(glassOpacity, 60, 240);
        wpListMax = cl(wpListMax, 1, 8);
        lyricLines = lyricLines == 1 ? 1 : 3;
        lyricColor = cl(lyricColor, 0, 2);
        lyricStyle = cl(lyricStyle, 0, 3);
        wpStyle = cl(wpStyle, 0, 2);
        donutPeriodIdx = cl(donutPeriodIdx, 0, DonutTracker.PERIOD_MIN.length - 1);
        donutKeyword = cl(donutKeyword, 0, DonutTracker.KEYWORDS.length - 1);
        donationMin = cl(donationMin, 0, DonationScene.MIN.length - 1);
        donationSeconds = cl(donationSeconds, 3, 15);
        donationParticles = cl(donationParticles, 0, 200);
        donationScale = cl(donationScale, 0.6f, 2f);
        auctionBidMode = cl(auctionBidMode, 0, 1);
        wpMaxRange = cl(wpMaxRange, 0, 100000);
        if (spotifyClientId == null) spotifyClientId = "";
        if (refreshToken == null) refreshToken = "";
    }
}
