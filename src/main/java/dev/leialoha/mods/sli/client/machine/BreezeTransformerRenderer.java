package dev.leialoha.mods.sli.client.machine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.leialoha.mods.sli.wind.BreezeTransformerBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class BreezeTransformerRenderer implements BlockEntityRenderer<BreezeTransformerBlockEntity, BreezeTransformerRenderer.State> {
    private static final int DISPLAY_ID = -1;
    private static final float SCALE = 0.36F;
    private static final float FLOOR = 0.17F;
    private final EntityRenderDispatcher entities;
    private @Nullable Breeze breeze;

    public BreezeTransformerRenderer(BlockEntityRendererProvider.Context context) {
        this.entities = context.entityRenderer();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BreezeTransformerBlockEntity blockEntity, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        state.breeze = null;
        Level level = blockEntity.getLevel();
        if (level == null || !blockEntity.running()) {
            return;
        }
        if (this.breeze == null || this.breeze.level() != level) {
            this.breeze = EntityTypes.BREEZE.create(level, new EntitySpawnRequest(EntitySpawnReason.LOAD, true));
        }
        if (this.breeze == null) {
            return;
        }
        this.breeze.setId(DISPLAY_ID);
        this.breeze.tickCount = (int) level.getGameTime();
        this.breeze.idle.startIfStopped(this.breeze.tickCount);
        state.breeze = this.entities.extractEntity(this.breeze, partialTicks);
        state.breeze.lightCoords = state.lightCoords;
        state.spin = blockEntity.rotor(partialTicks);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        if (state.breeze == null) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.5F, FLOOR, 0.5F);
        poseStack.rotateDegrees(Axis.YP, state.spin);
        poseStack.scale(SCALE, SCALE, SCALE);
        this.entities.submit(state.breeze, camera, 0.0, 0.0, 0.0, poseStack, submitNodeCollector);
        poseStack.popPose();
    }

    public static final class State extends BlockEntityRenderState {
        @Nullable EntityRenderState breeze;
        float spin;
    }
}
