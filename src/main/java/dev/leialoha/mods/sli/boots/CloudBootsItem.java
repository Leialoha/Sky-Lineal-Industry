package dev.leialoha.mods.sli.boots;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

public final class CloudBootsItem extends Item {
    public CloudBootsItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("sli.cloud_boots.wind", CloudBoots.charge(stack), CloudBoots.MAX_CHARGE).withStyle(ChatFormatting.GRAY));
    }
}
