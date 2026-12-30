package dev.leialoha.mods.sli.client.machine;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.machine.SkyMachineMenu;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
//? if >=26.4 {
/*import net.minecraft.client.gui.GuiPipeline;
*///?} else {
import net.minecraft.client.renderer.RenderPipelines;
//?}
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

public final class SkyMachineScreen extends AbstractContainerScreen<SkyMachineMenu> {
    private static final int RUNNING_COLOR = 0xFF3F6FBF;
    private static final int STOPPED_COLOR = 0xFF8B3A3A;
    private static final int TEXT_COLOR = 0xFF404040;

    private final Identifier background;
    private final String stats;

    public SkyMachineScreen(SkyMachineMenu menu, Inventory inventory, Component title, String name) {
        super(menu, inventory, title, 176, 133);
        this.background = SkyLinealIndustry.id("textures/gui/container/" + name + ".png");
        this.stats = "sli." + name + ".stats";
        this.inventoryLabelY = this.imageHeight - 94;
    }

    private Component status() {
        if (this.menu.running()) {
            return Component.translatable("sli.machine.running");
        }
        if (!this.menu.noWind()) {
            return Component.translatable("sli.machine.stopped");
        }
        int seconds = this.menu.countdown();
        return seconds > 0
                ? Component.translatable("sli.machine.no_wind_left", String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60))
                : Component.translatable("sli.machine.no_wind");
    }

    //? if >=26.4 {
    /*@Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        int xo = (this.width - this.imageWidth) / 2;
        int yo = (this.height - this.imageHeight) / 2;
        graphics.blit(GuiPipeline.TEXTURED, this.background, xo, yo, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        super.extractLabels(graphics);
    *///?} else {
    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        int xo = (this.width - this.imageWidth) / 2;
        int yo = (this.height - this.imageHeight) / 2;
        graphics.blit(RenderPipelines.GUI_TEXTURED, this.background, xo, yo, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym) {
        super.extractLabels(graphics, xm, ym);
    //?}
        Component status = this.status();
        graphics.text(this.font, status, this.imageWidth - 8 - this.font.width(status), this.titleLabelY, this.menu.running() ? RUNNING_COLOR : STOPPED_COLOR, false);
        Component stats = Component.translatable(this.stats, this.menu.primaryStat(), this.menu.secondaryStat());
        graphics.text(this.font, stats, this.imageWidth - 8 - this.font.width(stats), this.inventoryLabelY, TEXT_COLOR, false);
    }
}
