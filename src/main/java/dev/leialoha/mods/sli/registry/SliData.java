package dev.leialoha.mods.sli.registry;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import com.mojang.serialization.Codec;
import dev.leialoha.mods.sli.balloon.Balloons;
import dev.leialoha.mods.sli.boots.CloudBoots;
import dev.leialoha.mods.sli.bottle.ReturnPoint;
import dev.leialoha.mods.sli.hook.Clip;
import dev.leialoha.mods.sli.hook.Harness;
import dev.leialoha.mods.sli.visit.Visit;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.DyeColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class SliData {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, SkyLinealIndustry.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SkyLinealIndustry.MOD_ID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Clip>> CLIP = ATTACHMENTS.register("clip",
            () -> AttachmentType.builder(() -> Clip.NONE).sync(Clip.STREAM_CODEC).build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<List<DyeColor>>> BALLOONS = ATTACHMENTS.register("balloons",
            () -> AttachmentType.builder(() -> List.<DyeColor>of()).serialize(Balloons.CODEC, colors -> !colors.isEmpty()).copyOnDeath().build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<ReturnPoint>>> RETURN_POINT = ATTACHMENTS.register("return_point",
            () -> AttachmentType.builder(() -> Optional.<ReturnPoint>empty())
                    .serialize(ReturnPoint.CODEC.xmap(Optional::of, Optional::orElseThrow), Optional::isPresent).copyOnDeath().build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<Visit>>> VISIT = ATTACHMENTS.register("visit",
            () -> AttachmentType.builder(() -> Optional.<Visit>empty())
                    .serialize(Visit.CODEC.xmap(Optional::of, Optional::orElseThrow), Optional::isPresent).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> CABLE_START = COMPONENTS.registerComponentType("cable_start",
            builder -> builder.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ROPES = COMPONENTS.registerComponentType("ropes",
            builder -> builder.persistent(Codec.intRange(0, Harness.MAX_ROPES)).networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> WIND_CHARGE = COMPONENTS.registerComponentType("wind_charge",
            builder -> builder.persistent(Codec.intRange(0, CloudBoots.MAX_CHARGE)).networkSynchronized(ByteBufCodecs.VAR_INT));

    private SliData() {
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        COMPONENTS.register(modBus);
    }
}
