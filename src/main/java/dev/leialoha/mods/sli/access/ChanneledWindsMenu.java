package dev.leialoha.mods.sli.access;

import dev.leialoha.mods.sli.registry.SliBlocks;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;

public final class ChanneledWindsMenu extends AbstractContainerMenu {
    private final ContainerLevelAccess access;
    private final DataSlot running;
    private List<Guest> guests = List.of();
    private Component notice = Component.empty();
    private int changes;

    public ChanneledWindsMenu(int containerId) {
        this(containerId, ContainerLevelAccess.NULL, DataSlot.standalone());
    }

    ChanneledWindsMenu(int containerId, ContainerLevelAccess access, DataSlot running) {
        super(SliBlocks.CHANNELED_WINDS_MENU.get(), containerId);
        this.access = access;
        this.running = running;
        this.addDataSlot(running);
    }

    public boolean running() {
        return this.running.get() == 1;
    }

    public List<Guest> guests() {
        return this.guests;
    }

    public Component notice() {
        return this.notice;
    }

    public int changes() {
        return this.changes;
    }

    void show(GuestListPayload payload) {
        this.guests = payload.guests();
        this.notice = payload.notice();
        this.changes++;
    }

    boolean ownedBy(Player player) {
        return this.access.evaluate((level, pos) -> CloudAccess.ownerAt(level, pos).filter(player.getUUID()::equals).isPresent(), false);
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(this.access, player, SliBlocks.CHANNELED_WINDS.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }
}
