package dev.leialoha.mods.sli.client.machine;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.access.Access;
import dev.leialoha.mods.sli.access.AddGuestPayload;
import dev.leialoha.mods.sli.access.ChanneledWindsMenu;
import dev.leialoha.mods.sli.access.Guest;
import dev.leialoha.mods.sli.access.GuestLists;
import dev.leialoha.mods.sli.access.SetGuestPayload;
import dev.leialoha.mods.sli.sky.CloudMoves;
import dev.leialoha.mods.sli.sky.CloudsDimension;
import dev.leialoha.mods.sli.sky.MoveCloudPayload;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
//? if >=26.4 {
/*import net.minecraft.client.gui.GuiPipeline;
*///?} else {
import net.minecraft.client.renderer.RenderPipelines;
//?}
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import org.jspecify.annotations.Nullable;

public final class ChanneledWindsScreen extends AbstractContainerScreen<ChanneledWindsMenu> {
    private static final Identifier BACKGROUND = SkyLinealIndustry.id("textures/gui/container/channeled_winds.png");
    private static final int RUNNING_COLOR = 0xFF3F6FBF;
    private static final int STOPPED_COLOR = 0xFF8B3A3A;
    private static final int TEXT_COLOR = 0xFF404040;
    private static final int NAME_COLOR = 0xFFFFFFFF;
    private static final int ROWS = 5;
    private static final int ROW_HEIGHT = 18;
    private static final int LIST_TOP = 43;
    private static final int NOTICE_Y = 139;
    private static final int NOTICE_LINES = 2;
    private static final int MOVE_Y = 159;

    private @Nullable EditBox name;
    private @Nullable Button move;
    private int scroll;
    private int seen = -1;
    private int shownWind = -1;

    public ChanneledWindsScreen(ChanneledWindsMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 182);
    }

    @Override
    protected void init() {
        super.init();
        String typed = this.name == null ? "" : this.name.getValue();
        this.name = new EditBox(this.font, this.leftPos + 8, this.topPos + 19, 118, 16, Component.translatable("sli.channeled_winds.name"));
        this.name.setMaxLength(GuestLists.MAX_NAME);
        this.name.setHint(Component.translatable("sli.channeled_winds.name"));
        this.name.setValue(typed);
        this.addRenderableWidget(this.name);
        this.addRenderableWidget(Button.builder(Component.translatable("sli.channeled_winds.add"), button -> this.add())
                .bounds(this.leftPos + 130, this.topPos + 19, 38, 16).build());
        List<Guest> guests = this.menu.guests();
        this.scroll = Math.clamp(this.scroll, 0, Math.max(0, guests.size() - ROWS));
        for (int row = 0; row < Math.min(ROWS, guests.size()); row++) {
            Guest guest = guests.get(row + this.scroll);
            int y = this.topPos + LIST_TOP + row * ROW_HEIGHT + 1;
            Access other = guest.access() == Access.BUILD ? Access.VISIT : Access.BUILD;
            this.addRenderableWidget(Button.builder(Component.translatable("sli.access." + guest.access().getSerializedName()), button -> this.set(guest, other))
                    .bounds(this.leftPos + 112, y, 38, 16).build());
            this.addRenderableWidget(Button.builder(Component.literal("x"), button -> this.set(guest, Access.NONE))
                    .bounds(this.leftPos + 151, y, 16, 16).build());
        }
        this.move = this.addRenderableWidget(Button.builder(Component.empty(), button -> this.send(new MoveCloudPayload(this.menu.containerId, this.menu.movingSeconds() == 0)))
                .bounds(this.leftPos + 8, this.topPos + MOVE_Y, 160, 16).build());
        this.shownWind = -1;
        this.showMove();
        this.seen = this.menu.changes();
    }

    private void showMove() {
        if (this.move == null || this.minecraft.level == null) {
            return;
        }
        int seconds = this.menu.movingSeconds();
        String target = CloudsDimension.is(this.minecraft.level) ? "sli.move.button.overworld" : "sli.move.button.clouds";
        Component label = seconds > 0 ? Component.translatable("sli.move.button.cancel", seconds) : Component.translatable(target);
        if (!label.equals(this.move.getMessage())) {
            this.move.setMessage(label);
        }
        if (this.shownWind != this.menu.spareWind()) {
            this.shownWind = this.menu.spareWind();
            this.move.setTooltip(Tooltip.create(Component.translatable("sli.move.button.tooltip", CloudMoves.WIND, this.shownWind)));
        }
    }

    private void add() {
        if (this.name != null && !this.name.getValue().isBlank()) {
            this.send(new AddGuestPayload(this.menu.containerId, this.name.getValue().trim()));
            this.name.setValue("");
        }
    }

    private void set(Guest guest, Access access) {
        this.send(new SetGuestPayload(this.menu.containerId, guest.id(), access));
    }

    private void send(CustomPacketPayload payload) {
        if (this.minecraft.getConnection() != null) {
            this.minecraft.getConnection().send(payload);
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.showMove();
        if (this.seen != this.menu.changes()) {
            this.rebuildWidgets();
        }
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        int to = Math.clamp(this.scroll - (int) Math.signum(scrollY), 0, Math.max(0, this.menu.guests().size() - ROWS));
        if (to != this.scroll) {
            this.scroll = to;
            this.rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.name != null && this.name.isFocused() && !event.isEscape()) {
            if (event.isConfirmation()) {
                this.add();
                return true;
            }
            if (!event.isCycleFocus()) {
                this.name.keyPressed(event);
                return true;
            }
        }
        return super.keyPressed(event);
    }

    //? if >=26.4 {
    /*@Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        graphics.blit(GuiPipeline.TEXTURED, BACKGROUND, this.leftPos, this.topPos, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
    *///?} else {
    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, this.leftPos, this.topPos, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym) {
    //?}
        graphics.text(this.font, this.title, this.titleLabelX, this.titleLabelY, TEXT_COLOR, false);
        Component status = Component.translatable(this.menu.running() ? "sli.machine.running" : "sli.machine.no_wind");
        graphics.text(this.font, status, this.imageWidth - 8 - this.font.width(status), this.titleLabelY, this.menu.running() ? RUNNING_COLOR : STOPPED_COLOR, false);
        List<Guest> guests = this.menu.guests();
        for (int row = 0; row < Math.min(ROWS, guests.size() - this.scroll); row++) {
            graphics.text(this.font, Component.literal(guests.get(row + this.scroll).name()), 12, LIST_TOP + row * ROW_HEIGHT + 5, NAME_COLOR, true);
        }
        Component line = guests.isEmpty() && this.menu.notice().getString().isEmpty() ? Component.translatable("sli.channeled_winds.empty") : this.menu.notice();
        List<FormattedCharSequence> lines = this.font.split(line, this.imageWidth - 16);
        for (int i = 0; i < Math.min(NOTICE_LINES, lines.size()); i++) {
            graphics.text(this.font, lines.get(i), 8, NOTICE_Y + i * this.font.lineHeight, TEXT_COLOR, false);
        }
    }
}
