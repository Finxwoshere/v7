package dev.neoclient;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class NeoClient implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("neoclient");
    public static final long SESSION_START = System.currentTimeMillis();

    private static KeyBinding zoomKey, menuKey, freecamKey, freelookKey, waypointKey;
    private static boolean sensSaved, nightVisionByUs;
    private static double savedSens;

    @Override
    public void onInitializeClient() {
        Config.load();
        Waypoints.load();
        DonutTracker.load();
        Auction.load();

        KeyBinding.Category cat = KeyBinding.Category.create(Identifier.of("neoclient", "keys"));
        zoomKey = reg("key.neoclient.zoom", GLFW.GLFW_KEY_C, cat);
        menuKey = reg("key.neoclient.menu", GLFW.GLFW_KEY_RIGHT_SHIFT, cat);
        freecamKey = reg("key.neoclient.freecam", GLFW.GLFW_KEY_F6, cat);
        freelookKey = reg("key.neoclient.freelook", GLFW.GLFW_KEY_LEFT_ALT, cat);
        waypointKey = reg("key.neoclient.waypoints", GLFW.GLFW_KEY_B, cat);

        ClientTickEvents.START_CLIENT_TICK.register(NeoClient::startTick);
        ClientTickEvents.END_CLIENT_TICK.register(NeoClient::endTick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
            CameraControl.stop(mc);
            restoreSens(mc);
            DonutTracker.flush();
            Waypoints.save();
            Auction.save();
            Config.save();
        });

        Hud.init();
        Payments.init();
        SpotifyClient.start();
    }

    private static KeyBinding reg(String name, int key, KeyBinding.Category cat) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding(name, InputUtil.Type.KEYSYM, key, cat));
    }

    /** Runs before the game processes input this tick. */
    private static void startTick(MinecraftClient mc) {
        Config c = Config.I;
        ModuleKeys.tick(mc);
        boolean inGame = mc.player != null && mc.currentScreen == null;

        while (freecamKey.wasPressed()) {
            if (inGame) CameraControl.toggleFreecam(mc);
        }

        boolean edge = false;
        while (freelookKey.wasPressed()) edge = true;
        if (ModuleKeys.consumeEdge("Freelook")) edge = true;
        boolean held = freelookKey.isPressed() || ModuleKeys.down("Freelook");
        if (c.freelookToggle) {
            if (edge && inGame) CameraControl.toggleFreelook(mc);
        } else {
            if (inGame && held) CameraControl.startFreelook(mc);
            else CameraControl.stopFreelook(mc);
        }

        CameraControl.tickStart(mc);
    }

    private static void endTick(MinecraftClient mc) {
        Config c = Config.I;
        Sfx.pump();

        while (menuKey.wasPressed()) {
            if (mc.currentScreen == null) mc.setScreen(new SettingsScreen());
        }
        while (waypointKey.wasPressed()) {
            if (mc.currentScreen == null && mc.player != null) mc.setScreen(new WaypointScreen(null));
        }

        // Zoom: smooth FOV is applied in GameRendererMixin; here we only toggle it and calm the mouse
        boolean wantZoom = c.zoomEnabled && mc.currentScreen == null && (zoomKey.isPressed() || ModuleKeys.down("Zoom"));
        ZoomControl.setActive(wantZoom);
        if (wantZoom && !sensSaved) {
            savedSens = mc.options.getMouseSensitivity().getValue();
            mc.options.getMouseSensitivity().setValue(savedSens * c.zoomSens / 100.0);
            sensSaved = true;
        } else if (!wantZoom && sensSaved) {
            restoreSens(mc);
        }

        // Fullbright: client-side night vision (purely visual, the server never sees it)
        ClientPlayerEntity p = mc.player;
        if (p == null) {
            nightVisionByUs = false;
        } else if (c.fullbright) {
            StatusEffectInstance e = p.getStatusEffect(StatusEffects.NIGHT_VISION);
            if (e == null || e.getDuration() < 300) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 1200, 0, false, false, false));
                nightVisionByUs = true;
            }
        } else if (nightVisionByUs) {
            p.removeStatusEffect(StatusEffects.NIGHT_VISION);
            nightVisionByUs = false;
        }

        if (c.clearWeather && mc.world != null) {
            mc.world.setRainGradient(0f);
            mc.world.setThunderGradient(0f);
        }

        DonutTracker.tick(mc);
        Auction.tick(mc);
    }

    private static void restoreSens(MinecraftClient mc) {
        if (!sensSaved) return;
        mc.options.getMouseSensitivity().setValue(savedSens);
        sensSaved = false;
    }
}
