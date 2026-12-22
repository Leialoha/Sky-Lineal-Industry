package dev.leialoha.mods.sli.compat;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.EntityCapability;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public final class CuriosSlots {
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static final EntityCapability<ResourceHandler<ItemResource>, Void> ITEMS =
            EntityCapability.createVoid(Identifier.fromNamespaceAndPath(SliFeatures.CURIOS_ID, "item_handler"), (Class) ResourceHandler.class);

    private CuriosSlots() {
    }

    public static ItemStack find(LivingEntity entity, Item item) {
        if (!SliFeatures.curios()) {
            return ItemStack.EMPTY;
        }
        ResourceHandler<ItemResource> handler = entity.getCapability(ITEMS);
        if (handler == null) {
            return ItemStack.EMPTY;
        }
        for (int i = 0; i < handler.size(); i++) {
            if (handler.getAmountAsLong(i) > 0 && handler.getResource(i).is(item)) {
                return handler.getResource(i).toStack();
            }
        }
        return ItemStack.EMPTY;
    }

    public static boolean replace(LivingEntity entity, Item item, ItemStack replacement) {
        if (!SliFeatures.curios()) {
            return false;
        }
        ResourceHandler<ItemResource> handler = entity.getCapability(ITEMS);
        if (handler == null) {
            return false;
        }
        for (int i = 0; i < handler.size(); i++) {
            ItemResource resource = handler.getResource(i);
            if (handler.getAmountAsLong(i) > 0 && resource.is(item)) {
                try (Transaction transaction = Transaction.openRoot()) {
                    if (handler.extract(i, resource, 1, transaction) == 1 && handler.insert(i, ItemResource.of(replacement), 1, transaction) == 1) {
                        transaction.commit();
                        return true;
                    }
                }
                return false;
            }
        }
        return false;
    }

    public static boolean wearing(LivingEntity entity, Item item) {
        if (!SliFeatures.curios()) {
            return false;
        }
        ResourceHandler<ItemResource> handler = entity.getCapability(ITEMS);
        if (handler == null) {
            return false;
        }
        for (int i = 0; i < handler.size(); i++) {
            if (handler.getAmountAsLong(i) > 0 && handler.getResource(i).is(item)) {
                return true;
            }
        }
        return false;
    }
}
