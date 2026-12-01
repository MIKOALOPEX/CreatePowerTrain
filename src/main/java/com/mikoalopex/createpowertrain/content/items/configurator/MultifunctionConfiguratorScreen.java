package com.mikoalopex.createpowertrain.content.items.configurator;

import com.mikoalopex.createpowertrain.CreatePowertrain;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Configurator layout: selected module name in the title bar, one icon button per implemented
 * module in the strip below it, that module's settings in the content area, paging controls in
 * the footer and the shared coupling-style apply check in the bottom-right corner.
 * Only implemented modules are listed.
 */
public class MultifunctionConfiguratorScreen extends AbstractContainerScreen<MultifunctionConfiguratorMenu> {
    private static final ResourceLocation UNPOWERED = CreatePowertrain.path(
        "textures/gui/multifunction_configurator/tool_unpowered.png");
    private static final ResourceLocation POWERED = CreatePowertrain.path(
        "textures/gui/multifunction_configurator/tool_powered.png");
    private static final int TEXTURE_WIDTH = 280;
    private static final int TEXTURE_HEIGHT = 190;
    private static final int CATEGORY_X = 8;
    private static final int CATEGORY_Y = 29;
    private static final int CATEGORY_SIZE = 20;
    private static final int APPLY_X = 246;
    private static final int APPLY_Y = 158;
    private static final int APPLY_SIZE = 28;
    private static final int FOOTER_Y = 160;
    private static final int PREVIOUS_X = 8;
    private static final int NEXT_X = 52;
    private static final int PAGE_LABEL_CENTER_X = 40;
    private static final int DEFAULTS_X = 80;
    private static final int DEFAULTS_WIDTH = 68;
    private static final Component MODULE_TITLE = Component.translatable("createpowertrain.configuration.RopeLatch");

    private ConfiguratorRopePanel panel;
    private Button previous, next, categoryButton;
    private ItemStack categoryIcon;
    private int selectedModule;
    private boolean checkHeld;

    public MultifunctionConfiguratorScreen(MultifunctionConfiguratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = TEXTURE_WIDTH;
        imageHeight = TEXTURE_HEIGHT;
    }

    @Override protected void init() {
        super.init();
        if (panel == null) panel = new ConfiguratorRopePanel(font, menu.ropeSettings());
        panel.init(leftPos, topPos, this::addRenderableWidget);
        if (categoryIcon == null) categoryIcon = new ItemStack(CreatePowertrain.ROPE_LATCH_ITEM.get());
        categoryButton = addRenderableWidget(Button.builder(Component.empty(), b -> selectModule(0))
            .bounds(leftPos + CATEGORY_X, topPos + CATEGORY_Y, CATEGORY_SIZE, CATEGORY_SIZE)
            .tooltip(Tooltip.create(Component.translatable("createpowertrain.configurator.feature.rope.tooltip")))
            .build());
        previous = addRenderableWidget(Button.builder(Component.literal("<"), b -> turn(-1))
            .bounds(leftPos + PREVIOUS_X, topPos + FOOTER_Y, 20, 20).build());
        next = addRenderableWidget(Button.builder(Component.literal(">"), b -> turn(1))
            .bounds(leftPos + NEXT_X, topPos + FOOTER_Y, 20, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("rope_latch.settings.defaults"), b -> {
            setFocused(null);
            panel.defaults();
        }).bounds(leftPos + DEFAULTS_X, topPos + FOOTER_Y, DEFAULTS_WIDTH, 20).build());
        refresh();
    }

    private void turn(int direction) {
        setFocused(null);
        panel.turnPage(direction);
        refresh();
    }

    private void selectModule(int index) {
        selectedModule = index;
        setFocused(null);
        refresh();
    }

    private void refresh() {
        panel.visible(true);
        previous.active = panel.page() > 0;
        next.active = panel.page() + 1 < panel.pageCount();
    }

    private boolean canTune() {
        return minecraft != null && minecraft.player != null && minecraft.player.hasPermissions(2);
    }

    private boolean applyHovered(double mouseX, double mouseY) {
        return mouseX >= leftPos + APPLY_X && mouseX < leftPos + APPLY_X + APPLY_SIZE
            && mouseY >= topPos + APPLY_Y && mouseY < topPos + APPLY_Y + APPLY_SIZE;
    }

    private void save() {
        var settings = panel.read();
        if (settings == null) minecraft.player.displayClientMessage(Component.translatable("rope_latch.settings.invalid"), true);
        else PacketDistributor.sendToServer(new ConfiguratorRopeSettingsPacket(menu.containerId, settings));
    }

    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        // The coupling screens swap the whole frame while the apply check is held.
        graphics.blit(checkHeld && applyHovered(mouseX, mouseY) ? POWERED : UNPOWERED,
            leftPos, topPos, 0, 0, imageWidth, imageHeight, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, MODULE_TITLE.copy().withStyle(ChatFormatting.BOLD), 8, 6, 0xFFFFFF, false);
        panel.renderLabels(graphics);
        String counter = (panel.page() + 1) + "/" + panel.pageCount();
        graphics.drawString(font, counter, PAGE_LABEL_CENTER_X - font.width(counter) / 2,
            FOOTER_Y + 6, 0xFF404040, false);
    }

    private void renderCategoryIcon(GuiGraphics graphics) {
        int x = categoryButton.getX(), y = categoryButton.getY();
        graphics.renderItem(categoryIcon, x + 2, y + 2);
        if (selectedModule == 0) graphics.fill(x, y + 22, x + CATEGORY_SIZE, y + 24, 0xFF4A4A4A);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderCategoryIcon(graphics);
        if (applyHovered(mouseX, mouseY))
            graphics.renderTooltip(font, Component.translatable(canTune()
                ? "rope_latch.settings.apply" : "rope_latch.settings.denied"), mouseX, mouseY);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && applyHovered(mouseX, mouseY)) {
            checkHeld = true;
            if (canTune()) save();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (checkHeld) return true;
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && checkHeld) {
            checkHeld = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }
}
