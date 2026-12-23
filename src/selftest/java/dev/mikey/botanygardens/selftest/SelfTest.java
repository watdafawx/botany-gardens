package dev.mikey.botanygardens.selftest;

import dev.mikey.botanygardens.client.kit.GardenKit;
import com.mojang.logging.LogUtils;
import dev.mikey.botanygardens.block.entity.GardenBlockEntity;
import dev.mikey.botanygardens.block.entity.GardenCell;
import dev.mikey.botanygardens.block.menu.CellProgressData;
import dev.mikey.botanygardens.block.menu.GardenScreen;
import io.github.watdafawx.foxui.GuiKitTheme;
import io.github.watdafawx.foxui.KitBackdrop;
import io.github.watdafawx.foxui.KitScale;
import dev.mikey.botanygardens.init.ModBlocks;
import dev.mikey.botanygardens.init.ModItems;
import net.darkhax.botanypots.common.impl.block.entity.BotanyPotBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Dev-only in-game selftest (see the neoforge-ingame-selftest skill for the pattern). Lives in the
 * {@code selftest} source set, so it is never part of the shipped jar. Run: {@code build.bat runSelftest}
 * (on rig, see AGENTS/CLAUDE notes). Writes {@code run-selftest/botanygardens-selftest.txt} and
 * screenshots {@code run-selftest/screenshots/bg-selftest-NN-name.png}, then quits.
 *
 * <p>Covers: Garden Pot crop/soil resolution parity with a regular Botany Pot, incl. Mystical Everything's
 * per-stack {@code CropOverride} seeds (skipped, not failed, when that mod is absent).
 */
@EventBusSubscriber(modid = "botanygardens", value = Dist.CLIENT)
public final class SelfTest {

    private static final Logger LOG = LogUtils.getLogger();
    private static final String WORLD = "bg-selftest";
    private static final boolean AUTO = !System.getProperty("botanygardens.selftest", "").isEmpty();
    private static final boolean ME = ModList.get() != null && ModList.get().isLoaded("mysticaleverything");
    private static final int SETTLE = 30;

    private SelfTest() {}

    // ---------------------------------------------------------------------------------------------
    // Scenarios
    // ---------------------------------------------------------------------------------------------

    private static BlockPos gardenPos;
    private static BlockPos potPos;

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    /** A Mystical Everything template seed carrying {@code resource}, exactly the shape its own data has. */
    private static ItemStack everythingSeed(ServerPlayer p, String resourceItemId) {
        ItemStack seed = new ItemStack(item("mysticaleverything:everything_crop"));
        CompoundTag stack = new CompoundTag();
        stack.putString("id", resourceItemId);
        stack.putInt("count", 1);
        CompoundTag resource = new CompoundTag();
        resource.putString("type", "item");
        resource.put("Item", stack);
        CompoundTag root = new CompoundTag();
        root.put("resource", resource);
        seed.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
        return seed;
    }

    private static GardenBlockEntity garden(ServerPlayer p) {
        return (GardenBlockEntity) p.serverLevel().getBlockEntity(gardenPos);
    }

