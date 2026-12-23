package dev.mikey.botanygardens.client.kit;

import io.github.watdafawx.foxui.GuiKitTheme;
import io.github.watdafawx.foxui.KitBackdrop;
import io.github.watdafawx.foxui.KitPopovers;
import io.github.watdafawx.foxui.KitPreferences;
import io.github.watdafawx.foxui.KitScale;
import io.github.watdafawx.foxui.KitScalePrefs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * This mod's side of Fox UI: where the GUI choices are stored, and the loader events routed into the shared popovers,
 * per-screen GUI scale and Frosted Glass backdrop. Everything else (popover, display cog, scale swap) is Fox UI's.
 */
public final class GardenKit {
    public static final KitPopovers POPOVERS = new KitPopovers();
    /** Keys: {@code theme}, {@code glass} and one scale per screen ({@code garden_pot}). */
    public static final KitPreferences PREFS = KitPreferences.inFile(new KitScalePrefs(
            FMLPaths.CONFIGDIR.get().resolve("botanygardens-client-gui.properties"),
            "Botany Gardens client GUI: theme (AUTO/LIGHT/DARK), glass and GUI scale per screen (0 = game, -1 = auto, n = fixed)"));

    private static boolean installed;

    private GardenKit() {
    }

    /**
     * What a Frosted Glass screen draws behind itself: the world, blurred once per frame, under the theme's light dim.
     * Call before the screen draws anything.
     */
    public static void glassBackdrop(GuiGraphics gg, GuiKitTheme theme, int width, int height, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            KitBackdrop.blur(gg, mc.gameRenderer.blurEffect, partialTick);
        }
        KitBackdrop.dim(gg, theme, 0, 0, width, height);
    }

    /** Once, from client setup. */
    public static void init() {
        if (installed) {
            return;
        }
        installed = true;
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((RenderFrameEvent.Pre e) -> KitBackdrop.beginFrame());
        bus.addListener((ScreenEvent.Opening e) -> KitScale.onOpening(e.getNewScreen()));
        bus.addListener((ClientTickEvent.Post e) -> KitScale.onTick());

        // A screen being (re)built drops its old popovers, its init() attaches fresh ones; a closed one would stay in memory.
        bus.addListener((ScreenEvent.Init.Pre e) -> POPOVERS.forget(e.getScreen()));
        bus.addListener((ScreenEvent.Closing e) -> POPOVERS.forget(e.getScreen()));
        bus.addListener((ScreenEvent.Render.Post e) ->
                POPOVERS.render(e.getScreen(), e.getGuiGraphics(), e.getMouseX(), e.getMouseY(), e.getPartialTick()));

        // Releases and drags go in even with no popover open: Fox UI also takes the release of the click that closed one.
        bus.addListener((ScreenEvent.MouseButtonPressed.Pre e) -> {
            if (POPOVERS.mouseClicked(e.getScreen(), e.getMouseX(), e.getMouseY(), e.getButton())) {
                e.setCanceled(true);
            }
        });
        bus.addListener((ScreenEvent.MouseButtonReleased.Pre e) -> {
            if (POPOVERS.mouseReleased(e.getScreen(), e.getMouseX(), e.getMouseY(), e.getButton())) {
                e.setCanceled(true);
            }
        });
        bus.addListener((ScreenEvent.MouseDragged.Pre e) -> {
            if (POPOVERS.mouseDragged(e.getScreen(), e.getMouseX(), e.getMouseY(), e.getMouseButton(), e.getDragX(), e.getDragY())) {
                e.setCanceled(true);
            }
        });
        bus.addListener((ScreenEvent.MouseScrolled.Pre e) -> {
            if (POPOVERS.mouseScrolled(e.getScreen(), e.getMouseX(), e.getMouseY(), e.getScrollDeltaX(), e.getScrollDeltaY())) {
                e.setCanceled(true);
            }
        });
        bus.addListener((ScreenEvent.KeyPressed.Pre e) -> {
            if (POPOVERS.keyPressed(e.getScreen(), e.getKeyCode(), e.getScanCode(), e.getModifiers())) {
                e.setCanceled(true);
            }
        });
        bus.addListener((ScreenEvent.CharacterTyped.Pre e) -> {
            if (POPOVERS.charTyped(e.getScreen(), e.getCodePoint(), e.getModifiers())) {
                e.setCanceled(true);
            }
        });
    }
}
