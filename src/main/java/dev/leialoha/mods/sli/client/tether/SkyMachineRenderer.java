package dev.leialoha.mods.sli.client.tether;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.client.render.TetherOverlay;
import dev.leialoha.mods.sli.machine.SkyMachineBlockEntity;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class SkyMachineRenderer<T extends SkyMachineBlockEntity> implements BlockEntityRenderer<T, SkyMachineRenderer.State> {
    public static final ModelLayerLocation ROTOR = new ModelLayerLocation(SkyLinealIndustry.id("sky_tether"), "rotor");
    private final Model.Simple model;
    private final Identifier texture;

    public SkyMachineRenderer(BlockEntityRendererProvider.Context context, String name) {
        this.model = new Model.Simple(context.bakeLayer(ROTOR), RenderTypes::entityCutout);
        this.texture = SkyLinealIndustry.id("textures/block/" + name + "_rotor.png");
    }

    public static LayerDefinition createRotorLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("mast", CubeListBuilder.create().texOffs(0, 0).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 10.0F, 2.0F), PartPose.ZERO);
        for (int i = 0; i < 4; i++) {
            root.addOrReplaceChild("blade_" + i,
                    CubeListBuilder.create().texOffs(0, 16).addBox(1.0F, 6.0F, -0.5F, 14.0F, 3.0F, 1.0F),
                    PartPose.rotation(0.0F, (float) (i * Math.PI / 2.0), 0.0F));
        }
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T blockEntity, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        state.rotor = blockEntity.rotor(partialTicks);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 1.0F, 0.5F);
        poseStack.rotateDegrees(Axis.YP, state.rotor);
        submitNodeCollector.order(TetherOverlay.AFTER_CLOUDS).submitModel(this.model, Unit.INSTANCE, poseStack, this.texture, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }

    public static final class State extends BlockEntityRenderState {
        float rotor;
    }
}
