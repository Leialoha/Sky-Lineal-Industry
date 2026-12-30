package dev.leialoha.mods.sli.access;

import dev.leialoha.mods.sli.registry.SliBlocks;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

public final class ChanneledWindsMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 3;
    private final ContainerLevelAccess access;
    private final ContainerData data;
    private List<Guest> guests = List.of();
    private Component notice = Component.empty();
    private int changes;

    public ChanneledWindsMenu(int containerId) {
        this(containerId, ContainerLevelAccess.NULL, new SimpleContainerData(DATA_COUNT));
    }

    ChanneledWindsMenu(int containerId, ContainerLevelAccess access, ContainerData data) {
        super(SliBlocks.CHANNELED_WINDS_MENU.get(), containerId);
        this.access = access;
        this.data = data;
        this.addDataSlots(data);
    }

    public boolean running() {
        return this.data.get(0) == 1;
    }

    public int spareWind() {
        return this.data.get(1);
    }

    public int movingSeconds() {
        return this.data.get(2);
    }

    Optional<BlockPos> position() {
        return this.access.evaluate((level, pos) -> pos);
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
