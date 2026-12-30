package dev.leialoha.mods.sli.machine;

import java.util.function.Predicate;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class SkyMachineMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 4;
    public static final int STOPPED = 0;
    public static final int RUNNING = 1;
    public static final int NO_WIND = 2;
    public static final int SLOT_Y = 20;
    private final Container machine;
    private final ContainerData data;
    private final int machineSlots;

    public static SkyMachineMenu client(MenuType<?> type, int containerId, Inventory inventory, int slots, Predicate<ItemStack> accepts) {
        SimpleContainer container = new SimpleContainer(slots) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return accepts.test(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        };
        return new SkyMachineMenu(type, containerId, inventory, container, new SimpleContainerData(DATA_COUNT));
    }

    public SkyMachineMenu(MenuType<?> type, int containerId, Inventory inventory, Container machine, ContainerData data) {
        super(type, containerId);
        checkContainerDataCount(data, DATA_COUNT);
        this.machine = machine;
        this.data = data;
        this.machineSlots = machine.getContainerSize();
        this.addDataSlots(data);
        machine.startOpen(inventory.player);
        int left = slotLeft(this.machineSlots);
        for (int i = 0; i < this.machineSlots; i++) {
            //? if >=26.4 {
            /*this.addSlot(new Slot(machine, i, left + i * 18, SLOT_Y, Slot.Section.CONTAINER) {
            *///?} else {
            this.addSlot(new Slot(machine, i, left + i * 18, SLOT_Y) {
            //?}
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return this.container.canPlaceItem(this.getContainerSlot(), stack);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        this.addStandardInventorySlots(inventory, 8, 51);
    }

    public static int slotLeft(int slots) {
        return 89 - slots * 9;
    }

    public int machineSlots() {
        return this.machineSlots;
    }

    public boolean running() {
        return this.data.get(0) == RUNNING;
    }

    public boolean noWind() {
        return this.data.get(0) == NO_WIND;
    }

    public int primaryStat() {
        return this.data.get(1);
    }

    public int secondaryStat() {
        return this.data.get(2);
    }

    public int countdown() {
        return this.data.get(3);
    }

    @Override
    public boolean stillValid(Player player) {
        return this.machine.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        ItemStack clicked = ItemStack.EMPTY;
        Slot slot = this.slots.get(slotIndex);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            clicked = stack.copy();
            if (slotIndex < this.machineSlots) {
                if (!this.moveItemStackTo(stack, this.machineSlots, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(stack, 0, this.machineSlots, false)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return clicked;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.machine.stopOpen(player);
    }
}
