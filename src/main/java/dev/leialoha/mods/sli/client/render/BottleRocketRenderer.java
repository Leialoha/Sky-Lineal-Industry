package dev.leialoha.mods.sli.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.leialoha.mods.sli.bottle.BottleRocketEntity;
import dev.leialoha.mods.sli.registry.SliItems;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class BottleRocketRenderer extends EntityRenderer<BottleRocketEntity, BottleRocketRenderer.State> {
    private final ItemModelResolver itemModelResolver;
    private ItemStack rocket = ItemStack.EMPTY;

    public BottleRocketRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemModelResolver = context.getItemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BottleRocketEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        if (this.rocket.isEmpty()) {
            this.rocket = new ItemStack(SliItems.BOTTLE_ROCKET.get());
        }
        this.itemModelResolver.updateForNonLiving(state.item, this.rocket, ItemDisplayContext.GROUND, entity);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.rotate(camera.orientation);
        state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    public static final class State extends EntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
    }
}