    private static void suite(List<Seq> out) {
        final Item pot = item("botanypots:terracotta_botany_pot");
        out.add(new Seq("setup")
                .run(SelfTest::ensure1080)
                .run(SelfTest::writeOldSettings)
                .onServerRun(p -> {
                    ServerLevel level = p.serverLevel();
                    p.getInventory().clearContent();
                    gardenPos = p.blockPosition().offset(3, 0, 0);
                    potPos = p.blockPosition().offset(3, 0, 3);
                    level.setBlockAndUpdate(gardenPos, ModBlocks.GARDEN.get().defaultBlockState());
                    level.setBlockAndUpdate(potPos, ((net.minecraft.world.item.BlockItem) pot).getBlock().defaultBlockState());
                    GardenBlockEntity g = garden(p);
                    fill(g.getCell(0), pot, new ItemStack(Items.DIRT), ME ? everythingSeed(p, "minecraft:diamond") : new ItemStack(Items.ALLIUM));
                    fill(g.getCell(1), pot, new ItemStack(Items.DIRT), ME ? everythingSeed(p, "minecraft:emerald") : new ItemStack(Items.POPPY));
                    fill(g.getCell(2), pot, new ItemStack(Items.DIRT), new ItemStack(Items.ALLIUM));
                    g.setChanged();
                    BotanyPotBlockEntity regular = (BotanyPotBlockEntity) level.getBlockEntity(potPos);
                    regular.setSoilItem(new ItemStack(Items.DIRT));
                    regular.setSeed(ME ? everythingSeed(p, "minecraft:diamond") : new ItemStack(Items.ALLIUM));
                })
                .waitTicks(SETTLE));

        out.add(new Seq("resolution")
                .check("every-planted-cell-resolves-a-crop", () -> onServer(p -> {
                    List<String> f = new ArrayList<>();
                    GardenBlockEntity g = garden(p);
                    for (int i = 0; i < 3; i++) {
                        if (g.getContext(i).getCrop() == null) f.add("cell " + i + " seed " + g.getCell(i).seed + " resolved no crop");
                        if (g.getRequiredGrowthTicks(i) <= 0) f.add("cell " + i + " required growth ticks " + g.getRequiredGrowthTicks(i));
                    }
                    return f;
                }))
                .check("cells-actually-grow", () -> onServer(p -> {
                    List<String> f = new ArrayList<>();
                    GardenBlockEntity g = garden(p);
                    for (int i = 0; i < 3; i++) {
                        if (g.getGrowthProgress(i) <= 0f) f.add("cell " + i + " progress stayed 0 (growthTime=" + g.getCell(i).growthTime.getTicks() + ")");
                    }
                    return f;
                }))
                .check("parity-with-regular-botany-pot", () -> onServer(p -> {
                    List<String> f = new ArrayList<>();
                    GardenBlockEntity g = garden(p);
                    BotanyPotBlockEntity r = (BotanyPotBlockEntity) p.serverLevel().getBlockEntity(potPos);
                    if (r.getOrInvalidateCrop() == null) f.add("regular pot resolved no crop for its seed (test setup bad)");
                    if (r.growthTime() <= 0f) f.add("regular pot did not grow");
                    int garden0 = g.getRequiredGrowthTicks(0);
                    int regular = r.getRequiredGrowthTicks();
                    if (garden0 != regular) f.add("required growth ticks garden cell0=" + garden0 + " regular pot=" + regular);
                    return f;
                })));

        if (ME) {
            out.add(new Seq("each-seed-drops-its-own-resource")
                    .onServerRun(p -> {
                        GardenBlockEntity g = garden(p);
                        int budget = 60000;
                        while (budget-- > 0 && !(hasEssence(g, "minecraft:diamond") && hasEssence(g, "minecraft:emerald"))) {
                            GardenBlockEntity.tick(p.serverLevel(), gardenPos, g.getBlockState(), g);
                        }
                        LOG.info("selftest: fast-forwarded garden, budget left {}", budget);
                    })
                    .check("diamond-cell-and-emerald-cell-both-harvested", () -> onServer(p -> {
                        List<String> f = new ArrayList<>();
                        GardenBlockEntity g = garden(p);
                        if (!hasEssence(g, "minecraft:diamond")) f.add("no diamond essence in output bank (cell 0 never harvested its own resource)");
                        if (!hasEssence(g, "minecraft:emerald")) f.add("no emerald essence in output bank (cell 1 never harvested its own resource)");
                        if (!f.isEmpty()) f.add("DEBUG output=" + g.output.stream().filter(x -> !x.isEmpty()).toList()
                                + " growth=" + g.getCell(0).growthTime.getTicks() + "/" + g.getRequiredGrowthTicks(0)
                                + "," + g.getCell(1).growthTime.getTicks() + "/" + g.getRequiredGrowthTicks(1)
                                + "," + g.getCell(2).growthTime.getTicks() + "/" + g.getRequiredGrowthTicks(2));
                        return f;
                    })));
        }

        out.add(new Seq("gui")
                .onServerRun(p -> p.openMenu(garden(p)))
                .waitUntil(() -> Minecraft.getInstance().screen instanceof GardenScreen, 100, "garden screen never opened")
                .waitTicks(SETTLE)
                .check("gui-open", () -> List.of())
                .check("settings-from-1.0.0-still-read", () -> {
                    List<String> f = new ArrayList<>();
                    expect(f, gs().devTheme().dark, "old theme=DARK not applied");
                    expect(f, !gs().devTheme().glass, "glass on without a glass key");
                    expect(f, Minecraft.getInstance().getWindow().getGuiScale() == 2.0, "old garden_pot=2 not applied, window scale " + Minecraft.getInstance().getWindow().getGuiScale());
                    return f;
                })
                .run(() -> {
                    // Shift-click an Everything seed from the player inventory: must be accepted into a seed column.
                    if (!ME) return;
                    onServer(p -> {
                        p.getInventory().setItem(9, everythingSeed(p, "minecraft:gold_ingot"));
                        return null;
                    });
                })
                .waitTicks(10)
                .run(() -> {
                    if (!ME) return;
                    Minecraft mc = Minecraft.getInstance();
                    for (Slot s : mc.player.containerMenu.slots) {
                        if (s.container == mc.player.getInventory() && s.hasItem() && s.getItem().is(item("mysticaleverything:everything_crop"))) {
                            mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId, s.index, 0, ClickType.QUICK_MOVE, mc.player);
                            return;
                        }
                    }
                })
                .waitTicks(10)
                .check("shift-click-accepts-everything-seed", () -> {
                    if (!ME) return List.of();
                    return onServer(p -> {
                        List<String> f = new ArrayList<>();
                        if (!p.getInventory().getItem(9).isEmpty()) f.add("seed stayed in player inventory (quick-insert refused it)");
                        GardenBlockEntity g = garden(p);
                        boolean found = false;
                        for (int i = 3; i < GardenBlockEntity.GRID_SIZE; i++) found |= !g.getCell(i).seed.isEmpty();
                        if (!found) f.add("no extra seed landed in a free cell");
                        return f;
                    });
                })
                .run(() -> Minecraft.getInstance().setScreen(null)));

