package dev.mikey.botanygardens.client.kit;

import com.mojang.blaze3d.platform.Window;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * A GUI scale per kit screen that is separate from the game's. Saved values: {@link #AUTO} picks the largest scale that leaves the
 * screen at least its fit size in GUI pixels, 0 follows the game, n is a fixed scale (the window still caps it to what fits, like the
 * vanilla option).
 *
 * <p>Minecraft keeps one scale on the window, so this swaps it while a {@link KitScaled} screen is open: the opening event runs
 * before the new screen lays itself out (so it starts at the right size), and a tick check puts the game's scale back once the
 * screen is gone or re-applies it after a window resize.
 */
public final class KitScale {
    public static final int AUTO = -1;
    private static boolean installed;

    private KitScale() {
    }

    /** Call once from client setup. Also installs the popover event routing. */
    public static void init() {
        if (installed)
            return;

        installed = true;
        KitPopovers.init();
        NeoForge.EVENT_BUS.addListener(KitScale::onScreenOpening);
        NeoForge.EVENT_BUS.addListener(KitScale::onClientTick);
    }

    /** What the window's scale should be for the given screen. */
    private static double target(Minecraft mc, Screen s) {
        Window w = mc.getWindow();
        if (s instanceof KitScaled ks) {
            KitScaleBinding binding = ks.scaleBinding();
            int pref = binding.get();
            if (pref == AUTO)
                return binding.autoScale(w.getWidth(), w.getHeight());
            return w.calculateScale(pref > 0 ? pref : mc.options.guiScale().get(), mc.isEnforceUnicode());
        }
        return w.calculateScale(mc.options.guiScale().get(), mc.isEnforceUnicode());
    }

    private static void onScreenOpening(ScreenEvent.Opening event) {
        Minecraft mc = Minecraft.getInstance();
        Window w = mc.getWindow();
        double want = target(mc, event.getNewScreen());
        if (w.getGuiScale() != want)
            w.setGuiScale(want);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Screen s = mc.screen;
        Window w = mc.getWindow();
        if (s == null || !(s instanceof KitScaled)) {
            // Closing to the world fires no Opening event, so the HUD would keep the screen's scale until a resize.
            if (s == null && w.getGuiScale() != target(mc, null))
                mc.resizeDisplay();
            return;
        }
        double want = target(mc, s);
        if (w.getGuiScale() != want) {
            w.setGuiScale(want);
            s.resize(mc, w.getGuiScaledWidth(), w.getGuiScaledHeight());
        }
    }

    /** Largest whole scale with at least {@code fitW} x {@code fitH} GUI pixels; never below 1. */
    public static int autoScale(int framebufferW, int framebufferH, int fitW, int fitH) {
        int s = 1;
        while (s < 8 && framebufferW / (s + 1) >= fitW && framebufferH / (s + 1) >= fitH)
            s++;
        return s;
    }

    /** The largest scale the window allows (what the vanilla option calls Auto). */
    public static int windowMax() {
        Minecraft mc = Minecraft.getInstance();
        return mc.getWindow().calculateScale(0, mc.isEnforceUnicode());
    }

    /** Applies the open screen's scale at once (after the slider was released); rebuilds the screen if it changed. */
    public static void apply() {
        Minecraft mc = Minecraft.getInstance();
        Screen s = mc.screen;
        if (s == null)
            return;

        Window w = mc.getWindow();
        double want = target(mc, s);
        if (w.getGuiScale() != want) {
            w.setGuiScale(want);
            s.resize(mc, w.getGuiScaledWidth(), w.getGuiScaledHeight());
        }
    }
}
