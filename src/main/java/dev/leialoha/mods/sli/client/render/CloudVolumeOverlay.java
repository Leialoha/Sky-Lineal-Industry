package dev.leialoha.mods.sli.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
//? if >=26.4 {
/*import net.minecraft.client.renderer.RenderPassLayouts;
*///?}
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID, value = Dist.CLIENT)
final class CloudVolumeOverlay {
    private static final int VERTICES_PER_BOX = 24;
    private static final int INDICES_PER_BOX = 36;
    private static final int MAX_QUEUED = 256;
    private static final List<Draw> QUEUE = new ArrayList<>();
    private static GpuBufferSlice levelProjection;
    private static GpuBufferSlice levelFog;

    private CloudVolumeOverlay() {
    }

    static void queue(CloudVolumeTexture volume, boolean inside, PoseStack.Pose pose, CloudPlatformRenderer.State state) {
        if (QUEUE.size() < MAX_QUEUED) {
            CloudPlatformRenderer.State snapshot = new CloudPlatformRenderer.State();
            snapshot.motion = state.motion;
            snapshot.brightness = state.brightness;
            snapshot.storm = state.storm;
            snapshot.formation = state.formation;
            snapshot.offsetX = state.offsetX;
            snapshot.offsetY = state.offsetY;
            snapshot.offsetZ = state.offsetZ;
            QUEUE.add(new Draw(volume, inside, pose, snapshot));
        }
    }

    @SubscribeEvent
    static void onOpaqueBlocks(RenderLevelStageEvent.AfterOpaqueBlocks event) {
        levelProjection = RenderSystem.getProjectionMatrixBuffer();
        levelFog = RenderSystem.getShaderFog();
    }

    static @Nullable GpuBufferSlice levelProjection() {
        return levelProjection;
    }

    static @Nullable GpuBufferSlice levelFog() {
        return levelFog;
    }

    static void drawQueued(Matrix4fc modelView) {
        try {
            if (!QUEUE.isEmpty()) {
                draw(new Matrix4f(modelView));
            }
        } finally {
            QUEUE.clear();
        }
    }

    static void endFrame() {
        QUEUE.clear();
        levelProjection = null;
        levelFog = null;
    }

    private static void draw(Matrix4f modelView) {
        RenderTarget target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        if (target.getColorTextureView() == null || target.getDepthTextureView() == null) {
            return;
        }
        int vertexSize = DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL.getVertexSize();
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(vertexSize * VERTICES_PER_BOX * QUEUE.size())) {
            BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL);
            for (Draw draw : QUEUE) {
                CloudPlatformRenderer.drawVolumeBox(draw.state(), draw.volume().volume(), draw.pose(), builder);
            }
            try (MeshData mesh = builder.buildOrThrow();
                    GpuBuffer vertices = RenderSystem.getDevice().createBuffer(() -> "sli cloud volumes", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer())) {
                RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
                GpuBuffer indexBuffer = indices.getBuffer(INDICES_PER_BOX);
                GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(modelView);
                //? if >=26.4 {
                /*try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                        () -> "sli cloud volumes", RenderPassLayouts.COLOR_DEPTH, target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
                *///?} else {
                try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                        () -> "sli cloud volumes", target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
                //?}
                    for (int i = 0; i < QUEUE.size(); i++) {
                        Draw draw = QUEUE.get(i);
                        //? if >=26.4 {
                        /*pass.setPipeline(RenderSystem.getCompiledPipeline(SliRenderPipelines.volume(draw.inside()), RenderPassLayouts.COLOR_DEPTH.subpass(0)));
                        *///?} else {
                        pass.setPipeline(RenderSystem.getCompiledPipeline(SliRenderPipelines.volume(draw.inside())));
                        //?}
                        RenderSystem.bindDefaultUniforms(pass);
                        if (levelProjection != null) {
                            pass.setUniform("Projection", levelProjection);
                        }
                        if (levelFog != null) {
                            pass.setUniform("Fog", levelFog);
                        }
                        pass.setUniform("DynamicTransforms", transforms);
                        pass.setVertexBuffer(0, vertices.slice());
                        pass.setIndexBuffer(indexBuffer, indices.type());
                        pass.setUniform("Sampler0", draw.volume().textureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
                        pass.drawIndexed(INDICES_PER_BOX, 1, 0, i * VERTICES_PER_BOX, 0);
                    }
                }
            }
        }
    }

    private record Draw(CloudVolumeTexture volume, boolean inside, PoseStack.Pose pose, CloudPlatformRenderer.State state) {
    }
}