        out.add(guiKit());
        out.add(blockLook());
        out.add(popoverInContainer());
        out.add(glass());
    }

    // ---------------------------------------------------------------------------------------------
    // GUI kit scenario: both themes, the display cog + popover, scale steps, layout fit, cell tick boxes
    // ---------------------------------------------------------------------------------------------

    private static GardenScreen gs() {
        return Minecraft.getInstance().screen instanceof GardenScreen g ? g : null;
    }

    /** A real press and release at the widget's centre, routed like mouse input (popover first, then the screen). */
    private static void clickWidget(AbstractWidget w) {
        GardenKit.POPOVERS.click(Minecraft.getInstance().screen, w.getX() + w.getWidth() / 2.0, w.getY() + w.getHeight() / 2.0);
    }

    private static void expect(List<String> f, boolean ok, String msg) {
        if (!ok) f.add(msg);
    }

    /** Every check and screenshot runs in a 1920x1080 window, the size screens are laid out and judged at. */
    private static void ensure1080() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow().getWidth() != 1920 || mc.getWindow().getHeight() != 1080) {
            org.lwjgl.glfw.GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1920, 1080);
        }
    }

    /** Widgets stay on screen, and an icon button (the cog) overlaps no other widget. */
    private static List<String> widgetsInBounds(String when) {
        List<String> f = new ArrayList<>();
        GardenScreen g = gs();
        if (g == null) return List.of(when + ": no garden screen");
        List<AbstractWidget> widgets = g.children().stream().filter(c -> c instanceof AbstractWidget w && w.visible).map(c -> (AbstractWidget) c).toList();
        for (AbstractWidget w : widgets) {
            if (w.getX() < 0 || w.getY() < 0 || w.getX() + w.getWidth() > g.width || w.getY() + w.getHeight() > g.height) {
                f.add(when + ": widget @(" + w.getX() + "," + w.getY() + "," + w.getWidth() + "x" + w.getHeight() + ") is outside " + g.width + "x" + g.height);
            }
        }
        for (AbstractWidget a : widgets) {
            if (!(a instanceof io.github.watdafawx.foxui.KitIconButton)) continue;
            expect(f, a.getWidth() >= 15 && a.getHeight() >= 15, when + ": icon button smaller than 15 px (" + a.getWidth() + "x" + a.getHeight() + ")");
            for (AbstractWidget b : widgets) {
                if (a != b && a.getX() < b.getX() + b.getWidth() && b.getX() < a.getX() + a.getWidth()
                        && a.getY() < b.getY() + b.getHeight() && b.getY() < a.getY() + a.getHeight()) {
                    f.add(when + ": icon button @(" + a.getX() + "," + a.getY() + "," + a.getWidth() + "x" + a.getHeight() + ") overlaps widget @("
                            + b.getX() + "," + b.getY() + "," + b.getWidth() + "x" + b.getHeight() + ")");
                }
            }
        }
        return f;
    }

    private static List<String> layoutFits(String when) {
        List<String> f = new ArrayList<>();
        GardenScreen g = gs();
        if (g == null) return List.of(when + ": no garden screen");
        Screen s = g;
        expect(f, g.devLeft() >= 0 && g.devTop() >= 0 && g.devLeft() + g.devWidth() <= s.width && g.devTop() + g.devHeight() <= s.height,
                when + ": panel " + g.devWidth() + "x" + g.devHeight() + " at " + g.devLeft() + "," + g.devTop() + " does not fit " + s.width + "x" + s.height + " gui px");
        return f;
    }

    private static List<String> themeChecks(boolean wantDark) {
        List<String> f = new ArrayList<>();
        GardenScreen g = gs();
        if (g == null) return List.of("no garden screen");
        GuiKitTheme t = g.devTheme();
        log("    " + t.contrastSummary());
        expect(f, t.dark == wantDark, "theme dark=" + t.dark + ", wanted " + wantDark);
        expect(f, GuiKitTheme.contrastRatio(t.text, t.panelBg) >= 4.5, "text contrast on panel " + GuiKitTheme.contrastRatio(t.text, t.panelBg));
        expect(f, GuiKitTheme.contrastRatio(t.muted, t.panelBg) >= 4.5, "muted contrast on panel " + GuiKitTheme.contrastRatio(t.muted, t.panelBg));
        expect(f, GuiKitTheme.contrastRatio(t.btnText, t.btnBg) >= 4.5, "button text contrast " + GuiKitTheme.contrastRatio(t.btnText, t.btnBg));
        return f;
    }

    private static Seq guiKit() {
        return new Seq("gui-kit")
                .run(() -> {
                    // A big, known window so panel-fit checks mean something (the dev window defaults to 854x480).
                    Minecraft mc = Minecraft.getInstance();
                    org.lwjgl.glfw.GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1920, 1080);
                    // The game's own GUI scale: 3, the usual 1080p choice (vanilla Auto would be 4, where the 312 px tall panel
                    // cannot fit 270 gui px; the cog's Auto step exists for that, and is asserted below).
                    mc.options.guiScale().set(3);
                    mc.resizeDisplay();
                    GardenKit.PREFS.saveThemeMode(GuiKitTheme.Mode.LIGHT);
                    GardenKit.PREFS.saveScale("garden_pot", 0);
                })
                .waitTicks(20)
                .onServerRun(p -> {
                    GardenBlockEntity g = garden(p);
                    g.setItem(GardenBlockEntity.CELL_SLOTS, new ItemStack(Items.WHEAT, 17));
                    g.setItem(GardenBlockEntity.CELL_SLOTS + 1, new ItemStack(Items.CARROT, 5));
                    g.setItem(GardenBlockEntity.CELL_SLOTS + 2, new ItemStack(Items.DIAMOND, 2));
                    g.setItem(GardenBlockEntity.CELL_SLOTS + GardenBlockEntity.OUTPUT_SLOTS, new ItemStack(ModItems.SPEED_UPGRADE.get()));
                    g.energy.receiveEnergy(40000, false);
                    g.setChanged();
                    p.openMenu(g);
                })
                .waitUntil(() -> gs() != null, 100, "garden screen never opened (gui-kit)")
                .waitTicks(SETTLE)
                .check("kit-light", () -> {
                    List<String> f = themeChecks(false);
                    f.addAll(layoutFits("game scale"));
                    f.addAll(widgetsInBounds("game scale"));
                    expect(f, Minecraft.getInstance().getResourceManager().getResource(io.github.watdafawx.foxui.KitSprites.KIT_ICONS).isPresent(), "Fox UI icon sheet missing");
                    expect(f, Minecraft.getInstance().getWindow().getWidth() == 1920 && Minecraft.getInstance().getWindow().getHeight() == 1080,
                            "window is " + Minecraft.getInstance().getWindow().getWidth() + "x" + Minecraft.getInstance().getWindow().getHeight() + ", not 1920x1080");
                    expect(f, gs().devDisplay().devTrigger() != null, "no display cog");
                    expect(f, gs().devCellToggles().size() == GardenBlockEntity.GRID_SIZE, "cell tick boxes " + gs().devCellToggles().size());
                    return f;
                })
                // --- cell tick box: a real click flips the server-side cell, the box follows the synced state
                .run(() -> clickWidget(gs().devCellToggles().get(0)))
                .waitTicks(20)
                .check("kit-cell-toggle-off", () -> {
                    List<String> f = new ArrayList<>();
                    expect(f, !onServer(p -> garden(p).getCell(0).enabled), "server cell 0 still enabled after the tick box click");
                    expect(f, !gs().devCellToggles().get(0).isChecked(), "tick box 0 still ticked");
                    expect(f, gs().getMenu().getCellProgress(0) == CellProgressData.DISABLED, "menu progress for cell 0 is not DISABLED");
                    return f;
                })
                .run(() -> clickWidget(gs().devCellToggles().get(0)))
                .waitTicks(20)
                .check("kit-cell-toggle-on", () -> {
                    List<String> f = new ArrayList<>();
                    expect(f, onServer(p -> garden(p).getCell(0).enabled), "server cell 0 not re-enabled");
                    expect(f, gs().devCellToggles().get(0).isChecked(), "tick box 0 not ticked again");
                    return f;
                })
                // --- display cog: plain click opens the popover titled Display with both theme buttons
                .run(() -> clickWidget(gs().devDisplay().devTrigger()))
                .waitTicks(8)
                .check("kit-light-popover", () -> {
                    List<String> f = new ArrayList<>();
                    expect(f, GardenKit.POPOVERS.open(gs()) != null, "cog click did not open the popover");
                    expect(f, gs().devDisplay().devThemeButtons().size() == 2, "theme buttons " + gs().devDisplay().devThemeButtons().size());
                    expect(f, gs().devDisplay().devScaleLabel().equals("Game"), "scale label " + gs().devDisplay().devScaleLabel() + " (default must be Game)");
                    return f;
                })
                // click the Dark choice inside the popover: theme switches live, popover stays open
                .run(() -> clickWidget(gs().devDisplay().devThemeButtons().get(1)))
                .waitTicks(8)
                .check("kit-dark-popover", () -> {
                    List<String> f = themeChecks(true);
                    expect(f, GardenKit.POPOVERS.open(gs()) != null, "popover closed after picking a theme");
                    expect(f, GardenKit.PREFS.themeMode() == GuiKitTheme.Mode.DARK, "dark was not saved");
                    return f;
                })
                .run(() -> GardenKit.POPOVERS.keyPressed(gs(), org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE, 0, 0))
                .waitTicks(8)
                .check("kit-dark", () -> {
                    List<String> f = themeChecks(true);
                    expect(f, GardenKit.POPOVERS.open(gs()) == null, "Esc did not close the popover");
                    expect(f, gs() != null, "Esc closed the whole screen instead of just the popover");
                    return f;
                })
                // Ctrl+click on the cog flips light/dark at once
                .run(() -> gs().devDisplay().press(true, false))
                .waitTicks(6)
                .check("kit-ctrl-click-to-light", () -> themeChecks(false))
                .run(() -> gs().devDisplay().press(true, false))
                .waitTicks(6)
                .check("kit-ctrl-click-back-to-dark", () -> themeChecks(true))
                // --- scale: open the popover, commit a step (what releasing the slider does); the screen rebuilds and the popover reopens
                .run(() -> gs().devDisplay().press(false, false))
                .waitTicks(6)
                .run(() -> gs().devDisplay().devSetScaleStep(3)) // 0 Game, 1 Auto, 2 = 1x, 3 = 2x
                .waitTicks(12)
                .check("kit-scale-2x", () -> {
                    List<String> f = layoutFits("2x");
                    f.addAll(widgetsInBounds("2x"));
                    expect(f, Minecraft.getInstance().getWindow().getGuiScale() == 2.0, "window scale " + Minecraft.getInstance().getWindow().getGuiScale() + ", wanted 2");
                    expect(f, GardenKit.PREFS.scale("garden_pot") == 2, "saved scale " + GardenKit.PREFS.scale("garden_pot"));
                    expect(f, GardenKit.POPOVERS.open(gs()) != null, "popover did not reopen on the rebuilt screen");
                    expect(f, gs().devDisplay().devScaleLabel().equals("2x"), "slider label " + gs().devDisplay().devScaleLabel());
                    return f;
                })
                // Shift+click steps to the next scale (3x)
                .run(() -> gs().devDisplay().press(false, true))
                .waitTicks(12)
                .check("kit-scale-shift-click", () -> {
                    List<String> f = new ArrayList<>();
                    expect(f, Minecraft.getInstance().getWindow().getGuiScale() == 3.0, "window scale after shift+click " + Minecraft.getInstance().getWindow().getGuiScale() + ", wanted 3");
                    return f;
                })
                .run(() -> gs().devDisplay().devSetScaleStep(1)) // Auto
                .waitTicks(12)
                .check("kit-scale-auto", () -> {
                    List<String> f = layoutFits("auto");
                    f.addAll(widgetsInBounds("auto"));
                    var w = Minecraft.getInstance().getWindow();
                    expect(f, w.getGuiScale() == KitScale.autoScale(w.getWidth(), w.getHeight(), 340, 270), "auto scale " + w.getGuiScale());
                    expect(f, GardenKit.PREFS.scale("garden_pot") == KitScale.AUTO, "saved scale " + GardenKit.PREFS.scale("garden_pot"));
                    return f;
                })
                .run(() -> gs().devDisplay().devSetScaleStep(0)) // back to Game
                .waitTicks(12)
                .check("kit-scale-game", () -> {
                    List<String> f = new ArrayList<>();
                    Minecraft mc = Minecraft.getInstance();
                    expect(f, mc.getWindow().getGuiScale() == mc.getWindow().calculateScale(mc.options.guiScale().get(), mc.isEnforceUnicode()),
                            "window scale " + mc.getWindow().getGuiScale() + " is not the game's");
                    expect(f, GardenKit.PREFS.scale("garden_pot") == 0, "saved scale " + GardenKit.PREFS.scale("garden_pot"));
                    log("    game scale " + mc.getWindow().getGuiScale() + ", fit check: " + layoutFits("game scale"));
                    return f;
                })
                // 266 px tall: the panel also fits the vanilla 1080p Auto scale of 4 (480x270 gui px)
                .run(() -> {
                    Minecraft.getInstance().options.guiScale().set(4);
                    Minecraft.getInstance().resizeDisplay();
                })
                .waitTicks(12)
                .check("kit-fits-at-game-scale-4", () -> {
                    List<String> f = layoutFits("game scale 4");
                    f.addAll(widgetsInBounds("game scale 4"));
                    return f;
                })
                .run(() -> {
                    Minecraft.getInstance().options.guiScale().set(3);
                    Minecraft.getInstance().resizeDisplay();
                })
                .waitTicks(12)
                .run(() -> Minecraft.getInstance().setScreen(null))
                .waitTicks(10)
                .check("kit-closed-restores-game-scale", () -> {
                    Minecraft mc = Minecraft.getInstance();
                    return mc.getWindow().getGuiScale() == mc.getWindow().calculateScale(mc.options.guiScale().get(), mc.isEnforceUnicode())
                            ? List.of() : List.of("window scale " + mc.getWindow().getGuiScale() + " after closing");
                });
    }


    // ---------------------------------------------------------------------------------------------
    // Block / item look: the placed Garden Pot in daylight from two angles, and the items in the inventory screen
    // ---------------------------------------------------------------------------------------------

    private static Seq blockLook() {
        return new Seq("block-look")
                .run(SelfTest::ensure1080)
                .onServerRun(p -> {
                    ServerLevel level = p.serverLevel();
                    level.setDayTime(6000);
                    // The look test uses its own pots so the earlier scenarios' state does not matter.
                    BlockPos base = p.blockPosition().offset(0, 0, 8);
                    gardenPos = base;
                    level.setBlockAndUpdate(base, ModBlocks.GARDEN.get().defaultBlockState());
                    GardenBlockEntity g = garden(p);
                    final Item pot = item("botanypots:terracotta_botany_pot");
                    for (int i = 0; i < GardenBlockEntity.GRID_SIZE; i++) {
                        fill(g.getCell(i), pot, new ItemStack(Items.DIRT), new ItemStack(i % 2 == 0 ? Items.ALLIUM : Items.POPPY));
                    }
                    g.setChanged();
                    if (dimPos != null) level.removeBlock(dimPos, false);
                    if (dimGardenAvailable()) {
                        dimPos = base.offset(3, 0, 0);
                        level.setBlockAndUpdate(dimPos, dimGardenState());
                    }
                    p.getInventory().clearContent();
                    p.getInventory().setItem(9, new ItemStack(ModItems.GARDEN.get()));
                    p.getInventory().setItem(10, dimGardenItem());
                    p.getInventory().setItem(11, new ItemStack(ModItems.SPEED_UPGRADE.get()));
                    p.getInventory().setItem(12, new ItemStack(ModItems.OUTPUT_UPGRADE.get()));
                    p.getInventory().setItem(13, new ItemStack(ModItems.ENERGY_UPGRADE.get()));
                    p.getInventory().setItem(14, new ItemStack(ModItems.FORTUNE_UPGRADE.get()));
                    p.getInventory().setItem(0, new ItemStack(ModItems.GARDEN.get()));
                })
                .waitTicks(60) // let the chunk and the block entity renderer settle
                .run(() -> lookFrom(-1.3, 0, 0.5, -90f, 30f, true))
                .waitTicks(40)
                .check("look-side", () -> List.of())
                .run(() -> lookFrom(-0.9, 0, -0.9, -45f, 33f, true))
                .waitTicks(40)
                .check("look-diagonal", () -> List.of())
                .run(() -> lookFrom(-1.3 + (dimPos != null ? 3 : 0), 0, 0.5, -90f, 30f, true))
                .waitTicks(40)
                .check("look-dimensional", () -> List.of())
                .run(() -> Minecraft.getInstance().options.hideGui = false)
                .onServerRun(p -> p.openMenu(garden(p))) // its inventory grid shows the items at GUI scale
                .waitTicks(30)
                .check("look-inventory-items", () -> List.of())
                // output bank full + one paused cell: the status well shows FULL and the blocked / paused cell colours
                .onServerRun(p -> {
                    GardenBlockEntity g = garden(p);
                    for (int i = 0; i < GardenBlockEntity.OUTPUT_SLOTS; i++) g.setItem(GardenBlockEntity.CELL_SLOTS + i, new ItemStack(Items.COBBLESTONE, 64));
                    g.getCell(4).enabled = false;
                    g.markUpdated();
                })
                .waitTicks(20)
                .check("status-well-full", () -> List.of())
                .run(() -> Minecraft.getInstance().setScreen(null));
    }

    private static BlockPos dimPos;

    private static boolean dimGardenAvailable() {
        return dev.mikey.botanygardens.BotanyGardens.isDimStorageLoaded()
                && dev.mikey.botanygardens.compat.dimstorage.DimStorageCompat.DIM_GARDEN != null;
    }

    private static net.minecraft.world.level.block.state.BlockState dimGardenState() {
        return dev.mikey.botanygardens.compat.dimstorage.DimStorageCompat.DIM_GARDEN.get().defaultBlockState();
    }

    private static ItemStack dimGardenItem() {
        return dimGardenAvailable() ? new ItemStack(dev.mikey.botanygardens.compat.dimstorage.DimStorageCompat.DIM_GARDEN_ITEM.get()) : ItemStack.EMPTY;
    }

    /** Puts the player at an offset from the pot and looks at its top; GUI hidden so the screenshot is just the world. */
    private static void lookFrom(double dx, double dy, double dz, float yaw, float pitch, boolean hideGui) {
        Minecraft.getInstance().options.hideGui = hideGui;
        Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        double bx = gardenPos.getX(), by = gardenPos.getY(), bz = gardenPos.getZ();
        onServer(p -> {
            p.connection.teleport(bx + dx, by, bz + dz, yaw, pitch);
            return null;
        });
    }

    private static void fill(GardenCell c, Item pot, ItemStack soil, ItemStack seed) {
        c.potKind = new ItemStack(pot);
        c.soil = soil;
        c.seed = seed;
    }

    /** Everything Crop harvests are tagged {@code everything_essence} stacks whose custom data names the resource. */
    private static boolean hasEssence(GardenBlockEntity g, String resourceId) {
        for (ItemStack s : g.output) {
            if (s.is(item("mysticaleverything:everything_essence"))) {
                CustomData data = s.get(DataComponents.CUSTOM_DATA);
                if (data != null && data.copyTag().toString().contains(resourceId)) return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------------------------------------
    // Fox UI wiring: popover outside clicks over a container, Frosted Glass, what survives closing the screen
    // ---------------------------------------------------------------------------------------------

    private static void writeOldSettings() {
        try {
            Path f = net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().resolve("botanygardens-client-gui.properties");
            Files.writeString(f, "#Botany Gardens client GUI\ntheme=DARK\ngarden_pot=2\n");
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /**
     * A left click at a gui position through {@code MouseHandler}, as the real mouse goes: NeoForge's screen events fire, so
     * the mod's popover hooks are what is tested. The OS cursor is not touched.
     */
    private static void mouse(double x, double y) {
        Minecraft mc = Minecraft.getInstance();
        try {
            var handler = net.minecraft.client.MouseHandler.class;
            var xpos = handler.getDeclaredField("xpos");
            var ypos = handler.getDeclaredField("ypos");
            var press = handler.getDeclaredMethod("onPress", long.class, int.class, int.class, int.class);
            xpos.setAccessible(true);
            ypos.setAccessible(true);
            press.setAccessible(true);
            xpos.setDouble(mc.mouseHandler, x * mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
            ypos.setDouble(mc.mouseHandler, y * mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());
            press.invoke(mc.mouseHandler, mc.getWindow().getWindow(), 0, org.lwjgl.glfw.GLFW.GLFW_PRESS, 0);
            press.invoke(mc.mouseHandler, mc.getWindow().getWindow(), 0, org.lwjgl.glfw.GLFW.GLFW_RELEASE, 0);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void mouseOn(AbstractWidget w) {
        mouse(w.getX() + w.getWidth() / 2.0, w.getY() + w.getHeight() / 2.0);
    }

    /** The player-inventory slot with this container index, on the open garden screen. */
    private static Slot playerSlot(int index) {
        var player = Minecraft.getInstance().player;
        return player.containerMenu.slots.stream()
                .filter(sl -> sl.container == player.getInventory() && sl.getContainerSlot() == index).findFirst().orElseThrow();
    }

    private static void mouseOnSlot(int index) {
        Slot sl = playerSlot(index);
        mouse(gs().devLeft() + sl.x + 8, gs().devTop() + sl.y + 8);
    }

    private static List<String> carrying(int count, String when) {
        List<String> f = new ArrayList<>();
        ItemStack client = Minecraft.getInstance().player.containerMenu.getCarried();
        int server = onServer(p -> p.containerMenu.getCarried().getCount());
        expect(f, client.getCount() == count && server == count, when + ": carried client " + client + " server " + server + ", wanted " + count);
        return f;
    }

    private static Seq openGarden(Seq seq) {
        return seq.onServerRun(p -> p.openMenu(garden(p)))
                .waitUntil(() -> gs() != null, 100, "garden screen never opened")
                .waitTicks(20);
    }

    private static Seq closeScreen(Seq seq) {
        return seq.run(() -> Minecraft.getInstance().player.closeContainer()).waitTicks(10);
    }

    private static Seq popoverInContainer() {
        Seq seq = new Seq("popover-in-container")
                .run(() -> GardenKit.PREFS.saveThemeMode(GuiKitTheme.Mode.LIGHT))
                .onServerRun(p -> {
                    p.getInventory().clearContent();
                    p.getInventory().setItem(9, new ItemStack(Items.STICK, 7));
                });
        openGarden(seq)
                .run(() -> mouseOnSlot(9)).waitTicks(10)
                .check("popover-picked-up-stack", () -> carrying(7, "pick up"))
                .run(() -> mouseOn(gs().devDisplay().devTrigger())).waitTicks(8)
                .check("popover-cog-real-click", () -> {
                    List<String> f = carrying(7, "cog click");
                    expect(f, GardenKit.POPOVERS.open(gs()) != null, "popover did not open");
                    expect(f, GardenKit.POPOVERS.menu(gs()) == gs().devDisplay(), "menu not registered");
                    return f;
                })
                // outside the popover and outside the panel: without the popover this would throw the stack away
                .run(() -> mouse(12, 12)).waitTicks(10)
                .check("popover-outside-click-off-panel", () -> {
                    List<String> f = carrying(7, "off-panel click");
                    expect(f, GardenKit.POPOVERS.open(gs()) == null, "popover stayed open");
                    return f;
                })
                .run(() -> mouseOn(gs().devDisplay().devTrigger())).waitTicks(8)
                .run(() -> mouseOnSlot(10)).waitTicks(10)
                .check("popover-outside-click-on-slot", () -> {
                    List<String> f = carrying(7, "click on a slot");
                    expect(f, GardenKit.POPOVERS.open(gs()) == null, "popover stayed open");
                    expect(f, !playerSlot(10).hasItem(), "the click reached the slot under the popover's screen");
                    return f;
                })
                // control: with the popover closed the same clicks do reach the container
                .run(() -> mouseOnSlot(10)).waitTicks(10)
                .check("popover-closed-slot-click-places", () -> {
                    List<String> f = carrying(0, "place");
                    expect(f, playerSlot(10).getItem().getCount() == 7, "slot 10 " + playerSlot(10).getItem());
                    return f;
                });
        return closeScreen(seq);
    }

    private static List<String> glassChecks(boolean glass, boolean dark) {
        List<String> f = new ArrayList<>();
        GuiKitTheme t = gs().devTheme();
        expect(f, t.glass == glass, "theme glass=" + t.glass + ", wanted " + glass);
        expect(f, t.dark == dark, "theme dark=" + t.dark + ", wanted " + dark);
        expect(f, GardenKit.PREFS.glass() == glass, "saved glass=" + GardenKit.PREFS.glass());
        expect(f, KitBackdrop.isBlurred() == glass, "backdrop blurred=" + KitBackdrop.isBlurred() + ", wanted " + glass);
        return f;
    }

    private static Seq glass() {
        Seq seq = new Seq("glass-and-persistence")
                .onServerRun(p -> p.serverLevel().setDayTime(6000))
                .run(() -> lookFrom(-1.3, 0, 0.5, -90f, 30f, false))
                .waitTicks(20);
        openGarden(seq)
                .check("glass-off-by-default", () -> glassChecks(false, false))
                .run(() -> mouseOn(gs().devDisplay().devTrigger())).waitTicks(8)
                .run(() -> mouseOn(gs().devDisplay().devGlass())).waitTicks(10)
                .check("glass-switch-on-popover-open", () -> {
                    List<String> f = glassChecks(true, false);
                    expect(f, GardenKit.POPOVERS.open(gs()) != null, "popover closed by the glass switch");
                    return f;
                })
                .run(() -> mouse(12, 12)).waitTicks(10)
                .check("glass-light", () -> glassChecks(true, false))
                .run(() -> gs().devDisplay().press(true, false)).waitTicks(10)
                .check("glass-dark", () -> glassChecks(true, true))
                .run(() -> gs().devDisplay().press(false, false)).waitTicks(6)
                .run(() -> gs().devDisplay().devSetScaleStep(3)).waitTicks(12)
                .check("glass-dark-2x-popover-reopened", () -> {
                    List<String> f = glassChecks(true, true);
                    expect(f, GardenKit.POPOVERS.open(gs()) != null, "popover did not reopen after the scale change");
                    return f;
                });
        closeScreen(seq)
                .check("closing-restores-game-scale", () -> {
                    var w = Minecraft.getInstance().getWindow();
                    return w.getGuiScale() == 3.0 ? List.of() : List.of("window scale " + w.getGuiScale());
                });
        openGarden(seq)
                .check("reopen-keeps-theme-glass-scale", () -> {
                    List<String> f = glassChecks(true, true);
                    expect(f, Minecraft.getInstance().getWindow().getGuiScale() == 2.0, "window scale " + Minecraft.getInstance().getWindow().getGuiScale());
                    expect(f, GardenKit.POPOVERS.open(gs()) == null, "popover opened by itself on reopen");
                    return f;
                })
                .run(() -> gs().devDisplay().press(false, false)).waitTicks(6)
                .run(() -> mouseOn(gs().devDisplay().devGlass())).waitTicks(10)
                .check("glass-switch-off", () -> glassChecks(false, true))
                .run(() -> gs().devDisplay().devSetScaleStep(0)).waitTicks(12);
        closeScreen(seq);
        if (dimGardenAvailable()) {
            seq.onServerRun(p -> p.openMenu((net.minecraft.world.MenuProvider) p.serverLevel().getBlockEntity(dimPos)))
                    .waitUntil(() -> gs() != null, 100, "dimensional garden screen never opened")
                    .waitTicks(20)
                    .check("dimensional-screen", () -> widgetsInBounds("dimensional"))
                    .run(() -> mouseOn(gs().devDisplay().devTrigger())).waitTicks(8)
                    .check("dimensional-screen-popover", () -> GardenKit.POPOVERS.open(gs()) != null ? List.of() : List.of("popover did not open"));
            closeScreen(seq);
        } else {
            seq.run(() -> log("SKIP dimensional-screen (DimStorage absent)"));
        }
        return seq;
    }

    // ---------------------------------------------------------------------------------------------
    // Engine (trimmed from the neoforge-ingame-selftest template)
    // ---------------------------------------------------------------------------------------------

    static <T> T onServer(Function<ServerPlayer, T> fn) {
        Minecraft mc = Minecraft.getInstance();
        IntegratedServer server = mc.getSingleplayerServer();
        return server.submit(() -> fn.apply(server.getPlayerList().getPlayer(mc.player.getUUID()))).join();
    }

    static final class Seq {
        final List<BooleanSupplier> steps = new ArrayList<>();

        Seq(String name) {
            steps.add(() -> {
                log("-- scenario: " + name);
                return true;
            });
        }

        Seq run(Runnable a) {
            steps.add(() -> {
                a.run();
                return true;
            });
            return this;
        }

        Seq onServerRun(java.util.function.Consumer<ServerPlayer> a) {
            return run(() -> onServer(p -> {
                a.accept(p);
                return null;
            }));
        }

        Seq waitTicks(int n) {
            int[] left = {n};
            steps.add(() -> --left[0] <= 0);
            return this;
        }

        Seq waitUntil(BooleanSupplier c, int timeout, String msg) {
            int[] left = {timeout};
            steps.add(() -> {
                if (c.getAsBoolean()) return true;
                if (--left[0] > 0) return false;
                record("wait", List.of(msg));
                return true;
            });
            return this;
        }

        Seq check(String name, Supplier<List<String>> checks) {
            steps.add(() -> {
                List<String> first = checks.get();
                if (first.isEmpty()) {
                    record(name, first);
                    screenshot(name);
                    return true;
                }
                int[] left = {20};
                queueFront(List.of(() -> --left[0] <= 0, () -> {
                    record(name, checks.get());
                    screenshot(name);
                    return true;
                }));
                return true;
            });
            return this;
        }
    }

    private static final Deque<BooleanSupplier> STEPS = new ArrayDeque<>();
    private static final List<String> REPORT = new ArrayList<>();
    private static boolean running, worldRequested, autoStarted;
    private static int failures, shot;

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        if (!AUTO) return;
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0); // dev clients stay muted
        if (!worldRequested && (mc.screen instanceof TitleScreen || mc.screen instanceof AccessibilityOnboardingScreen)) {
            worldRequested = true;
            createScratchWorld(mc);
        }
        if (!autoStarted && mc.player != null && mc.getSingleplayerServer() != null) {
            autoStarted = true;
            int[] warmup = {80};
            STEPS.add(() -> --warmup[0] <= 0);
            start();
        }
        if (running && mc.player == null) {
            record("session", List.of("left the world mid-run - see latest.log"));
            running = false;
            writeReport();
            mc.stop();
            return;
        }
        while (running && !STEPS.isEmpty()) {
            BooleanSupplier step = STEPS.pollFirst();
            if (!step.getAsBoolean()) {
                STEPS.addFirst(step);
                return;
            }
        }
    }

    private static void start() {
        running = true;
        log("start: mysticaleverything " + (ME ? "LOADED" : "ABSENT") + ", jade " + ModList.get().isLoaded("jade"));
        List<Seq> seqs = new ArrayList<>();
        suite(seqs);
        for (Seq s : seqs) STEPS.addAll(s.steps);
        STEPS.add(() -> {
            log("done: " + (failures == 0 ? "ALL PASS" : failures + " FAILURE(S)"));
            writeReport();
            int[] left = {60};
            STEPS.addLast(() -> {
                if (--left[0] > 0) return false;
                Minecraft.getInstance().stop();
                return true;
            });
            return true;
        });
    }

    private static void createScratchWorld(Minecraft mc) {
        Path dir = mc.gameDirectory.toPath().resolve("saves").resolve(WORLD);
        if (Files.exists(dir)) {
            try (Stream<Path> walk = Files.walk(dir)) {
                walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            } catch (IOException e) {
                LOG.error("selftest: couldn't delete old scratch world", e);
            }
        }
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(0L, false, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                new TitleScreen());
    }

    static void queueFront(List<BooleanSupplier> seq) {
        for (int i = seq.size() - 1; i >= 0; i--) STEPS.addFirst(seq.get(i));
    }

    static void screenshot(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, String.format("bg-selftest-%02d-%s.png", shot++, name), mc.getMainRenderTarget(), m -> {});
    }

    static void record(String name, List<String> fails) {
        if (fails.isEmpty()) {
            log("PASS " + name);
        } else {
            failures++;
            log("FAIL " + name);
            new LinkedHashSet<>(fails).forEach(f -> log("    " + f));
        }
    }

    static void log(String line) {
        REPORT.add(line);
        LOG.info("selftest: {}", line);
    }

    private static void writeReport() {
        try {
            Files.write(Minecraft.getInstance().gameDirectory.toPath().resolve("botanygardens-selftest.txt"), REPORT);
        } catch (IOException e) {
            LOG.error("selftest: couldn't write report", e);
        }
    }
}
