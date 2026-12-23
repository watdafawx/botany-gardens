package dev.mikey.botanygardens.block.menu;

import dev.mikey.botanygardens.client.kit.GardenKit;
import dev.mikey.botanygardens.BotanyGardens;
import dev.mikey.botanygardens.block.entity.GardenBlockEntity;
import io.github.watdafawx.foxui.GuiKitTheme;
import io.github.watdafawx.foxui.KitCheckbox;
import io.github.watdafawx.foxui.KitDisplayMenu;
import io.github.watdafawx.foxui.KitScaleBinding;
import io.github.watdafawx.foxui.KitScaled;
import io.github.watdafawx.foxui.KitSprites;
import dev.mikey.botanygardens.compat.dimstorage.DimGardenBlockEntity;
import dev.mikey.botanygardens.upgrade.GardenUpgradeSupport;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * The Garden Pot's container screen, drawn entirely with the shared AE2-style GUI kit
 * ({@code client.kit}): the panel, slot cells, cell tick boxes, progress and energy wells, divider, text colours and the
 * display cog (theme + per-screen GUI scale) all come from {@link GuiKitTheme} and the kit widgets, so it follows AE2's own
 * look (light or Darkmode pack) when AE2 is installed and the kit's own light/dark skin otherwise.
 *
 * <p>Slot positions come straight from {@link GardenMenu}'s layout constants; the slots themselves, click handling and
 * quick-move are the vanilla container behaviour - only the look is the kit's.
 */
public class GardenScreen extends AbstractContainerScreen<GardenMenu> implements KitScaled {

    /** Auto picks the largest scale that leaves the panel this many GUI pixels (panel plus margin). */
    private static final int FIT_W = 340;
    private static final int FIT_H = 270;
    private static final KitScaleBinding SCALE = KitScaleBinding.forScreen(GardenKit.PREFS, "garden_pot", FIT_W, FIT_H);

    private static final int BAR_HEIGHT = 3;
    /** Readout row (FE left, FE/t right) and the full-width energy bar below it; the cog sits in the title row above. */
    private static final int ENERGY_TEXT_Y = 22;
    private static final int ENERGY_BAR_Y = 32;
    private static final String[] UPGRADE_NAMES = {"Speed", "Output", "Energy", "Fortune"};

    private GuiKitTheme theme = GardenKit.PREFS.loadTheme();
    private KitDisplayMenu display;
    private final List<KitCheckbox> cellToggles = new ArrayList<>();

