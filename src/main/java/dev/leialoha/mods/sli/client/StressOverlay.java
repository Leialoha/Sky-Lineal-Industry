package dev.leialoha.mods.sli.client;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.weight.StressPayload;
import dev.leialoha.mods.sli.weight.StressView;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID, value = Dist.CLIENT)
public final class StressOverlay {
    private static final int ALPHA = 0x70000000;
    private static final float GREEN_HUE = 1.0F / 3.0F;
    private static final double LIFT = 0.004;
    private static List<StressPayload.Entry> entries = List.of();

    private StressOverlay() {
    }

    public static int shown() {
        return entries.size();
    }

    @SubscribeEvent
    static void onRegisterHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(StressPayload.TYPE, (payload, context) -> entries = payload.entries());
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || !StressView.using(minecraft.player)) {
            entries = List.of();
            return;
        }
        for (StressPayload.Entry entry : entries) {
            VoxelShape shape = minecraft.level.getBlockState(entry.pos()).getShape(minecraft.level, entry.pos());
            if (!shape.isEmpty()) {
                AABB box = shape.bounds().move(entry.pos()).inflate(LIFT);
                Gizmos.cuboid(box, GizmoStyle.fill(color(entry.stress())));
            }
        }
    }

    private static int color(int stress) {
        float hue = GREEN_HUE * (1.0F - (float) Math.min(stress, StressView.LEVELS) / StressView.LEVELS);
        return ALPHA | Mth.hsvToRgb(hue, 1.0F, 1.0F) & 0xFFFFFF;
    }
}
