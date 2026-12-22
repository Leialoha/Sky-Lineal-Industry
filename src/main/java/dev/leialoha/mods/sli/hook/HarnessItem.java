package dev.leialoha.mods.sli.hook;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

public final class HarnessItem extends Item {
    public HarnessItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("sli.harness.rope", Harness.format(Harness.length(Harness.ropes(stack))),
                Harness.format(Harness.length(Harness.MAX_ROPES))).withStyle(ChatFormatting.GRAY));
    }
}