    public GardenScreen(GardenMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title);
        this.imageWidth = GardenMenu.PANEL_WIDTH;
        this.imageHeight = GardenMenu.PANEL_HEIGHT;
        this.inventoryLabelY = GardenMenu.INV_LABEL_Y;
        this.titleLabelX = GardenMenu.GRID_LEFT;
        this.inventoryLabelX = GardenMenu.INV_LEFT;
    }

    @Override
    public KitScaleBinding scaleBinding() {
        return SCALE;
    }

    @Override
    protected void init() {
        super.init();
        this.theme = GardenKit.PREFS.loadTheme();

        // One tick box per cell, on the 18x18 cell to the right of that cluster's 4 slots (replaces the hand-drawn
        // green check / red X square). The state is mirrored from the synced progress data every frame (see render).
        this.cellToggles.clear();
        for (int i = 0; i < GardenBlockEntity.GRID_SIZE; i++) {
            final int cell = i;
            final KitCheckbox box = new KitCheckbox(() -> this.theme, this.leftPos + this.toggleX(i) + (GardenMenu.SLOT - KitCheckbox.SIZE) / 2,
                    this.topPos + this.cellY(i) + (GardenMenu.SLOT - KitCheckbox.SIZE) / 2, Component.empty(), this.isCellEnabled(i),
                    on -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, cell));
            this.cellToggles.add(this.addRenderableWidget(box));
        }

        this.display = new KitDisplayMenu(GardenKit.POPOVERS, GardenKit.PREFS, this, () -> this.theme, this::setThemeMode, SCALE);
        this.addRenderableWidget(this.display.trigger(this.leftPos + this.imageWidth - GardenMenu.GRID_LEFT - 16, this.topPos + 4));
    }

    private void setThemeMode(GuiKitTheme.Mode mode) {
        GardenKit.PREFS.saveThemeMode(mode);
        this.theme = GardenKit.PREFS.loadTheme();
    }

    private int cellX(int index) {
        return GardenMenu.GRID_LEFT + (index % 3) * (GardenMenu.CLUSTER_WIDTH + GardenMenu.CLUSTER_GAP);
    }

    private int cellY(int index) {
        return GardenMenu.GRID_TOP + (index / 3) * (GardenMenu.SLOT + GardenMenu.CLUSTER_GAP);
    }

    private int toggleX(int index) {
        return this.cellX(index) + GardenMenu.TOGGLE_OFFSET;
    }

    private boolean isCellEnabled(int index) {
        return this.menu.getCellProgress(index) != CellProgressData.DISABLED;
    }

    /** {@code AbstractContainerScreen.render()} never calls {@code this.renderTooltip(...)} itself -
     * every vanilla screen (Hopper, Furnace, ...) overrides {@code render()} separately and calls it
     * after {@code super.render(...)}. */
    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        for (int i = 0; i < this.cellToggles.size(); i++) {
            this.cellToggles.get(i).setChecked(this.isCellEnabled(i));
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    /** Frosted Glass swaps the game's dark backdrop for the blurred world. */
    @Override
    public void renderBackground(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!this.theme.glass) {
            super.renderBackground(graphics, mouseX, mouseY, partialTick);
            return;
        }
        GardenKit.glassBackdrop(graphics, this.theme, this.width, this.height, partialTick);
        this.renderBg(graphics, partialTick, mouseX, mouseY);
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        final GuiKitTheme t = this.theme;
        t.drawPanel(graphics, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);

        for (int i = 0; i < GardenBlockEntity.GRID_SIZE; i++) {
            final int x = this.cellX(i);
            final int y = this.cellY(i);
            for (int s = 0; s < GardenBlockEntity.CLUSTER_SLOTS; s++) {
                this.slot(graphics, x + s * GardenMenu.SLOT, y);
            }
            this.progressBar(graphics, x, y + GardenMenu.SLOT + 1, GardenBlockEntity.CLUSTER_SLOTS * GardenMenu.SLOT, this.menu.getCellProgress(i));
        }

        for (int i = 0; i < GardenBlockEntity.OUTPUT_SLOTS; i++) {
            this.slot(graphics, GardenMenu.OUTPUT_LEFT + (i % GardenMenu.OUTPUT_COLUMNS) * GardenMenu.SLOT,
                    GardenMenu.OUTPUT_TOP + (i / GardenMenu.OUTPUT_COLUMNS) * GardenMenu.SLOT);
        }
        for (int i = 0; i < GardenBlockEntity.UPGRADE_SLOTS; i++) {
            this.slot(graphics, GardenMenu.UPGRADE_COL_LEFT, GardenMenu.UPGRADE_COL_TOP + i * GardenMenu.SLOT);
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.slot(graphics, GardenMenu.INV_LEFT + col * GardenMenu.SLOT, GardenMenu.INV_TOP + row * GardenMenu.SLOT);
            }
        }
        for (int col = 0; col < 9; col++) {
            this.slot(graphics, GardenMenu.INV_LEFT + col * GardenMenu.SLOT, GardenMenu.HOTBAR_TOP);
        }

        // Etched divider between the garden's own inventory and the player's. SEPARATOR_Y is measured from the
        // upgrade column's bottom (4 rows), not the output bank's (3 rows).
        t.drawDivider(graphics, this.leftPos + GardenMenu.GRID_LEFT, this.topPos + GardenMenu.SEPARATOR_Y,
                this.imageWidth - GardenMenu.GRID_LEFT * 2);
        // ... and a vertical one between the player's inventory and the upgrade column.
        t.drawVerticalDivider(graphics, this.leftPos + GardenMenu.UPGRADE_DIVIDER_X, this.topPos + GardenMenu.INV_LABEL_Y,
                GardenMenu.HOTBAR_TOP + GardenMenu.SLOT - 1 - GardenMenu.INV_LABEL_Y);
        this.statusWell(graphics);

        final GardenBlockEntity pot = this.menu.getPot();
        if (pot != null && pot.energy.getMaxEnergyStored() > 0) {
            // Full-width energy well under the readout row (see renderLabels).
            final int bx = this.leftPos + GardenMenu.GRID_LEFT;
            final int by = this.topPos + ENERGY_BAR_Y;
            final int bw = GardenMenu.GRID_WIDTH;
            t.drawInsetFrame(graphics, bx, by, bw, 5, t.wellFill);
            final int filled = Math.round(bw * Math.clamp((float) pot.energy.getEnergyStored() / pot.energy.getMaxEnergyStored(), 0f, 1f));
            if (filled > 0) {
                graphics.fill(bx, by, bx + filled, by + 5, t.accentGold);
            }
        }
    }

    // Cell states for the status map, derived from what the client already has (slots + synced progress).
    private static final int CELL_PAUSED = 0;
    private static final int CELL_EMPTY = 1;
    private static final int CELL_GROWING = 2;
    private static final int CELL_BLOCKED = 3;

    private int usedOutputSlots() {
        int used = 0;
        for (int i = 0; i < GardenBlockEntity.OUTPUT_SLOTS; i++) {
            if (this.menu.getSlot(GardenBlockEntity.CELL_SLOTS + i).hasItem()) {
                used++;
            }
        }
        return used;
    }

    private int cellState(int index, boolean outputFull) {
        if (!this.isCellEnabled(index)) {
            return CELL_PAUSED;
        }
        final int base = index * GardenBlockEntity.CLUSTER_SLOTS;
        if (!this.menu.getSlot(base).hasItem() || !this.menu.getSlot(base + 1).hasItem() || !this.menu.getSlot(base + 2).hasItem()) {
            return CELL_EMPTY;
        }
        return outputFull ? CELL_BLOCKED : CELL_GROWING;
    }

    /** A recessed well in the free cells of the output band: a 3x3 map of the cells (same order as the grid) plus how full
     * the output bank is. Replaces the old "Growing: x/9" line, and says when growth is held because the bank is full. */
    private void statusWell(GuiGraphics graphics) {
        final GuiKitTheme t = this.theme;
        final int x = this.leftPos + GardenMenu.STATUS_WELL_LEFT;
        final int y = this.topPos + GardenMenu.STATUS_WELL_TOP;
        t.drawInsetFrame(graphics, x, y, GardenMenu.STATUS_WELL_W, GardenMenu.STATUS_WELL_H, t.wellFill);

        final int used = this.usedOutputSlots();
        final boolean full = used >= GardenBlockEntity.OUTPUT_SLOTS;
        final int growColor = t.dark ? 0xFF4ADE80 : 0xFF167A3A;
        final int emptyColor = t.dark ? 0xFF2A3145 : 0xFF9EA3B6;
        for (int i = 0; i < GardenBlockEntity.GRID_SIZE; i++) {
            final int color = switch (this.cellState(i, full)) {
                case CELL_GROWING -> growColor;
                case CELL_BLOCKED -> t.accentGold;
                case CELL_PAUSED -> t.muted;
                default -> emptyColor;
            };
            final int tx = x + 1 + (i % 3) * 5;
            final int ty = y + 1 + (i / 3) * 5;
            graphics.fill(tx, ty, tx + 4, ty + 4, color);
        }
        final String readout = full ? "FULL" : used + "/" + GardenBlockEntity.OUTPUT_SLOTS;
        graphics.drawString(this.font, readout, x + 19, y + (GardenMenu.STATUS_WELL_H - 7) / 2 + 1,
                full ? t.accentGold : (used == 0 ? t.muted : t.text), false);
    }

    private boolean isHoveringStatusWell(int mouseX, int mouseY) {
        final int x = this.leftPos + GardenMenu.STATUS_WELL_LEFT - 1;
        final int y = this.topPos + GardenMenu.STATUS_WELL_TOP - 1;
        return mouseX >= x && mouseX < x + GardenMenu.STATUS_WELL_W + 2 && mouseY >= y && mouseY < y + GardenMenu.STATUS_WELL_H + 2;
    }

    private void slot(GuiGraphics graphics, int x, int y) {
        KitSprites.drawSlot(graphics, this.theme, this.leftPos + x - 1, this.topPos + y - 1);
    }

    private void progressBar(GuiGraphics graphics, int x, int y, int width, int percent) {
        final int left = this.leftPos + x;
        final int top = this.topPos + y;
        this.theme.drawInsetFrame(graphics, left, top, width, BAR_HEIGHT, this.theme.wellFill);
        if (percent == CellProgressData.DISABLED) {
            graphics.fill(left, top, left + width, top + BAR_HEIGHT, (0x70 << 24) | (this.theme.rowMuted & 0xFFFFFF));
            return;
        }
        final int filled = Math.round(width * Math.clamp(percent, 0, 100) / 100f);
        if (filled > 0) {
            graphics.fill(left, top, left + filled, top + BAR_HEIGHT, this.theme.dark ? 0xFF4ADE80 : 0xFF167A3A);
        }
    }

    /** Title, status lines and per-slot upgrade stats, all in the kit's contrast-checked text colours (no drop shadow). */
    @Override
    protected void renderLabels(@NotNull GuiGraphics graphics, int mouseX, int mouseY) {
        final GuiKitTheme t = this.theme;
        graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, t.text, false);
        graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, t.text, false);

        final int right = GardenMenu.GRID_LEFT + GardenMenu.GRID_WIDTH;
        final GardenBlockEntity pot = this.menu.getPot();
        if (pot != null && pot.energy.getMaxEnergyStored() > 0) {
            graphics.drawString(this.font, Component.translatable("botanygardens.gui.energy", pot.energy.getEnergyStored(), pot.energy.getMaxEnergyStored()),
                    GardenMenu.GRID_LEFT, ENERGY_TEXT_Y, t.text, false);
            final Component usage = Component.translatable("botanygardens.gui.energy_usage", pot.energyUsage);
            graphics.drawString(this.font, usage, right - this.font.width(usage), ENERGY_TEXT_Y, t.muted, false);
        }
        // Dimensional Garden Pot only - which Dim Storage frequency this pot's output is bound to, on the title row
        // to the left of the cog.
        if (BotanyGardens.isDimStorageLoaded() && pot instanceof DimGardenBlockEntity dimPot) {
            final Component freq = Component.translatable("botanygardens.gui.frequency", dimPot.getFrequency().channel());
            graphics.drawString(this.font, freq, right - 16 - 6 - this.font.width(freq), this.titleLabelY, t.accentBlue, false);
        }

        // How many cells are actually growing: enabled, with soil and seed in place (right-aligned over the output band).
        int growing = 0;
        for (int i = 0; i < GardenBlockEntity.GRID_SIZE; i++) {
            final int base = i * GardenBlockEntity.CLUSTER_SLOTS;
            if (this.isCellEnabled(i) && this.menu.getSlot(base + 1).hasItem() && this.menu.getSlot(base + 2).hasItem()) {
                growing++;
            }
        }
        final Component growingText = Component.translatable("botanygardens.gui.growing", growing, GardenBlockEntity.GRID_SIZE);
        graphics.drawString(this.font, growingText, GardenMenu.OUTPUT_LEFT + GardenMenu.OUTPUT_COLUMNS * GardenMenu.SLOT - 1 - this.font.width(growingText),
                GardenMenu.OUTPUT_TOP - 10, t.muted, false);
        graphics.drawString(this.font, Component.translatable("botanygardens.gui.upgrades"),
                GardenMenu.UPGRADE_COL_LEFT, GardenMenu.INV_LABEL_Y, t.muted, false);

        graphics.drawString(this.font, Component.translatable("botanygardens.gui.output"),
                GardenMenu.OUTPUT_LEFT, GardenMenu.OUTPUT_TOP - 10, t.muted, false);

        for (int i = 0; i < GardenBlockEntity.UPGRADE_SLOTS; i++) {
            final ItemStack stack = this.menu.getUpgradeStack(i);
            final String value;
            final int color;
            if (stack.isEmpty()) {
                value = "-";
                color = t.muted;
            } else {
                final int percent = Math.round(GardenUpgradeSupport.getSlotBonusPercent(stack));
                value = (percent >= 0 ? "+" : "") + percent + "%";
                color = t.text;
            }
            final String line = UPGRADE_NAMES[i] + " " + value;
            final int y = GardenMenu.UPGRADE_COL_TOP + i * GardenMenu.SLOT + 5;
            graphics.drawString(this.font, line, GardenMenu.UPGRADE_TEXT_LEFT, y, color, false);
        }
    }

    @Override
    protected void renderTooltip(@NotNull GuiGraphics graphics, int mouseX, int mouseY) {
        if (this.isHoveringStatusWell(mouseX, mouseY)) {
            final int used = this.usedOutputSlots();
            final boolean full = used >= GardenBlockEntity.OUTPUT_SLOTS;
            final int[] counts = new int[4];
            for (int i = 0; i < GardenBlockEntity.GRID_SIZE; i++) {
                counts[this.cellState(i, full)]++;
            }
            final List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("botanygardens.tooltip.status").withStyle(ChatFormatting.YELLOW));
            lines.add(Component.translatable("botanygardens.tooltip.status.growing", counts[CELL_GROWING]).withStyle(ChatFormatting.GREEN));
            lines.add(Component.translatable("botanygardens.tooltip.status.paused", counts[CELL_PAUSED]).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("botanygardens.tooltip.status.empty", counts[CELL_EMPTY]).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("botanygardens.tooltip.status.output", used, GardenBlockEntity.OUTPUT_SLOTS).withStyle(ChatFormatting.GRAY));
            if (counts[CELL_BLOCKED] > 0) {
                lines.add(Component.translatable("botanygardens.tooltip.status.full").withStyle(ChatFormatting.GOLD));
            }
            graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            return;
        }
        for (int i = 0; i < GardenBlockEntity.GRID_SIZE; i++) {
            if (this.cellToggles.size() > i && this.cellToggles.get(i).isHovered()) {
                final boolean enabled = this.isCellEnabled(i);
                graphics.renderComponentTooltip(this.font, List.of(
                        Component.translatable(enabled ? "botanygardens.tooltip.enabled" : "botanygardens.tooltip.disabled").withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED)
                ), mouseX, mouseY);
                return;
            }
        }
        if (this.hoveredSlot != null && !this.hoveredSlot.hasItem()
                && this.hoveredSlot.index < GardenBlockEntity.CELL_SLOTS
                && this.hoveredSlot.index % GardenBlockEntity.CLUSTER_SLOTS == 0) {
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.translatable("botanygardens.tooltip.pot_kind").withStyle(ChatFormatting.YELLOW),
                    Component.translatable("botanygardens.tooltip.pot_kind.desc").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
            return;
        }
        final int upgradeBase = GardenBlockEntity.CELL_SLOTS + GardenBlockEntity.OUTPUT_SLOTS;
        if (this.hoveredSlot != null && !this.hoveredSlot.hasItem()
                && this.hoveredSlot.index >= upgradeBase && this.hoveredSlot.index < upgradeBase + GardenBlockEntity.UPGRADE_SLOTS) {
            final String[] names = {"speed", "output", "energy", "fortune"};
            final int slotIndex = this.hoveredSlot.index - upgradeBase;
            final List<Component> lines = new ArrayList<>(List.of(
                    Component.translatable("botanygardens.tooltip.upgrade." + names[slotIndex]).withStyle(ChatFormatting.AQUA),
                    Component.translatable("botanygardens.tooltip.upgrade.desc").withStyle(ChatFormatting.GRAY)
            ));
            if (slotIndex == 2) {
                lines.add(Component.translatable("botanygardens.tooltip.upgrade.energy.desc").withStyle(ChatFormatting.DARK_GRAY));
            }
            graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            return;
        }
        super.renderTooltip(graphics, mouseX, mouseY);
    }

    // ---- hooks for the dev selftest ----

    public KitDisplayMenu devDisplay() {
        return this.display;
    }

    public GuiKitTheme devTheme() {
        return this.theme;
    }

    public List<KitCheckbox> devCellToggles() {
        return List.copyOf(this.cellToggles);
    }

    public int devLeft() {
        return this.leftPos;
    }

    public int devTop() {
        return this.topPos;
    }

    public int devWidth() {
        return this.imageWidth;
    }

    public int devHeight() {
        return this.imageHeight;
    }
}
