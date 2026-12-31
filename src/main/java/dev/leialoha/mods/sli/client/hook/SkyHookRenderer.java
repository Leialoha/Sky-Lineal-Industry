package dev.leialoha.mods.sli.client.hook;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.leialoha.mods.sli.hook.Clip;
import dev.leialoha.mods.sli.hook.SkyHookBlockEntity;
import dev.leialoha.mods.sli.hook.SkyHooks;
import dev.leialoha.mods.sli.hook.ZiplineRide;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class SkyHookRenderer implements BlockEntityRenderer<SkyHookBlockEntity, SkyHookRenderer.State> {
    private static final int VIEW_DISTANCE = 128;
    private static final double MIN_HORIZONTAL = 0.01;
    private static final double SLACK_MARGIN = 0.25;

    public SkyHookRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public void extractRenderState(SkyHookBlockEntity hook, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(hook, state, partialTicks, cameraPosition, breakProgress);
        state.ropes.clear();
        Level level = hook.getLevel();
        if (level == null) {
            return;
        }
        BlockPos pos = hook.getBlockPos();
        Vec3 origin = Vec3.atLowerCornerOf(pos);
        Vec3 anchor = SkyHooks.anchor(pos);
        for (BlockPos other : hook.links()) {
            if (other.compareTo(pos) > 0 && SkyHooks.linked(level, pos, other)) {
                state.ropes.add(rope(level, origin, anchor, SkyHooks.anchor(other), false));
            }
        }
        for (Player player : level.players()) {
            Clip clip = SkyHooks.clip(player);
            if (!clip.clipped() || !clip.hook().equals(pos)) {
                continue;
            }
            Vec3 feet = player.getPosition(partialTicks);
            Vec3 harness = feet.add(0.0, SkyHooks.HARNESS_HEIGHT, 0.0);
            if (clip.hanging()) {
                state.ropes.add(rope(level, origin, anchor, harness, anchor.distanceTo(harness) < clip.rope() - SLACK_MARGIN));
            } else if (clip.grabbing()) {
                state.ropes.add(rope(level, origin, anchor, harness, true));
            } else {
                Vec3 trolley = new ZiplineRide(clip.hook(), clip.other()).point(harness);
                state.ropes.add(rope(level, origin, trolley, harness, trolley.distanceTo(harness) < clip.rope() - SLACK_MARGIN));
            }
        }
    }

    private static EntityRenderState.LeashState rope(Level level, Vec3 origin, Vec3 start, Vec3 end, boolean slack) {
        if (Math.abs(end.x - start.x) < MIN_HORIZONTAL && Math.abs(end.z - start.z) < MIN_HORIZONTAL) {
            end = end.add(MIN_HORIZONTAL, 0.0, 0.0);
        }
        EntityRenderState.LeashState rope = new EntityRenderState.LeashState();
        rope.offset = start.subtract(origin);
        rope.start = start;
        rope.end = end;
        rope.slack = slack;
        BlockPos startPos = BlockPos.containing(start);
        BlockPos endPos = BlockPos.containing(end);
        rope.startBlockLight = level.getBrightness(LightLayer.BLOCK, startPos);
        rope.endBlockLight = level.getBrightness(LightLayer.BLOCK, endPos);
        rope.startSkyLight = level.getBrightness(LightLayer.SKY, startPos);
        rope.endSkyLight = level.getBrightness(LightLayer.SKY, endPos);
        return rope;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        for (EntityRenderState.LeashState rope : state.ropes) {
            collector.submitLeash(poseStack, rope);
        }
    }

    public static final class State extends BlockEntityRenderState {
        final List<EntityRenderState.LeashState> ropes = new ArrayList<>();
    }
}
